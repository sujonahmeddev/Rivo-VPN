package app.rivo.vpn.ui

import app.rivo.vpn.ui.navigation.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Navigation-architecture invariants behind the Profile→Settings bug fix.
 *
 * The bug: tab destinations were entered through two inconsistent policies
 * (bottom bar: state-saving tab pattern; Profile icon: plain push), which
 * corrupted the tab back stack. The fix routes EVERY tab entry through the
 * single policy, classified by [Routes.isTabRoute]. These tests pin the
 * classification that RivoApp.navigateBottom enforces with require().
 *
 * The tap sequences themselves (Home → Profile → Settings → Home/Configs/
 * Tools/Back, repeated, recreation) are device tests — no emulator exists in
 * this environment, so they are recorded as BLOCKED in RIVO_BUGFIX_REPORT.md
 * rather than claimed here.
 */
class RoutesNavigationTest {

    @Test
    fun `exactly four tab destinations exist`() {
        assertEquals(
            setOf(Routes.HOME, Routes.CONFIGS, Routes.TOOLS, Routes.SETTINGS),
            Routes.BOTTOM_ROUTES
        )
    }

    @Test
    fun `all bottom bar destinations classify as tab routes`() {
        assertTrue(Routes.isTabRoute(Routes.HOME))
        assertTrue(Routes.isTabRoute(Routes.CONFIGS))
        assertTrue(Routes.isTabRoute(Routes.TOOLS))
        assertTrue(Routes.isTabRoute(Routes.SETTINGS))
    }

    @Test
    fun `detail destinations never classify as tab routes`() {
        // Entering any of these with the tab policy would be as wrong as the
        // original bug in reverse; they must stay plain push/pop destinations.
        listOf(
            Routes.CUSTOM, Routes.DEVICE_ACCESS, Routes.LOGS, Routes.HISTORY,
            Routes.ABOUT, Routes.QR, Routes.DNSTT_SSH, Routes.SUBSCRIPTIONS,
            Routes.PER_APP, Routes.SPLIT,
            Routes.collectionDetail("x"), Routes.export("all"), Routes.tool("ping")
        ).forEach { route -> assertFalse("route $route must not be a tab route", Routes.isTabRoute(route)) }
    }

    @Test
    fun `null and unknown routes are not tab routes`() {
        assertFalse(Routes.isTabRoute(null))
        assertFalse(Routes.isTabRoute(""))
        assertFalse(Routes.isTabRoute("settings/extra"))
        assertFalse(Routes.isTabRoute(Routes.TOOL)) // pattern route, not a tab
    }

    @Test
    fun `start destination is a tab route`() {
        // navigateBottom pops up to HOME with saveState; HOME being the start
        // destination and a tab is what makes Back land/exit correctly.
        assertTrue(Routes.isTabRoute(Routes.HOME))
    }
}
