package app.rivo.vpn.engine

import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig
import com.jcraft.jsch.ChannelDirectTCPIP
import com.jcraft.jsch.JSch
import com.jcraft.jsch.JSchException
import com.jcraft.jsch.Session
import com.jcraft.jsch.SocketFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.net.Socket
import java.security.MessageDigest

/**
 * The SSH layer of the DNSTT + SSH engine, on top of JSch (com.jcraft.jsch).
 *
 * This class exists ONLY as [app.rivo.vpn.engine.dnstt.DnsSshEngine]'s
 * delegate: DNSTT carries a plain SSH session through a DNS tunnel, and this
 * class owns that SSH session (it is no longer a standalone protocol — the
 * standalone SSH / SSH+TLS / SSH+WebSocket protocols were removed when the
 * app became DNSTT + SSH only).
 *
 * Real, authenticated SSH sessions:
 *  - password authentication, or public-key auth via the `privateKey` extra
 *    (PKCS#1/PKCS#8 PEM; new OpenSSH "openssh-key-v1" containers are not
 *    supported by JSch and are rejected with a clear error).
 *  - optional host-key pinning via the `hostKeyFingerprint` extra (SHA-256 hex
 *    of the wire public key). Without a pin, the first-seen key is accepted
 *    and logged as a warning — stated honestly in the UI and docs.
 *  - direct-tcpip channels per flow, i.e. a genuine SSH port-forward for
 *    every connection the device makes through the tunnel.
 */
class SshTunnelEngine : BaseTunnelEngine(Protocol.DNSTT) {

    @Volatile private var session: Session? = null
    private val sessionLock = Any()

    override suspend fun validateConfiguration(config: VpnConfig): ValidationResult {
        val errors = validateHostAndPort(config).toMutableList()
        if (config.username.isBlank()) errors += "Username must not be empty"
        val usesKey = !config.extras["privateKey"].isNullOrBlank()
        if (!usesKey && config.password.isBlank()) errors += "Password must not be empty (or provide a private key)"
        config.extras["privateKey"]?.let { key ->
            if (!key.contains("PRIVATE KEY")) errors += "Private key must be a PEM block containing \"PRIVATE KEY\""
        }
        config.extras["keepAlive"]?.toIntOrNull()?.let { if (it < 0) errors += "keepAlive must be >= 0 seconds" }
        config.extras["timeout"]?.toIntOrNull()?.let { if (it !in 1..300) errors += "timeout must be between 1 and 300 seconds" }
        return if (errors.isEmpty()) ValidationResult.ok() else ValidationResult.fail(errors)
    }

    override suspend fun connect(config: VpnConfig): ConnectionResult = withContext(Dispatchers.IO) {
        this@SshTunnelEngine.config = config
        val validation = validateConfiguration(config)
        if (!validation.valid) return@withContext ConnectionResult(false, validation.errors.joinToString("; "))

        setState(EngineState.CONNECTING, "Opening SSH session to ${config.host}:${config.port}")
        val started = System.currentTimeMillis()

        try {
            val jsch = JSch()

            val usesKey = !config.extras["privateKey"].isNullOrBlank()
            if (usesKey) {
                try {
                    jsch.addIdentity("rivo-private-key", config.extras.getValue("privateKey").toByteArray(Charsets.UTF_8), null, null)
                } catch (e: Exception) {
                    setState(EngineState.FAILED, "Private key rejected: ${e.message}")
                    return@withContext ConnectionResult(
                        false,
                        "Private key could not be loaded (${e.message}). JSch supports PKCS#1/PKCS#8 PEM keys; OpenSSH openssh-key-v1 keys must be converted first (see docs/ENGINES.md)."
                    )
                }
            }

            val newSession = jsch.getSession(config.username, config.host, config.port)
            if (!usesKey) newSession.setPassword(config.password)
            newSession.setHostKeyRepository(AcceptAllWithPinningRepository(config.extras["hostKeyFingerprint"]))
            newSession.setSocketFactory(transportSocketFactory())
            newSession.setConfig("StrictHostKeyChecking", "yes") // enforced via our host-key repository
            newSession.setConfig("PreferredAuthentications", if (usesKey) "publickey" else "password,publickey,keyboard-interactive")
            newSession.setConfig("compression.s2c", "none")
            newSession.setConfig("compression.c2s", "none")
            val timeoutSec = config.extras["timeout"]?.toIntOrNull() ?: 10
            newSession.timeout = timeoutSec * 1000

            val keepAlive = config.extras["keepAlive"]?.toIntOrNull() ?: 30
            if (keepAlive > 0) {
                newSession.setServerAliveInterval(keepAlive * 1000)
                newSession.setServerAliveCountMax(3)
            }

            newSession.connect(timeoutSec * 1000)

            if (!newSession.isConnected) {
                setState(EngineState.FAILED, "SSH handshake failed")
                return@withContext ConnectionResult(false, "SSH handshake did not reach the connected state")
            }

            synchronized(sessionLock) { session?.disconnect(); session = newSession }
            sessionStartedAt = System.currentTimeMillis()
            setState(EngineState.READY, "SSH session established")
            log("INFO", "SSH session to ${config.host}:${config.port} established in ${System.currentTimeMillis() - started} ms")
            if (config.extras["hostKeyFingerprint"].isNullOrBlank()) {
                log("WARN", "Server host key accepted without pinning — add hostKeyFingerprint to the configuration to pin it")
            }
            ConnectionResult(true, latencyMs = System.currentTimeMillis() - started)
        } catch (e: JSchException) {
            val detail = e.message ?: "SSH error"
            setState(EngineState.FAILED, detail)
            log("ERROR", "SSH connect failed: $detail")
            ConnectionResult(false, sshErrorMessage(detail, config.username, config.host))
        } catch (e: Exception) {
            val detail = e.message ?: e.javaClass.simpleName
            setState(EngineState.FAILED, detail)
            log("ERROR", "SSH connect failed: $detail")
            ConnectionResult(false, "SSH connection failed: $detail")
        }
    }

