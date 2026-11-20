package app.rivo.vpn.service

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.VpnService
import android.net.wifi.WifiInfo
import android.os.Build
import app.rivo.vpn.AppGraph
import app.rivo.vpn.core.model.ConnectionStatus
import app.rivo.vpn.data.repository.AppLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Network-triggered auto-connect (Phase 5).
 *
 * Registered once from [app.rivo.vpn.RivoApplication] for the process
 * lifetime and fed by ConnectivityManager's default-network callback. Rule
 * evaluation itself lives in [AutoConnectRules] (pure, unit-tested).
 *
 * Honest limits, by Android design:
 *  - The callback only runs while the process is alive; a force-stopped or
 *    swiped-away app cannot react until it is launched again (or the device
 *    reboots — BootReceiver covers that path). Nothing can change that
 *    without a persistent foreground service, which Rivo does not run.
 *  - VPN consent can never be requested from a callback: if
 *    [VpnService.prepare] has not been granted, the attempt is logged and
 *    skipped, never forced.
 *  - Duplicate/conflicting attempts are suppressed by status checks plus a
 *    debounce window.
 */
object AutoConnectManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var registered = false
    @Volatile private var lastAttemptAtMs = 0L
    private const val DEBOUNCE_MS = 20_000L

    fun start(context: Context, graph: AppGraph) {
        if (registered) return
        registered = true
        val appContext = context.applicationContext
        val manager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val caps = runCatching { manager.getNetworkCapabilities(network) }.getOrNull() ?: return
                val kind = when {
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkKind.WIFI
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkKind.MOBILE
                    else -> NetworkKind.OTHER
                }
                val ssid = if (kind == NetworkKind.WIFI) currentSsid(caps) else null
                onNetworkEvent(appContext, graph, kind, ssid)
            }
        }
        runCatching { manager.registerDefaultNetworkCallback(callback) }
            .onFailure { AppLog.warn("AutoConnect", "Could not register network callback: ${it.message}") }
    }

    private fun currentSsid(caps: NetworkCapabilities): String? {
        // SSID is only exposed via WifiInfo transport info (API 31+). On older
        // versions it stays null and SSID rules simply cannot match — the
        // generic Wi-Fi rule still can. No location permission is requested
        // just for this.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val info = caps.transportInfo as? WifiInfo ?: return null
        return info.ssid?.removeSurrounding("\"")?.takeIf { it.isNotEmpty() && it != "<unknown ssid>" }
    }

    private fun onNetworkEvent(context: Context, graph: AppGraph, kind: NetworkKind, ssid: String?) {
        // Never interrupt or duplicate an existing/in-flight session.
        when (VpnState.status.value) {
            ConnectionStatus.CONNECTED, ConnectionStatus.CONNECTING,
            ConnectionStatus.RECONNECTING, ConnectionStatus.DISCONNECTING,
            ConnectionStatus.BLOCKED -> return
            else -> Unit
        }
        val now = System.currentTimeMillis()
        if (now - lastAttemptAtMs < DEBOUNCE_MS) return
        scope.launch {
            val settings = runCatching { graph.preferences.settings.first() }.getOrNull() ?: return@launch
            val configId = settings.activeConfigId ?: return@launch
            if (!AutoConnectRules.shouldAutoConnect(settings, kind, ssid, configId)) return@launch
            // Re-check status inside the coroutine: a manual connect may have started meanwhile.
            if (VpnState.status.value == ConnectionStatus.CONNECTED ||
                VpnState.status.value == ConnectionStatus.CONNECTING
            ) return@launch
            if (VpnService.prepare(context) != null) {
                AppLog.warn("AutoConnect", "Rule matched on ${AutoConnectRules.describe(kind, ssid)} but VPN permission is not granted — connect once from the Home screen first")
                return@launch
            }
            lastAttemptAtMs = System.currentTimeMillis()
            AppLog.info("AutoConnect", "Auto-connect rule matched on ${AutoConnectRules.describe(kind, ssid)}")
            runCatching {
                val intent = Intent(context, RivoVpnService::class.java)
                    .setAction(RivoVpnService.ACTION_CONNECT)
                    .putExtra(RivoVpnService.EXTRA_CONFIG_ID, configId)
                androidx.core.content.ContextCompat.startForegroundService(context, intent)
            }.onFailure {
                AppLog.warn("AutoConnect", "Could not start the VPN service in the background: ${it.message}")
            }
        }
    }
}
