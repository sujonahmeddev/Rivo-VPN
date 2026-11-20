package app.rivo.vpn.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.rivo.vpn.RivoApplication
import app.rivo.vpn.data.repository.AppLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Best-effort auto-connect after boot. Only reconnects to the previously selected
 * configuration, and only when the user enabled Auto Connect. VPN permission must
 * already be granted (it is, after the user connected once) — otherwise we log and skip.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as? RivoApplication ?: return
        val graph = app.graph
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val settings = graph.preferences.settings.first()
                val activeId = settings.activeConfigId
                if (settings.autoConnect && activeId != null) {
                    if (android.net.VpnService.prepare(context) == null) {
                        val start = Intent(context, RivoVpnService::class.java)
                            .setAction(RivoVpnService.ACTION_CONNECT)
                            .putExtra(RivoVpnService.EXTRA_CONFIG_ID, activeId)
                        androidx.core.content.ContextCompat.startForegroundService(context, start)
                        AppLog.info("BootReceiver", "Auto-connect started for saved configuration")
                    } else {
                        AppLog.warn("BootReceiver", "Auto-connect skipped: VPN permission not granted")
                    }
                }
            } catch (e: Exception) {
                AppLog.warn("BootReceiver", "Auto-connect failed: ${e.message}")
            } finally {
                pendingResult.finish()
            }
        }
    }
}
