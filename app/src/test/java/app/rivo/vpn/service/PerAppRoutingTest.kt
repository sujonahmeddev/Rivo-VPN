package app.rivo.vpn.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for the central per-app routing resolver (Per-App VPN + Smart Split Tunneling). */
class PerAppRoutingTest {

    private val own = "app.rivo.vpn"

    @Test
    fun `disabled split tunneling means all apps`() {
        val d = PerAppRouting.resolve(enabled = false, mode = "exclude", selected = setOf("a.b"), ownPackage = own)
        assertEquals(RoutingMode.ALL_APPS, d.mode)
        assertTrue(d.allowed.isEmpty())
        assertEquals(setOf(own), d.disallowed) // own app always excluded so engines cannot loop
    }

    @Test
    fun `include mode with selection allows only selected`() {
        val d = PerAppRouting.resolve(enabled = true, mode = "include", selected = setOf("a.b", "c.d"), ownPackage = own)
        assertEquals(RoutingMode.SELECTED_ONLY, d.mode)
        assertEquals(setOf("a.b", "c.d"), d.allowed)
        assertTrue(d.disallowed.isEmpty())
    }

    @Test
    fun `exclude mode disallows selected plus own package`() {
        val d = PerAppRouting.resolve(enabled = true, mode = "exclude", selected = setOf("a.b"), ownPackage = own)
        assertEquals(RoutingMode.EXCLUDED, d.mode)
        assertEquals(setOf(own, "a.b"), d.disallowed)
        assertTrue(d.allowed.isEmpty())
    }

    @Test
    fun `include mode with empty selection falls back to all apps loudly`() {
        val d = PerAppRouting.resolve(enabled = true, mode = "include", selected = emptySet(), ownPackage = own)
        assertEquals(RoutingMode.ALL_APPS, d.mode)
        assertTrue(d.note.contains("empty selection"))
    }

    @Test
    fun `own package is stripped from selections`() {
        val d = PerAppRouting.resolve(enabled = true, mode = "include", selected = setOf(own, "a.b"), ownPackage = own)
        assertEquals(setOf("a.b"), d.allowed)
    }

    @Test
    fun `mode labels describe the effective mode`() {
        assertEquals("All apps", PerAppRouting.modeLabel(false, "exclude", 3))
        assertEquals("Selected apps only (2)", PerAppRouting.modeLabel(true, "include", 2))
        assertEquals("Excluded apps (1)", PerAppRouting.modeLabel(true, "exclude", 1))
    }
}
