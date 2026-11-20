package app.rivo.vpn.service

/**
 * Throughput arithmetic for the Live Traffic Monitor.
 *
 * Speeds are ALWAYS computed as (byte-counter difference) / (elapsed time)
 * from the relay's real counters — never estimated, smoothed into existence,
 * or randomised. Counter resets (new session) and clock oddities yield 0,
 * which the UI displays as 0/unavailable rather than a negative or fake value.
 */
object SpeedMath {

    fun bytesPerSecond(previousBytes: Long, previousAtMs: Long, currentBytes: Long, currentAtMs: Long): Long {
        if (previousAtMs <= 0L) return 0L
        val dtMs = currentAtMs - previousAtMs
        if (dtMs <= 0L) return 0L
        val delta = currentBytes - previousBytes
        if (delta <= 0L) return 0L
        return delta * 1000L / dtMs
    }
}
