package app.rivo.vpn.net.tools

import app.rivo.vpn.core.model.VpnConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.InetSocketAddress
import java.net.Socket

/** One candidate's measured evidence. Latencies are REAL TCP-connect timings. */
data class ScoredConfig(
    val config: VpnConfig,
    val eligible: Boolean,
    val reason: String,
    /** Median TCP-connect latency in ms; null when unmeasured (never invented). */
    val medianLatencyMs: Long? = null,
    val failures: Int = 0
)

/**
 * Auto Best Config (Phase 8).
 *
 * Pipeline: local tester stages filter out invalid configs → unsupported
 * engines are excluded → real latency probes (3 TCP connects, median) rank
 * the survivors → the winner is returned WITH its evidence so the UI can
 * explain the choice. Nothing is selected by name, port, or guesswork, and
 * NOT TESTED stages never count as passes.
 *
 * Results are cached for [CACHE_TTL_MS]; the cache stores measurements, and
 * the UI must say when it is showing a cached result.
 */
object BestConfigFinder {

    const val CACHE_TTL_MS = 10 * 60_000L

    @Volatile private var cache: Pair<Long, List<ScoredConfig>>? = null

    fun cachedResults(nowMs: Long = System.currentTimeMillis()): List<ScoredConfig>? {
        val c = cache ?: return null
        return if (nowMs - c.first <= CACHE_TTL_MS) c.second else null
    }

    fun cacheAgeMs(nowMs: Long = System.currentTimeMillis()): Long? = cache?.let { nowMs - it.first }

    fun invalidateCache() {
        cache = null
    }

    /**
     * Pure ranking: eligible first, then lowest measured median latency,
     * then fewest probe failures, then name for determinism. Ineligible
     * candidates are never promoted, however fast or nicely named.
     */
    fun rank(candidates: List<ScoredConfig>): List<ScoredConfig> =
        candidates.sortedWith(
            compareByDescending<ScoredConfig> { it.eligible }
                .thenBy { it.medianLatencyMs ?: Long.MAX_VALUE }
                .thenBy { it.failures }
                .thenBy { it.config.name.lowercase() }
        )

    fun best(candidates: List<ScoredConfig>): ScoredConfig? = rank(candidates).firstOrNull { it.eligible }

    /** Full evaluation. [probeNetwork] = false returns eligibility only (latency unmeasured). */
    suspend fun evaluate(configs: List<VpnConfig>, probeNetwork: Boolean): List<ScoredConfig> {
        val scored = configs.map { config ->
            val local = ConfigTester.runLocalStages(config)
            val failed = local.firstOrNull { it.status == StageStatus.FAIL }
            when {
                failed != null -> ScoredConfig(config, eligible = false, reason = "Failed ${failed.stage.label}: ${failed.detail}")
                !config.protocol.engineBundled -> ScoredConfig(config, eligible = false, reason = "No bundled engine for ${config.protocol.label}")
                config.isExpired() -> ScoredConfig(config, eligible = false, reason = "Configuration has expired")
                else -> ScoredConfig(config, eligible = true, reason = "Passed local validation; engine bundled")
            }
        }
        if (!probeNetwork) return rank(scored).also { cache = System.currentTimeMillis() to it }

        val probed = scored.map { candidate ->
            if (!candidate.eligible) candidate
            else {
                val probe = probeLatency(candidate.config.host, candidate.config.port)
                if (probe == null) candidate.copy(eligible = false, reason = "Server unreachable in latency probe", failures = PROBE_ATTEMPTS)
                else candidate.copy(medianLatencyMs = probe.first, failures = probe.second, reason = "Validated; median TCP latency ${probe.first} ms (${PROBE_ATTEMPTS - probe.second}/$PROBE_ATTEMPTS probes answered)")
            }
        }
        return rank(probed).also { cache = System.currentTimeMillis() to it }
    }

    private const val PROBE_ATTEMPTS = 3

    /** Returns (medianLatencyMs, failureCount) or null when every probe failed. */
    private suspend fun probeLatency(host: String, port: Int): Pair<Long, Int>? = withContext(Dispatchers.IO) {
        val latencies = mutableListOf<Long>()
        var failures = 0
        repeat(PROBE_ATTEMPTS) {
            val start = System.currentTimeMillis()
            val ok = withTimeoutOrNull(4_000) {
                runCatching {
                    // Resolve first so DNS time is honestly part of the measurement.
                    val address = java.net.InetAddress.getByName(host)
                    Socket().use { it.connect(InetSocketAddress(address, port), 3_500) }
                }.isSuccess
            } ?: false
            if (ok) latencies += System.currentTimeMillis() - start else failures++
        }
        if (latencies.isEmpty()) null else (latencies.sorted()[latencies.size / 2] to failures)
    }
}
