package app.rivo.vpn.ui

import app.rivo.vpn.ui.screens.about.AboutInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * About-page data integrity: visible name, Telegram mapping, and the
 * no-invented-URLs rule. The strings.xml check reads the real resource file
 * (unit tests run with the module dir as working directory).
 */
class AboutInfoTest {

    @Test
    fun `visible app name is Rivo VPN`() {
        assertEquals("Rivo VPN", AboutInfo.APP_NAME)
        val strings = File("src/main/res/values/strings.xml").readText()
        assertTrue("launcher label must be the new name", strings.contains("<string name=\"app_name\">Rivo VPN</string>"))
    }

    @Test
    fun `telegram buttons map to the two distinct destinations`() {
        assertEquals("https://t.me/ItsRivo", AboutInfo.TELEGRAM_CHANNEL_URL)
        assertEquals("https://t.me/RivoDev", AboutInfo.TELEGRAM_CONTACT_URL)
        assertTrue(AboutInfo.TELEGRAM_CHANNEL_URL != AboutInfo.TELEGRAM_CONTACT_URL)
    }

    @Test
    fun `no legal URL is invented`() {
        assertNull(AboutInfo.PRIVACY_POLICY_URL)
        assertNull(AboutInfo.TERMS_URL)
    }

    @Test
    fun `licenses list actual components`() {
        val names = AboutInfo.LICENSES.map { it.first }
        assertTrue(names.any { it.contains("dnstt") })
        assertTrue(names.any { it.contains("JSch") })
        // DNSTT + SSH is the only protocol this app ships.
        assertEquals(listOf("DNSTT + SSH"), AboutInfo.BUNDLED_PROTOCOLS)
        assertTrue(AboutInfo.VALIDATION_ONLY_PROTOCOLS.isEmpty())
    }
}
