package app.rivo.vpn.service

import app.rivo.vpn.data.prefs.RivoSettings

enum class NetworkKind { WIFI, MOBILE, OTHER, NONE }

/**
 * Auto-connect rule evaluation (pure; ConnectivityManager/NetworkCallback
 * feed events in, this decides). Exactly one auto-connect attempt is made
 * per qualifying network event — the caller suppresses duplicates while a
 * connection is active or in flight.
 *
 * Rules:
 *  - the master "auto connect" toggle must be on,
 *  - per-network rules: Wi-Fi / mobile data / selected SSIDs,
 *  - a saved (active) configuration must exist,
 *  - Android VPN consent must already be granted (checked by the caller via
 *    VpnService.prepare(); consent can never be requested by a callback).
 */
object AutoConnectRules {

    fun shouldAutoConnect(
        settings: RivoSettings,
        kind: NetworkKind,
        ssid: String?,
        activeConfigId: String?
    ): Boolean {
        if (activeConfigId == null) return false
        return when (kind) {
            // Rule semantics: Wi-Fi/mobile participate in the master auto-connect
            // toggle; a selected-SSID rule stands on its own (joining one of MY
            // networks is itself the explicit instruction to connect).
            NetworkKind.WIFI -> (settings.autoConnect && settings.autoConnectWifi) || ssidRuleApplies(settings, ssid)
            NetworkKind.MOBILE -> settings.autoConnect && settings.autoConnectMobile
            NetworkKind.OTHER, NetworkKind.NONE -> false
        }
    }

    /** A selected-SSID rule fires when the joined SSID is on the user's list. */
    private fun ssidRuleApplies(settings: RivoSettings, ssid: String?): Boolean {
        val clean = ssid?.trim()?.removeSurrounding("\"")?.takeIf { it.isNotEmpty() && it != "<unknown ssid>" } ?: return false
        return settings.autoConnectSsids.any { it.equals(clean, ignoreCase = true) }
    }

    fun describe(kind: NetworkKind, ssid: String?): String = when (kind) {
        NetworkKind.WIFI -> if (!ssid.isNullOrBlank()) "Wi-Fi \"$ssid\"" else "Wi-Fi"
        NetworkKind.MOBILE -> "mobile data"
        NetworkKind.OTHER -> "another network"
        NetworkKind.NONE -> "no network"
    }
}
