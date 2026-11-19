package app.rivo.vpn.net.tools

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.VpnService
import app.rivo.vpn.engine.EngineFactory
import app.rivo.vpn.core.model.VpnConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetAddress

data class DiagnosticItem(
    val name: String,
    val ok: Boolean,
    val detail: String
)

/** End-to-end connectivity checks. Every check performs real work — nothing is assumed. */
object ConnectionDiagnostics {

    suspend fun run(context: Context, activeConfig: VpnConfig?): List<DiagnosticItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<DiagnosticItem>()

        // 1. Network presence
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = manager.activeNetwork?.let { manager.getNetworkCapabilities(it) }
        val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        items += DiagnosticItem(
            "Network connectivity",
            hasInternet,
            if (hasInternet) "Active network reports internet access" else "No active network with internet capability"
        )

        // 2. DNS resolution (via the platform resolver, whatever network is active)
        val dnsOk = runCatching { InetAddress.getByName("one.one.one.one") != null }.getOrDefault(false)
        items += DiagnosticItem(
            "DNS resolution",
            dnsOk,
            if (dnsOk) "Platform resolver answered a lookup" else "Platform resolver failed — check DNS or connectivity"
        )

        // 3. VPN permission
        val vpnPrepared = VpnService.prepare(context) == null
        items += DiagnosticItem(
            "VPN permission",
            vpnPrepared,
            if (vpnPrepared) "Android VPN permission granted" else "VPN permission not granted — connect once from Home to approve it"
        )

        // 4. Selected configuration engine availability
        if (activeConfig == null) {
            items += DiagnosticItem("Selected configuration", false, "No configuration selected on Home")
        } else {
            val bundled = activeConfig.protocol.engineBundled
            items += DiagnosticItem(
                "Tunnel engine (${activeConfig.protocol.label})",
                bundled,
                if (bundled) "${activeConfig.protocol.label} has a built-in engine in this build"
                else "${activeConfig.protocol.label} requires an external engine — see docs/ENGINES.md"
            )
            // 5. Configuration would validate?
            val validation = EngineFactory.create(activeConfig.protocol) { true }.validateConfiguration(activeConfig)
            items += DiagnosticItem(
                "Configuration validity",
                validation.valid,
                if (validation.valid) "All ${activeConfig.protocol.label} fields pass validation"
                else validation.errors.joinToString("; ")
            )
        }

        // 6. Endpoint latency if we have a config
        activeConfig?.let { cfg ->
            val endpoint = TcpPing.ping(cfg.host, cfg.port, attempts = 2, timeoutMs = 2500)
            items += DiagnosticItem(
                "Endpoint latency (${cfg.host})",
                endpoint.avg >= 0,
                if (endpoint.avg >= 0) "TCP connect RTT avg ${endpoint.avg} ms" else "Endpoint did not accept a TCP connection"
            )
        }
        items
    }
}
