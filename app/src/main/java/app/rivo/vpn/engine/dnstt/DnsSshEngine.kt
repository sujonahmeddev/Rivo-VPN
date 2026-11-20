package app.rivo.vpn.engine.dnstt

import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig
import app.rivo.vpn.engine.BaseTunnelEngine
import app.rivo.vpn.engine.ConnectionResult
import app.rivo.vpn.engine.EngineState
import app.rivo.vpn.engine.EngineStatistics
import app.rivo.vpn.engine.SshTunnelEngine
import app.rivo.vpn.engine.TunnelStream
import app.rivo.vpn.engine.ValidationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Socket

/**
 * DNSTT + SSH engine.
 *
 * Data path (all real, no simulation):
 *
 *   TUN (owned by the VPN service) → this engine → JSch SSH session →
 *   127.0.0.1:<localPort> (dnstt-client subprocess) → DNS resolver →
 *   dnstt-server → its configured backend (typically SSH).
 *
 * The dnstt client is the upstream public-domain dnstt (pinned commit, built
 * from source at app build time — see [DnsttRuntime]). SSH itself is the same
 * verified JSch engine used by [SshTunnelEngine], so host-key pinning,
 * authentication, keep-alive and error mapping are identical to plain SSH —
 * only the transport differs.
 *
 * Failure handling: if the dnstt process exits early or never opens its local
 * listener, connect() fails with the captured stderr text. disconnect() kills
 * the subprocess (SIGTERM, then SIGKILL) and closes the SSH session; streams
 * closed by callers always close their underlying channels.
 */
class DnsSshEngine : BaseTunnelEngine(Protocol.DNSTT) {

    private val lock = Any()

    @Volatile private var process: Process? = null
    @Volatile private var localPort: Int = -1
    @Volatile private var ssh: SshTunnelEngine? = null
    @Volatile private var outputDrainer: Thread? = null

    // ------------------------------------------------------------ validation

    override suspend fun validateConfiguration(config: VpnConfig): ValidationResult {
        val errors = mutableListOf<String>()

        // Remarks
        if (config.name.isBlank()) errors += "Remarks (name) must not be empty"

        // DNS address — the resolver the device will query.
        val dnsRaw = config.host.trim()
        if (dnsRaw.isEmpty()) {
            errors += "DNS address must not be empty (e.g. 8.8.8.8)"
        } else {
            val (host, port) = splitHostPort(dnsRaw, defaultPort = 53)
            if (host.isBlank()) errors += "DNS address has an invalid host"
            else if (!isValidDnsHost(host)) errors += "DNS address must be an IPv4 literal or a hostname"
            if (port !in 1..65535) errors += "DNS address port must be 1-65535"
        }

        // Nameserver — the NS domain of the tunnel.
        val nameserver = config.extras["nameserver"]?.trim().orEmpty()
        if (nameserver.isBlank()) {
            errors += "Nameserver must not be empty (e.g. t.example.com)"
        } else if (!isValidDomain(nameserver)) {
            errors += "Nameserver must be a valid domain (e.g. t.example.com)"
        }

        // Public key — dnstt server's Noise public key, 64 hex digits.
        val pubkey = config.extras["publicKey"]?.trim().orEmpty()
        if (pubkey.isBlank()) {
            errors += "Public key must not be empty (64 hex digits from 'dnstt-server -gen-key')"
        } else if (!pubkey.matches(Regex("^[0-9a-fA-F]{64}$"))) {
            errors += "Public key must be exactly 64 hex digits"
        }

        // SSH credentials (the tunnel leads to an SSH server).
        if (config.username.isBlank()) errors += "Username must not be empty"
        val usesKey = !config.extras["privateKey"].isNullOrBlank()
        if (!usesKey && config.password.isBlank()) errors += "Password must not be empty (or provide a private key)"

        // Optional advanced parameters.
        config.extras["sshPort"]?.toIntOrNull()?.let { if (it !in 1..65535) errors += "SSH port must be 1-65535" }
            ?: run { if (config.extras.containsKey("sshPort")) errors += "SSH port must be a number" }
        when (config.extras["dnsTransport"]?.trim()?.lowercase()) {
            null, "", "udp", "dot", "doh" -> Unit
            else -> errors += "DNS transport must be one of: udp, dot, doh"
        }
        if (config.extras["dnsTransport"]?.equals("doh", true) == true) {
            val url = config.extras["dohUrl"]?.trim().orEmpty()
            if (!url.startsWith("https://")) errors += "DoH URL must start with https:// (e.g. https://resolver.example/dns-query)"
        }
        config.extras["timeout"]?.toIntOrNull()?.let { if (it !in 1..300) errors += "timeout must be between 1 and 300 seconds" }
        config.extras["keepAlive"]?.toIntOrNull()?.let { if (it < 0) errors += "keepAlive must be >= 0 seconds" }

        return if (errors.isEmpty()) ValidationResult.ok() else ValidationResult.fail(errors.distinct())
    }

