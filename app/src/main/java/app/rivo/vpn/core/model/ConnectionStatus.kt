package app.rivo.vpn.core.model

/** Connection lifecycle states surfaced by the VPN service to the UI. */
enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    DISCONNECTING,
    FAILED
}

/** Result of a single history entry. */
enum class SessionResult {
    SUCCESS,
    FAILED,
    STOPPED
}

data class SessionStatistics(
    val bytesDownloaded: Long = 0,
    val bytesUploaded: Long = 0,
    val durationSeconds: Long = 0,
    val packetsDownloaded: Long = 0,
    val packetsUploaded: Long = 0
)