    override suspend fun openStream(host: String, port: Int): TunnelStream = withContext(Dispatchers.IO) {
        val current = session ?: throw IllegalStateException("SSH session is not connected")
        val timeoutSec = config?.extras?.get("timeout")?.toIntOrNull() ?: 10

        val channel: ChannelDirectTCPIP = try {
            current.openChannel("direct-tcpip") as ChannelDirectTCPIP
        } catch (e: Exception) {
            throw java.io.IOException("Could not open direct-tcpip channel to $host:$port: ${e.message}", e)
        }
        channel.setHost(host)
        channel.setPort(port)
        channel.setOrgIPAddress("127.0.0.1")
        channel.setOrgPort(0)
        try {
            channel.connect(timeoutSec * 1000)
        } catch (e: Exception) {
            runCatching { channel.disconnect() }
            throw java.io.IOException("direct-tcpip to $host:$port refused: ${e.message}", e)
        }

        val input: InputStream = channel.getInputStream()
        val output: OutputStream = channel.getOutputStream()
        log("INFO", "Channel open → $host:$port")

        object : TunnelStream {
            private val counting = countingStream("ssh:$host:$port", input, output)
            override val remoteDescription: String get() = counting.remoteDescription
            override val input: InputStream get() = counting.input
            override val output: OutputStream get() = counting.output
            override fun close() {
                runCatching { counting.close() }
                runCatching { channel.disconnect() }
                log("INFO", "Channel closed → $host:$port")
            }
            override fun closeWriteSide() {
                // JSch has no half-close for direct-tcpip; close the output wrapper.
                runCatching { counting.closeWriteSide() }
            }
        }
    }

    override suspend fun disconnect() {
        synchronized(sessionLock) {
            runCatching { session?.disconnect() }
            session = null
        }
        sessionStartedAt = null
        setState(EngineState.CLOSED, "Disconnected")
        log("INFO", "SSH session disconnected")
    }

    override fun cleanup() {
        synchronized(sessionLock) {
            runCatching { session?.disconnect() }
            session = null
        }
        sessionStartedAt = null
        super.cleanup()
    }

    private fun sshErrorMessage(detail: String, username: String, host: String): String {
        val lower = detail.lowercase()
        return when {
            "auth" in lower -> "Authentication failed for $username@$host — check username/password"
            "timeout" in lower || "timed out" in lower -> "Connection to $host timed out"
            "connect" in lower -> "Could not reach $host — check host/port and network"
            "unknownhost" in lower || "resolve" in lower -> "Host $host could not be resolved"
            else -> "SSH error: $detail"
        }
    }

    // ------------------------------------------------------------- transport

    /** Plain protected socket factory — SSH bytes ride whatever byte pipe the caller wired (for DNSTT: the local dnstt forward). */
    private fun transportSocketFactory(): SocketFactory =
        ProtectedSocketFactory { host, port, timeout -> protectedSocket(host, port, timeout) }

    /**
     * Host key policy: when a pinned SHA-256 fingerprint is configured, only that key is
     * accepted; otherwise the first key offered is accepted and a loud warning is logged.
     * No silent trust of *changed* keys: if a fingerprint is pinned, mismatch rejects.
     */
    private inner class AcceptAllWithPinningRepository(private val pinnedFingerprint: String?) : com.jcraft.jsch.HostKeyRepository {
        private val pinned = pinnedFingerprint?.trim()?.lowercase()?.replace(":", "")

        override fun check(host: String, key: ByteArray): Int {
            if (pinned.isNullOrEmpty()) return com.jcraft.jsch.HostKeyRepository.OK
            val sha = MessageDigest.getInstance("SHA-256").digest(key).joinToString("") { "%02x".format(it) }
            return if (sha.equals(pinned, ignoreCase = true)) com.jcraft.jsch.HostKeyRepository.OK
            else com.jcraft.jsch.HostKeyRepository.CHANGED
        }

        override fun getKnownHostsRepositoryID(): String = "rivo-offline-host-key-pinning"
        override fun getHostKey(): Array<com.jcraft.jsch.HostKey> = emptyArray()
        override fun getHostKey(host: String, type: String?): Array<com.jcraft.jsch.HostKey> = emptyArray()
        override fun add(hostKey: com.jcraft.jsch.HostKey, ui: com.jcraft.jsch.UserInfo?) {}
        override fun remove(host: String, type: String?) {}
        override fun remove(host: String, type: String?, key: ByteArray?) {}
    }

    private class ProtectedSocketFactory(private val opener: (String, Int, Int) -> Socket) : SocketFactory {
        override fun createSocket(host: String, port: Int): Socket =
            opener(host, port, 10_000)

        override fun getInputStream(socket: Socket): InputStream = socket.getInputStream()

        override fun getOutputStream(socket: Socket): OutputStream = socket.getOutputStream()
    }
}
