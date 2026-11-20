package app.rivo.vpn.service

import app.rivo.vpn.core.model.ConnectionStatus
import app.rivo.vpn.core.model.Protocol
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Process-wide bridge between [RivoVpnService] and the UI. The service writes,
 * ViewModels collect. Never carries credentials.
 */
object VpnState {
    val status = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    val errorMessage = MutableStateFlow<String?>(null)
    val activeConfigId = MutableStateFlow<String?>(null)
    val activeConfigName = MutableStateFlow<String?>(null)
    val activeHost = MutableStateFlow<String?>(null)
    val activeProtocol = MutableStateFlow<Protocol?>(null)
    val sessionStartedAt = MutableStateFlow<Long?>(null)

    // Cumulative session counters
    val bytesDownloaded = MutableStateFlow(0L)
    val bytesUploaded = MutableStateFlow(0L)
    val packetsDownloaded = MutableStateFlow(0L)
    val packetsUploaded = MutableStateFlow(0L)

    // Instantaneous throughput (bytes/sec), updated once per second
    val speedDown = MutableStateFlow(0L)
    val speedUp = MutableStateFlow(0L)

    val pingMs = MutableStateFlow<Long?>(null)
    val publicIp = MutableStateFlow<String?>(null)

    private var previousDown = 0L
    private var previousUp = 0L
    private var previousSampleAt = 0L

    fun resetCounters() {
        bytesDownloaded.value = 0; bytesUploaded.value = 0
        packetsDownloaded.value = 0; packetsUploaded.value = 0
        speedDown.value = 0; speedUp.value = 0
        previousDown = 0; previousUp = 0; previousSampleAt = 0
        pingMs.value = null
    }

    fun updateCounters(down: Long, up: Long, packetsDown: Long, packetsUp: Long) {
        val now = System.currentTimeMillis()
        // Millisecond-precision rates from real counter deltas (previously the
        // elapsed time was truncated to whole seconds, distorting every rate).
        val downBps = SpeedMath.bytesPerSecond(previousDown, previousSampleAt, down, now)
        val upBps = SpeedMath.bytesPerSecond(previousUp, previousSampleAt, up, now)
        speedDown.value = downBps
        speedUp.value = upBps
        previousDown = down; previousUp = up; previousSampleAt = now
        bytesDownloaded.value = down; bytesUploaded.value = up
        packetsDownloaded.value = packetsDown; packetsUploaded.value = packetsUp
    }
}
