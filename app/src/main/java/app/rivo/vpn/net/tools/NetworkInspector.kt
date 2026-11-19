package app.rivo.vpn.net.tools

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import java.net.NetworkInterface

/** Read-only snapshot of the device's current network — everything here is OS-reported. */
data class NetworkSnapshot(
    val transport: String,
    val metered: Boolean,
    val downstreamKbps: Long,
    val upstreamKbps: Long,
    val ipv4Addresses: List<String>,
    val dnsServersNote: String
)

object NetworkInspector {

    fun snapshot(context: Context): NetworkSnapshot {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = manager.activeNetwork
        val caps = network?.let { manager.getNetworkCapabilities(it) }

        val transport = when {
            caps == null -> "None"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Other"
        }
        val downstream = caps?.linkDownstreamBandwidthKbps?.toLong() ?: 0L
        val upstream = caps?.linkUpstreamBandwidthKbps?.toLong() ?: 0L

        val ipv4 = mutableListOf<String>()
        try {
            NetworkInterface.getNetworkInterfaces()?.toList()?.forEach { intf ->
                intf.inetAddresses?.toList()?.forEach { address ->
                    val host = address.hostAddress ?: return@forEach
                    if (!address.isLoopbackAddress && ':' !in host) ipv4 += host
                }
            }
        } catch (_: Exception) { /* enumeration can fail on restricted devices */ }

        return NetworkSnapshot(
            transport = transport,
            metered = manager.isActiveNetworkMetered,
            downstreamKbps = downstream,
            upstreamKbps = upstream,
            ipv4Addresses = ipv4,
            dnsServersNote = "DNS servers come from the active network (or the tunnel DNS while connected)"
        )
    }
}
