package app.rivo.vpn.service

import app.rivo.vpn.data.prefs.RivoSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Kill-switch policy + auto-connect rule evaluation. */
class KillSwitchAndAutoConnectTest {

    @Test
    fun `kill switch blocks only when armed and not user-initiated`() {
        assertTrue(KillSwitch.shouldBlock(killSwitchEnabled = true, userInitiatedDisconnect = false))
        assertFalse(KillSwitch.shouldBlock(killSwitchEnabled = true, userInitiatedDisconnect = true))
        assertFalse(KillSwitch.shouldBlock(killSwitchEnabled = false, userInitiatedDisconnect = false))
        assertFalse(KillSwitch.shouldBlock(killSwitchEnabled = false, userInitiatedDisconnect = true))
    }

    @Test
    fun `blockade description is honest about selected-only scope`() {
        assertTrue(KillSwitch.blockadeDescription(RoutingMode.SELECTED_ONLY).contains("only the apps allowed"))
        assertTrue(KillSwitch.blockadeDescription(RoutingMode.ALL_APPS).contains("all internet traffic is blocked"))
    }

    private fun settings(
        autoConnect: Boolean = true,
        wifi: Boolean = false,
        mobile: Boolean = false,
        ssids: Set<String> = emptySet()
    ) = RivoSettings(
        autoConnect = autoConnect,
        autoConnectWifi = wifi,
        autoConnectMobile = mobile,
        autoConnectSsids = ssids
    )

    @Test
    fun `no saved config means no auto-connect`() {
        assertFalse(AutoConnectRules.shouldAutoConnect(settings(wifi = true), NetworkKind.WIFI, "Home", null))
    }

    @Test
    fun `wifi rule requires master toggle and wifi rule`() {
        assertTrue(AutoConnectRules.shouldAutoConnect(settings(wifi = true), NetworkKind.WIFI, "AnyNet", "cfg"))
        assertFalse(AutoConnectRules.shouldAutoConnect(settings(wifi = true, autoConnect = false), NetworkKind.WIFI, "AnyNet", "cfg"))
        assertFalse(AutoConnectRules.shouldAutoConnect(settings(wifi = false), NetworkKind.WIFI, "AnyNet", "cfg"))
    }

    @Test
    fun `mobile rule is independent of wifi rule`() {
        assertTrue(AutoConnectRules.shouldAutoConnect(settings(mobile = true), NetworkKind.MOBILE, null, "cfg"))
        assertFalse(AutoConnectRules.shouldAutoConnect(settings(mobile = false, wifi = true), NetworkKind.MOBILE, null, "cfg"))
    }

    @Test
    fun `selected SSID triggers even with generic wifi rule off`() {
        val s = settings(wifi = false, ssids = setOf("HomeWiFi"))
        assertTrue(AutoConnectRules.shouldAutoConnect(s, NetworkKind.WIFI, "HomeWiFi", "cfg"))
        assertTrue(AutoConnectRules.shouldAutoConnect(s, NetworkKind.WIFI, "\"homewifi\"", "cfg")) // quoted + case-insensitive
        assertFalse(AutoConnectRules.shouldAutoConnect(s, NetworkKind.WIFI, "CoffeeShop", "cfg"))
        assertFalse(AutoConnectRules.shouldAutoConnect(s, NetworkKind.WIFI, "<unknown ssid>", "cfg"))
        assertFalse(AutoConnectRules.shouldAutoConnect(s, NetworkKind.WIFI, null, "cfg"))
    }

    @Test
    fun `other and none networks never auto-connect`() {
        assertFalse(AutoConnectRules.shouldAutoConnect(settings(wifi = true, mobile = true), NetworkKind.OTHER, null, "cfg"))
        assertFalse(AutoConnectRules.shouldAutoConnect(settings(wifi = true, mobile = true), NetworkKind.NONE, null, "cfg"))
    }

    @Test
    fun `describe names the trigger`() {
        assertEquals("Wi-Fi \"Home\"", AutoConnectRules.describe(NetworkKind.WIFI, "Home"))
        assertEquals("mobile data", AutoConnectRules.describe(NetworkKind.MOBILE, null))
    }
}
