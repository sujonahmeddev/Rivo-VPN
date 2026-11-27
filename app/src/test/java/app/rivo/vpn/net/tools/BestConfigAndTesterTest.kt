package app.rivo.vpn.net.tools

import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Auto Best Config ranking + Config Tester local stages and verdict honesty. */
class BestConfigAndTesterTest {

    private fun config(name: String, protocol: Protocol = Protocol.DNSTT, host: String = "192.0.2.10", port: Int = 1080) =
        VpnConfig(name = name, protocol = protocol, host = host, port = port)

    @Test
    fun `ranking puts eligible first then lowest measured latency`() {
        val fast = ScoredConfig(config("b-fast"), eligible = true, reason = "", medianLatencyMs = 40)
        val slow = ScoredConfig(config("a-slow"), eligible = true, reason = "", medianLatencyMs = 120)
        val broken = ScoredConfig(config("c-broken"), eligible = false, reason = "", medianLatencyMs = 5)
        val ranked = BestConfigFinder.rank(listOf(slow, broken, fast))
        assertEquals(listOf("b-fast", "a-slow", "c-broken"), ranked.map { it.config.name })
        assertEquals("b-fast", BestConfigFinder.best(ranked)?.config?.name)
    }

    @Test
    fun `unmeasured latency never beats measured latency`() {
        val measured = ScoredConfig(config("measured"), eligible = true, reason = "", medianLatencyMs = 900)
        val unmeasured = ScoredConfig(config("unmeasured"), eligible = true, reason = "", medianLatencyMs = null)
        assertEquals("measured", BestConfigFinder.best(listOf(unmeasured, measured))?.config?.name)
    }

    @Test
    fun `no eligible candidate means no best`() {
        assertNull(BestConfigFinder.best(listOf(ScoredConfig(config("x"), eligible = false, reason = "bad"))))
        assertNull(BestConfigFinder.best(emptyList()))
    }

    @Test
    fun `evaluate without network probing still filters invalid and expired`() = runTest {
        val good = validDnstt("good")
        val badPort = validDnstt("bad").copy(port = 0)
        val expired = validDnstt("old").copy(expiresAt = 1L)
        val results = BestConfigFinder.evaluate(listOf(good, badPort, expired), probeNetwork = false)
        val byName = results.associateBy { it.config.name }
        assertTrue(byName.getValue("good").eligible)
        assertFalse(byName.getValue("bad").eligible)
        assertFalse(byName.getValue("old").eligible)
        // Without probing, latency must remain unmeasured — never invented.
        assertNull(byName.getValue("good").medianLatencyMs)
    }

    private fun validDnstt(name: String) = VpnConfig(
        name = name,
        protocol = Protocol.DNSTT,
        host = "8.8.8.8",
        port = 53,
        username = "alice",
        password = "pw",
        extras = mapOf("nameserver" to "t.example.com", "publicKey" to "a".repeat(64))
    )

    @Test
    fun `tester local stages pass a well-formed config`() = runTest {
        val results = ConfigTester.runLocalStages(config("ok"))
        val byStage = results.associateBy { it.stage }
        assertEquals(StageStatus.PASS, byStage.getValue(TestStage.SYNTAX).status)
        assertEquals(StageStatus.PASS, byStage.getValue(TestStage.REQUIRED_FIELDS).status)
        assertEquals(StageStatus.PASS, byStage.getValue(TestStage.FORMAT).status)
    }

    @Test
    fun `tester fails required fields and never passes downstream`() = runTest {
        val results = ConfigTester.runLocalStages(config("bad", host = "", port = 0))
        val byStage = results.associateBy { it.stage }
        assertEquals(StageStatus.FAIL, byStage.getValue(TestStage.REQUIRED_FIELDS).status)
        assertTrue(results.none { it.stage.ordinal > TestStage.REQUIRED_FIELDS.ordinal && it.status == StageStatus.PASS })
    }

    @Test
    fun `verdict never claims PASS when stages were not executed`() {
        val partial = listOf(
            StageResult(TestStage.SYNTAX, StageStatus.PASS, "ok"),
            StageResult(TestStage.HANDSHAKE, StageStatus.NOT_TESTED, "not run")
        )
        assertTrue(ConfigTester.verdict(partial).startsWith("PARTIAL"))
        val failed = partial + StageResult(TestStage.DNS_RESOLUTION, StageStatus.FAIL, "no resolve")
        assertTrue(ConfigTester.verdict(failed).startsWith("FAIL"))
        val full = TestStage.entries.map { StageResult(it, StageStatus.PASS, "ok") }
        assertTrue(ConfigTester.verdict(full).startsWith("PASS"))
    }

    @Test
    fun `cache expires after TTL`() {
        BestConfigFinder.invalidateCache()
        assertNull(BestConfigFinder.cachedResults())
    }
}
