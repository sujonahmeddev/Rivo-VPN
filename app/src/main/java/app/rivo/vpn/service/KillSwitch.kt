package app.rivo.vpn.service

/**
 * Kill-switch policy (pure decision logic; the service acts on it).
 *
 * Rivo's kill switch is an APP-LEVEL blockade: when a live session dies
 * unexpectedly while the switch is armed, the service keeps a TUN interface
 * up that blackholes all traffic (default routes in, nothing ever written
 * out) until the user reconnects or explicitly disconnects. It is NOT
 * Android's Always-on VPN lockdown mode — that stronger guarantee can only
 * be enabled by the user in system Settings (Settings → Network → VPN →
 * Rivo VPN → "Block connections without VPN") and cannot be enabled
 * programmatically. The UI says exactly this; nothing here pretends otherwise.
 */
object KillSwitch {

    /** Should an unexpected tunnel death engage the traffic blockade? */
    fun shouldBlock(killSwitchEnabled: Boolean, userInitiatedDisconnect: Boolean): Boolean =
        killSwitchEnabled && !userInitiatedDisconnect

    /** Human-readable blockade summary for UI and notification text. */
    fun blockadeDescription(mode: RoutingMode): String = when (mode) {
        RoutingMode.SELECTED_ONLY -> "Kill switch active — tunnel is down; only the apps allowed through the VPN are blocked, other apps are unaffected"
        else -> "Kill switch active — tunnel is down; all internet traffic is blocked until you reconnect or disconnect"
    }
}
