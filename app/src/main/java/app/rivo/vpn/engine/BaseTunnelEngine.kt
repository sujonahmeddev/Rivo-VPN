package app.rivo.vpn.engine

import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig
import app.rivo.vpn.core.util.Redactor
import java.io.Closeable
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

abstract class BaseTunnelEngine(override val protocol: Protocol) : TunnelEngine {

    @Volatile protected var protector: ((Socket) -> Boolean)? = null
    @Volatile protected var config: VpnConfig? = null

    protected val logBuffer = mutableListOf<EngineLogEntry>()
    protected val stateLock = Any()
    protected var state: EngineState = EngineState.IDLE
    protected var stateDetail: String? = null

    protected val activeStreams = AtomicInteger(0)
    protected val bytesDown = AtomicLong(0)
    protected val bytesUp = AtomicLong(0)
    @Volatile protected var sessionStartedAt: Long? = null

    override fun attachProtector(protector: (Socket) -> Boolean) {
        this.protector = protector
    }

    /**
     * Creates an *unconnected* socket that is excluded from the VPN interface.
     *
     * Protection contract (fail-closed — this is the fix for the recurring
     * "protect failed" connection bug):
     *  - The protector installed by the VPN service (`VpnService.protect`) is invoked
     *    on the fresh socket **before** any `connect()` call, while the TUN interface
     *    already exists (the service establishes the TUN before connecting engines).
     *  - If the protector returns `false` or throws, the socket is closed and an
     *    [java.io.IOException] is raised. The socket is never silently used
     *    unprotected — an unprotected engine socket would be routed back into the
     *    TUN and create a routing loop.
     *  - If no protector was installed at all, non-loopback destinations are refused
     *    for the same reason. Loopback destinations (e.g. the DNSTT delegate's local
     *    SSH endpoint, Xray's local SOCKS inbound) never enter the TUN and are the
     *    only exemption.
     */
    protected fun newProtectedSocket(description: String, destinationHost: String): Socket {
        val socket = Socket()
        val protect = this.protector
        when {
            protect != null -> {
                val protectedOk = try {
                    protect(socket)
                } catch (e: Exception) {
                    runCatching { socket.close() }
                    throw java.io.IOException(
                        "Could not exclude $description from the VPN interface (protector threw: ${e.message})", e
                    )
                }
                if (!protectedOk) {
                    runCatching { socket.close() }
                    throw java.io.IOException("Could not exclude $description from the VPN interface (protect failed)")
                }
            }
            isLoopbackHost(destinationHost) -> {
                // Loopback traffic is never routed into the TUN; no protection needed.
                log("INFO", "$description targets loopback ($destinationHost); protection not required")
            }
            else -> {
                runCatching { socket.close() }
                throw java.io.IOException(
                    "No VPN socket protector is installed; refusing to open an unprotected $description " +
                        "to $destinationHost (it would be routed back into the VPN interface)"
                )
            }
        }
        socket.tcpNoDelay = true
        socket.keepAlive = true
        return socket
    }

    protected fun protectedSocket(host: String, port: Int, timeoutMs: Int): Socket {
        val socket = newProtectedSocket("engine socket", host)
        try {
            socket.connect(InetSocketAddress(host, port), timeoutMs)
        } catch (e: Exception) {
            runCatching { socket.close() }
            throw e
        }
        return socket
    }

    private fun isLoopbackHost(host: String): Boolean {
        val normalized = host.trim().lowercase().removeSurrounding("[", "]")
        return normalized == "localhost" || normalized == "::1" || normalized.startsWith("127.")
    }

    protected fun log(level: String, message: String) {
        synchronized(logBuffer) {
            logBuffer.add(EngineLogEntry(System.currentTimeMillis(), level, Redactor.safe(message)))
            if (logBuffer.size > 200) logBuffer.removeAt(0)
        }
    }

    protected fun setState(newState: EngineState, detail: String? = null) {
        synchronized(stateLock) {
            state = newState
            stateDetail = detail
        }
    }

    override fun getStatus(): EngineStatus = synchronized(stateLock) { EngineStatus(state, stateDetail) }

    override fun getStatistics(): EngineStatistics = EngineStatistics(
        bytesDownloaded = bytesDown.get(),
        bytesUploaded = bytesUp.get(),
        activeStreams = activeStreams.get(),
        sessionStartedAt = sessionStartedAt
    )

    override fun getLogs(): List<EngineLogEntry> = synchronized(logBuffer) { logBuffer.toList() }

    override fun cleanup() {
        setState(EngineState.CLOSED)
    }

    protected fun validateHostAndPort(config: VpnConfig): List<String> {
        val errors = mutableListOf<String>()
        val host = config.host.trim()
        if (host.isEmpty()) errors += "Host must not be empty"
        else if (!host.matches(Regex("^[A-Za-z0-9]([A-Za-z0-9.\\-]*[A-Za-z0-9])?$")) &&
            !host.matches(Regex("^\\[[0-9A-Fa-f:.]+]$")) &&
            !host.contains(':')
        ) errors += "Host contains invalid characters"
        if (config.port !in 1..65535) errors += "Port must be between 1 and 65535"
        // Reject nonsense IPv4 literals like 999.1.2.3
        if (host.matches(Regex("^(\\d{1,3}\\.){3}\\d{1,3}$"))) {
            if (host.split('.').any { (it.toIntOrNull() ?: 256) > 255 }) errors += "IPv4 address octets must be 0-255"
        }
        return errors
    }

    /** Wraps a stream pair and counts bytes for engine statistics. */
    protected fun countingStream(description: String, input: InputStream, output: OutputStream): TunnelStream {
        return CountingTunnelStream(description, input, output, bytesUp, bytesDown, activeStreams)
    }
}

internal class CountingTunnelStream(
    override val remoteDescription: String,
    input: InputStream,
    output: OutputStream,
    private val upCounter: AtomicLong,
    private val downCounter: AtomicLong,
    private val streamCounter: AtomicInteger
) : TunnelStream {

    override val input: InputStream = object : InputStream() {
        override fun read(): Int {
            val v = input.read()
            if (v >= 0) downCounter.incrementAndGet()
            return v
        }
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = input.read(b, off, len)
            if (n > 0) downCounter.addAndGet(n.toLong())
            return n
        }
        override fun close() = input.close()
    }

    override val output: OutputStream = object : OutputStream() {
        override fun write(b: Int) { output.write(b); upCounter.incrementAndGet() }
        override fun write(b: ByteArray, off: Int, len: Int) {
            output.write(b, off, len); upCounter.addAndGet(len.toLong())
        }
        override fun flush() = output.flush()
        override fun close() = output.close()
    }

    init { streamCounter.incrementAndGet() }

    @Volatile private var closed = false

    override fun close() {
        if (closed) return
        closed = true
        runCatching { input.close() }
        runCatching { output.close() }
        streamCounter.decrementAndGet()
    }

    override fun closeWriteSide() {
        runCatching { output.close() }
    }
}

/** Base64 helper for proxy auth headers — delegates to the shared codec. */
internal fun base64(bytes: ByteArray): String = app.rivo.vpn.core.security.Base64Codec.encode(bytes)
