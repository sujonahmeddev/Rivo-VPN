package app.rivo.vpn.service

import org.junit.Assert.assertEquals
import org.junit.Test

/** Traffic-monitor arithmetic: speeds come only from real counter deltas. */
class SpeedMathTest {

    @Test
    fun `rate is delta bytes over elapsed time`() {
        // 1500 bytes in 500 ms = 3000 B/s
        assertEquals(3000L, SpeedMath.bytesPerSecond(1_000, 10_000, 2_500, 10_500))
    }

    @Test
    fun `first sample has no rate yet`() {
        assertEquals(0L, SpeedMath.bytesPerSecond(0, 0, 5_000, 10_000))
    }

    @Test
    fun `counter reset never produces a negative or fake rate`() {
        // New session reset the counter to a smaller value.
        assertEquals(0L, SpeedMath.bytesPerSecond(9_000, 10_000, 100, 11_000))
    }

    @Test
    fun `idle traffic is honestly zero`() {
        assertEquals(0L, SpeedMath.bytesPerSecond(5_000, 10_000, 5_000, 11_000))
    }

    @Test
    fun `sub-second precision is kept`() {
        // Old code truncated elapsed time to whole seconds; 250 ms must count.
        assertEquals(4000L, SpeedMath.bytesPerSecond(0, 1_000, 1_000, 1_250))
    }
}
