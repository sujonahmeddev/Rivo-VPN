package app.rivo.vpn.engine.xray

import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig
import app.rivo.vpn.data.repository.AppLog
import app.rivo.vpn.engine.BaseTunnelEngine
import app.rivo.vpn.engine.ConnectionResult
import app.rivo.vpn.engine.EngineState
import app.rivo.vpn.engine.TunnelStream
import app.rivo.vpn.engine.ValidationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Real Xray-core engine. Protocol semantics, schemas and transport constraints are
 * taken verbatim from the pinned xray-core source (see XrayConfigBuilder).
 *
 * Traffic model (proxy mode): the Android VpnService owns the TUN; this engine runs the
 * Xray core listening on 127.0.0.1:<random port> (SOCKS, no-auth); per-flow streams opened
 * here dial that inbound. The app package is excluded from the TUN, so the core's own
 * server-bound sockets egress directly and can never loop back through the tunnel.
 *
 * Honesty contract: connect() reports failure with the core's own error text when the
 * core refuses the config or the server refuses the handshake. Nothing is simulated.
 */
class XrayEngine(protocol: Protocol) : BaseTunnelEngine(protocol) {

    private val lock = Any()
    @Volatile private var controller: libv2ray.CoreController? = null
    @Volatile private var localSocksPort: Int = -1

    override suspend fun validateConfiguration(config: VpnConfig): ValidationResult {
        val errors = validateHostAndPort(config).toMutableList()
        errors += XrayConfigBuilder.validate(config)
        return if (errors.isEmpty()) ValidationResult.ok() else ValidationResult.fail(errors.distinct())
    }

    override suspend fun connect(config: VpnConfig): ConnectionResult = withContext(Dispatchers.IO) {
        this@XrayEngine.config = config
        val validation = validateConfiguration(config)
        if (!validation.valid) return@withContext ConnectionResult(false, validation.errors.joinToString("; "))

        setState(EngineState.CONNECTING, "Starting Xray-core")
        val started = System.currentTimeMillis()

        // 1) Native runtime must be alive; failure here is explicit, never a fake success.
        try {
            XrayRuntime.ensureInitialized()
        } catch (t: Throwable) {
            val detail = t.message ?: "native library unavailable"
            setState(EngineState.FAILED, detail)
            log("ERROR", detail)
            return@withContext ConnectionResult(false, detail)
        }

        // 2) Build + start the core on a private local port.
        val port = XrayRuntime.findFreePort()
        val json = try {
            XrayConfigBuilder.build(config, port)
        } catch (e: IllegalArgumentException) {
            setState(EngineState.FAILED, e.message)
            return@withContext ConnectionResult(false, e.message ?: "Invalid Xray configuration")
        }

        synchronized(lock) {
            stopControllerLocked()
            val callback = object : libv2ray.CoreCallbackHandler {
                override fun startup(): Long = 0L
                override fun shutdown(): Long = 0L
                override fun onEmitStatus(l: Long, s: String?): Long {
                    s?.takeIf { it.isNotBlank() }?.let { log("INFO", "xray: $it") }
                    return 0L
                }
            }
            val newController = try {
                libv2ray.Libv2ray.newCoreController(callback)
            } catch (e: Exception) {
                setState(EngineState.FAILED, "Could not create the Xray controller: ${e.message}")
                return@withContext ConnectionResult(false, "Could not create the Xray controller: ${e.message}")
            }
            try {
                newController.startLoop(json, 0)
            } catch (e: Exception) {
                val detail = buildString {
                    append("Xray-core refused the configuration")
                    e.message?.let { append(": ").append(it) }
                }
                setState(EngineState.FAILED, detail)
                log("ERROR", detail)
                runCatching { newController.stopLoop() }
                return@withContext ConnectionResult(false, detail)
            }
            controller = newController
            localSocksPort = port
        }

        // 3) Confirm the local inbound actually accepts connections (bounded).
        val reachable = awaitLocalInbound(port, timeoutMs = 2500)
        if (!reachable) {
            synchronized(lock) { stopControllerLocked() }
            setState(EngineState.FAILED, "Xray-core started but the local inbound is not accepting connections")
            return@withContext ConnectionResult(false, "The Xray core did not open its local SOCKS inbound")
        }

        sessionStartedAt = System.currentTimeMillis()
        setState(EngineState.READY, "Xray-core running")
        log("INFO", "Xray-core started (${config.protocol.label}) in ${System.currentTimeMillis() - started} ms")
        ConnectionResult(true, latencyMs = System.currentTimeMillis() - started)
    }

    override suspend fun openStream(host: String, port: Int): TunnelStream = withContext(Dispatchers.IO) {
        val localPort = localSocksPort
        if (localPort <= 0) throw IllegalStateException("Xray engine is not connected")
        val socket = LocalSocksClient.connect(localPort, host, port, timeoutMs = 12_000)
        // Closing either wrapped stream closes the underlying socket (java.net.Socket semantics).
        countingStream("$host:$port", socket.getInputStream(), socket.getOutputStream())
    }

    override suspend fun disconnect() {
        synchronized(lock) { stopControllerLocked() }
        sessionStartedAt = null
        setState(EngineState.CLOSED, "Xray-core stopped")
        log("INFO", "Xray-core stopped")
    }

    override fun cleanup() {
        synchronized(lock) { stopControllerLocked() }
        super.cleanup()
    }

    private fun stopControllerLocked() {
        val current = controller
        controller = null
        localSocksPort = -1
        if (current != null) {
            runCatching { current.stopLoop() }
        }
    }

    private fun awaitLocalInbound(port: Int, timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val controllerNow = controller
            if (controllerNow != null) {
                val probe = runCatching {
                    java.net.Socket().use { s ->
                        s.connect(java.net.InetSocketAddress("127.0.0.1", port), 400)
                        true
                    }
                }.getOrDefault(false)
                if (probe) return true
            }
            Thread.sleep(60)
        }
        return false
    }
}