    private fun splitHostPort(raw: String, defaultPort: Int): Pair<String, Int> {
        val v6 = Regex("^\\[([0-9A-Fa-f:.]+)](?::(\\d+))?$").find(raw)
        if (v6 != null) return v6.groupValues[1] to (v6.groupValues[2].toIntOrNull() ?: defaultPort)
        val idx = raw.lastIndexOf(':')
        if (idx <= 0) return raw to defaultPort
        val host = raw.substring(0, idx)
        val port = raw.substring(idx + 1).toIntOrNull() ?: return host to -1
        return host to port
    }

    private fun isValidDnsHost(host: String): Boolean {
        val ipv4 = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$")
        val m = ipv4.find(host)
        if (m != null) return m.groupValues.drop(1).all { it.toIntOrNull() in 0..255 }
        return isValidDomain(host)
    }

    private fun isValidDomain(host: String): Boolean {
        if (host.length > 253) return false
        return host.split('.').all { label ->
            label.isNotEmpty() && label.length <= 63 &&
                label.matches(Regex("^[A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?$"))
        } && host.contains('.')
    }

    // ------------------------------------------------------------- connect

    override suspend fun connect(config: VpnConfig): ConnectionResult = withContext(Dispatchers.IO) {
        this@DnsSshEngine.config = config
        val validation = validateConfiguration(config)
        if (!validation.valid) return@withContext ConnectionResult(false, validation.errors.joinToString("; "))

        setState(EngineState.CONNECTING, "Starting dnstt tunnel")
        val started = System.currentTimeMillis()

        val binary = DnsttRuntime.binaryPath()
            ?: run {
                val reason = DnsttRuntime.missingReason()
                setState(EngineState.FAILED, reason)
                log("ERROR", reason)
                return@withContext ConnectionResult(false, reason)
            }

        val port = DnsttRuntime.findFreePort()
        val args = buildArgs(config, port)
        if (args == null) {
            val detail = "Invalid DNS transport configuration"
            setState(EngineState.FAILED, detail)
            return@withContext ConnectionResult(false, detail)
        }

        // 1) Start the dnstt client subprocess.
        val proc = try {
            val builder = ProcessBuilder(listOf(binary) + args)
                .redirectErrorStream(true)
            builder.environment().clear() // deterministic environment; dnstt needs none
            builder.start()
        } catch (e: Exception) {
            val detail = "Could not start the dnstt client (${e.message})"
            setState(EngineState.FAILED, detail)
            log("ERROR", detail)
            return@withContext ConnectionResult(false, detail)
        }

        val drainer = Thread({ drainOutput(proc) }, "dnstt-output").apply {
            isDaemon = true
            start()
        }

        synchronized(lock) {
            process = proc
            localPort = port
            outputDrainer = drainer
        }

        // 2) Wait for the local TCP listener; bail out early if the process dies.
        val ready = awaitLocalListener(proc, port, timeoutMs = 15_000)
        if (!ready) {
            val detail = "The dnstt tunnel did not open its local listener on time (see logs for the client's own error)"
            synchronized(lock) { stopProcessLocked() }
            setState(EngineState.FAILED, detail)
            return@withContext ConnectionResult(false, detail)
        }

        // 3) SSH over the tunnel (same engine, 127.0.0.1 endpoint).
        val sshEngine = SshTunnelEngine(Protocol.SSH, SshTunnelEngine.Transport.PLAIN).also { delegate ->
            // Route the delegate's sockets outside the VPN interface as well.
            protector?.let { protect -> delegate.attachProtector(protect) }
        }
        val childConfig = config.copy(
            host = "127.0.0.1",
            port = port,
            extras = buildChildSshExtras(config)
        )
        val sshResult = try {
            sshEngine.connect(childConfig)
        } catch (t: Throwable) {
            ConnectionResult(false, "SSH-over-dnstt handshake failed: ${t.message}")
        }
        if (!sshResult.success) {
            val detail = sshResult.error ?: "SSH-over-dnstt handshake failed"
            synchronized(lock) { stopProcessLocked() }
            setState(EngineState.FAILED, detail)
            return@withContext ConnectionResult(false, detail)
        }

        synchronized(lock) { ssh = sshEngine }
        sessionStartedAt = System.currentTimeMillis()
        setState(EngineState.READY, "dnstt + SSH tunnel active")
        log("INFO", "dnstt + SSH tunnel established (${config.extras["nameserver"]}) in ${System.currentTimeMillis() - started} ms")
        ConnectionResult(true, latencyMs = System.currentTimeMillis() - started)
    }

