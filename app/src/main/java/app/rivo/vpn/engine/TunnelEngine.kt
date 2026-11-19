package app.rivo.vpn.engine

import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig
import java.io.Closeable
import java.io.InputStream
import java.io.OutputStream
import java.net.Socket

data class ValidationResult(val valid: Boolean, val errors: List<String>) {
    companion object {
        fun ok() = ValidationResult(true, emptyList())
        fun fail(errors: List<String>) = ValidationResult(false, errors)
        fun fail(error: String) = ValidationResult(false, listOf(error))
    }
}

data class ConnectionResult(
    val success: Boolean,
    val error: String? = null,
    val latencyMs: Long? = null
)

data class EngineStatistics(
    val bytesDownloaded: Long = 0,
    val bytesUploaded: Long = 0,
    val activeStreams: Int = 0,
    val sessionStartedAt: Long? = null
)

data class EngineStatus(
    val state: EngineState,
    val detail: String? = null
)

enum class EngineState { IDLE, CONNECTING, READY, FAILED, CLOSED }

data class EngineLogEntry(val timestamp: Long, val level: String, val message: String)

/**
 * A connected bidirectional stream to a destination host through the tunnel.
 * Implemented over real sockets / SSH channels — never over emulated pipes.
 */
interface TunnelStream : Closeable {
    val remoteDescription: String
    val input: InputStream
    val output: OutputStream

    /** Best-effort half-close of the write side. Falls back to full close when the engine cannot half-close. */
    fun closeWriteSide()
}

/**
 * Common engine contract. Implementations must be genuine: connect() must establish
 * and authenticate a real session, and openStream() must produce streams that carry
 * real bytes. Engines that are not bundled in this build report that honestly.
 */
interface TunnelEngine {
    val protocol: Protocol

    suspend fun validateConfiguration(config: VpnConfig): ValidationResult

    /** Establish and authenticate the tunnel session (does not by itself move traffic). */
    suspend fun connect(config: VpnConfig): ConnectionResult

    /** Open a TCP stream to [host]:[port] through the established tunnel. */
    suspend fun openStream(host: String, port: Int): TunnelStream

    fun getStatus(): EngineStatus
    fun getStatistics(): EngineStatistics
    fun getLogs(): List<EngineLogEntry>

    suspend fun disconnect()
    fun cleanup()

    /**
     * The VPN service installs a protector so every engine socket is excluded from the
     * TUN (prevents routing loops). Called before connect().
     */
    fun attachProtector(protector: (Socket) -> Boolean)
}
