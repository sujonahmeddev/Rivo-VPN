package app.rivo.vpn.ui.screens.home

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.rivo.vpn.AppGraph
import app.rivo.vpn.core.model.ConnectionStatus
import app.rivo.vpn.core.model.VpnConfig
import app.rivo.vpn.data.prefs.RivoSettings
import app.rivo.vpn.net.tools.IpLookup
import app.rivo.vpn.service.RivoVpnService
import app.rivo.vpn.service.VpnState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HomeViewModel(private val graph: AppGraph) : ViewModel() {

    val status = VpnState.status
    val errorMessage = VpnState.errorMessage
    val activeConfigId = VpnState.activeConfigId
    val activeConfigName = VpnState.activeConfigName
    val activeHost = VpnState.activeHost
    val activeProtocol = VpnState.activeProtocol
    val sessionStartedAt = VpnState.sessionStartedAt
    val bytesDownloaded = VpnState.bytesDownloaded
    val bytesUploaded = VpnState.bytesUploaded
    val speedDown = VpnState.speedDown
    val speedUp = VpnState.speedUp
    val pingMs = VpnState.pingMs
    val publicIp = VpnState.publicIp

    val settings: StateFlow<RivoSettings> = graph.preferences.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RivoSettings())

    val recentHistory = graph.historyRepository.observeRecent(3)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedConfig = MutableStateFlow<VpnConfig?>(null)
    val selectedConfig: StateFlow<VpnConfig?> = _selectedConfig

    private val _graphSamples = MutableStateFlow<List<Long>>(emptyList())
    val graphSamples: StateFlow<List<Long>> = _graphSamples

    private var ipFetchedForSession = false

    init {
        // Rolling 60-second throughput window for the live graph (real samples only).
        viewModelScope.launch {
            while (true) {
                delay(1000)
                val now = VpnState.status.value
                if (now == ConnectionStatus.CONNECTED) {
                    val combined = VpnState.speedDown.value + VpnState.speedUp.value
                    _graphSamples.value = (_graphSamples.value + combined).takeLast(60)
                } else if (now != ConnectionStatus.CONNECTED && now != ConnectionStatus.CONNECTING && _graphSamples.value.isNotEmpty()) {
                    _graphSamples.value = emptyList()
                }
            }
        }
        // Resolve which configuration is "selected": user's active choice, else the most recent one.
        viewModelScope.launch {
            graph.preferences.settings.collect { settings ->
                val configs = graph.configRepository.getAll()
                val selected = settings.activeConfigId?.let { id -> configs.find { it.id == id } }
                    ?: configs.maxByOrNull { it.updatedAt }
                _selectedConfig.value = selected
            }
        }
        // Fetch the public IP once per connected session (through the tunnel when connected).
        viewModelScope.launch {
            status.collect { current ->
                if (current == ConnectionStatus.CONNECTED && !ipFetchedForSession) {
                    ipFetchedForSession = true
                    val info = withContext(Dispatchers.IO) { runCatching { IpLookup.lookup() }.getOrNull() }
                    VpnState.publicIp.value = info?.ip ?: "Unavailable"
                } else if (current == ConnectionStatus.DISCONNECTED || current == ConnectionStatus.FAILED) {
                    ipFetchedForSession = false
                }
            }
        }
    }

    fun connect(context: Context) {
        viewModelScope.launch {
            if (_selectedConfig.value == null) {
                // Try to load one more time — maybe a config was just created.
                val configs = graph.configRepository.getAll()
                _selectedConfig.value = graph.preferences.settings.first().activeConfigId?.let { id -> configs.find { it.id == id } }
                    ?: configs.maxByOrNull { it.updatedAt }
            }
            val config = _selectedConfig.value
            if (config == null) {
                VpnState.errorMessage.value = "No configuration selected. Import a .rivo file or create one in Configs."
                VpnState.status.value = ConnectionStatus.FAILED
                return@launch
            }
            val intent = Intent(context, RivoVpnService::class.java)
                .setAction(RivoVpnService.ACTION_CONNECT)
                .putExtra(RivoVpnService.EXTRA_CONFIG_ID, config.id)
            androidx.core.content.ContextCompat.startForegroundService(context, intent)
        }
    }

    fun disconnect(context: Context) {
        val intent = Intent(context, RivoVpnService::class.java).setAction(RivoVpnService.ACTION_DISCONNECT)
        context.startService(intent)
    }

    fun clearError() {
        VpnState.errorMessage.value = null
        if (VpnState.status.value == ConnectionStatus.FAILED) {
            VpnState.status.value = ConnectionStatus.DISCONNECTED
        }
    }

    fun selectConfig(configId: String) {
        viewModelScope.launch {
            graph.preferences.setActiveConfigId(configId)
        }
    }
}