    private fun buildArgs(config: VpnConfig, localPort: Int): List<String>? {
        val transport = config.extras["dnsTransport"]?.trim()?.lowercase()?.ifBlank { "udp" } ?: "udp"
        val resolver = config.host.trim()
        val (resolverHost, resolverPort) = splitHostPort(resolver, defaultPort = when (transport) {
            "dot" -> 853
            else -> 53
        })
        if (resolverHost.isBlank() || resolverPort !in 1..65535) return null
        val nameserver = config.extras["nameserver"]!!.trim()
        val pubkey = config.extras["publicKey"]!!.trim().lowercase()
        val localAddr = "127.0.0.1:$localPort"
        return when (transport) {
            "udp" -> listOf("-udp", "$resolverHost:$resolverPort", "-pubkey", pubkey, nameserver, localAddr)
            "dot" -> listOf("-dot", "$resolverHost:$resolverPort", "-pubkey", pubkey, nameserver, localAddr)
            "doh" -> {
                val url = config.extras["dohUrl"]?.trim().orEmpty()
                if (!url.startsWith("https://")) return null
                listOf("-doh", url, "-pubkey", pubkey, nameserver, localAddr)
            }
            else -> null
        }
    }

    private fun buildChildSshExtras(config: VpnConfig): Map<String, String> {
        val extras = mutableMapOf<String, String>()
        // SSH targets the tunnel endpoint; keep display identity out of the child's config.
        listOf("privateKey", "hostKeyFingerprint", "keepAlive", "timeout", "compression", "proxyCommand")
            .forEach { key -> config.extras[key]?.let { extras[key] = it } }
        if (!extras.containsKey("timeout")) extras["timeout"] = "15" // DNS tunnels are slow; give SSH room
        if (!extras.containsKey("keepAlive")) extras["keepAlive"] = "30"
        return extras
    }

    private fun awaitLocalListener(proc: Process, port: Int, timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (processExited(proc)) return false
            val reachable = runCatching {
                Socket("127.0.0.1", port).use { true }
            }.getOrDefault(false)
            if (reachable) return true
            Thread.sleep(80)
        }
        return false
    }

    private fun drainOutput(proc: Process) {
        try {
            BufferedReader(InputStreamReader(proc.inputStream, Charsets.UTF_8)).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isNotBlank()) log("INFO", "dnstt: $line")
                }
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } catch (_: Exception) {
            // stream closed — process is gone
        }
    }

    // -------------------------------------------------------------- streams

    override suspend fun openStream(host: String, port: Int): TunnelStream {
        val delegate = ssh ?: throw IllegalStateException("The dnstt + SSH tunnel is not connected")
        return delegate.openStream(host, port)
    }

    override suspend fun disconnect() {
        val delegate = ssh
        ssh = null
        runCatching { delegate?.disconnect() }
        synchronized(lock) { stopProcessLocked() }
        sessionStartedAt = null
        setState(EngineState.CLOSED, "dnstt + SSH tunnel stopped")
        log("INFO", "dnstt + SSH tunnel stopped")
    }

    override fun cleanup() {
        val delegate = ssh
        ssh = null
        runCatching { delegate?.cleanup() }
        synchronized(lock) { stopProcessLocked() }
        super.cleanup()
    }

    override fun getStatistics(): EngineStatistics =
        ssh?.getStatistics() ?: super.getStatistics()

    /** API 24-safe exit check (Process.isAlive is API 26+). */
    private fun processExited(proc: Process): Boolean = try {
        proc.exitValue()
        true
    } catch (e: IllegalThreadStateException) {
        false
    }

    private fun stopProcessLocked() {
        val proc = process
        process = null
        localPort = -1
        val drainer = outputDrainer
        outputDrainer = null
        if (proc != null) {
            runCatching { proc.destroy() }
            val deadline = System.currentTimeMillis() + 3_000
            var exited = false
            while (System.currentTimeMillis() < deadline) {
                if (processExited(proc)) { exited = true; break }
                Thread.sleep(50)
            }
            if (!exited) runCatching {
                // destroyForcibly() is API 26+; minSdk is 24, so fall back to a
                // second destroy() on API 24–25 (best available force-kill).
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) proc.destroyForcibly() else proc.destroy()
            }
        }
        drainer?.interrupt()
    }
}
