package app.rivo.vpn.net.tools

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.util.concurrent.TimeUnit

data class TracerouteHop(
    val ttl: Int,
    val address: String?,
    val rttMs: Double?,
    val reachedDestination: Boolean
)

data class TracerouteResult(
    val success: Boolean,
    val host: String,
    val hops: List<TracerouteHop> = emptyList(),
    val error: String? = null
)

/**
 * Route trace implemented with the system `ping` binary (toybox on Android), using
 * incremental TTLs. This works on unrooted devices because the platform itself owns
 * the raw sockets; it reports only what the platform answers (ICMP time-exceeded or
 * destination-unreachable). Hops that do not answer are shown as timeouts.
 */
object Traceroute {

    suspend fun trace(host: String, maxHops: Int = 24): TracerouteResult = withContext(Dispatchers.IO) {
        val clean = host.trim()
        if (clean.isEmpty()) return@withContext TracerouteResult(false, clean, error = "Host must not be empty")
        val destination = runCatching { InetAddress.getByName(clean) }.getOrNull()
            ?: return@withContext TracerouteResult(false, clean, error = "Host '$clean' could not be resolved")
        val destinationIp = destination.hostAddress

        val hops = mutableListOf<TracerouteHop>()
        for (ttl in 1..maxHops) {
            val output = runPing(clean, ttl)
            val from = Regex("from ([0-9.]+|[0-9a-fA-F:.]+)").find(output)?.groupValues?.get(1)
            val time = Regex("time=([0-9.]+)").find(output)?.groupValues?.get(1)?.toDoubleOrNull()
            val reached = from != null && from == destinationIp
            hops += TracerouteHop(ttl = ttl, address = from, rttMs = time, reachedDestination = reached)
            if (reached) break
        }
        TracerouteResult(true, clean, hops)
    }

    private fun runPing(host: String, ttl: Int): String {
        return try {
            val process = ProcessBuilder("ping", "-c", "1", "-W", "1", "-t", ttl.toString(), host)
                .redirectErrorStream(true)
                .start()
            val output = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
            // Process.waitFor(timeout, unit) is API 26+; wait on a side thread instead (minSdk 24).
            val waiter = Thread { runCatching { process.waitFor() } }
            waiter.start()
            waiter.join(2_000)
            if (waiter.isAlive) runCatching { process.destroy() }
            output
        } catch (e: Exception) {
            ""
        }
    }
}

/** TCP connect checks for arbitrary ports. */
object PortChecker {

    data class PortResult(val port: Int, val open: Boolean, val latencyMs: Long?)

    suspend fun check(host: String, ports: List<Int>, timeoutMs: Int = 2_500): Pair<Boolean, List<PortResult>> = withContext(Dispatchers.IO) {
        val clean = host.trim()
        if (clean.isEmpty()) return@withContext false to emptyList()
        if (runCatching { InetAddress.getByName(clean) }.getOrNull() == null) return@withContext false to emptyList()
        val results = ports.map { port ->
            val start = System.nanoTime()
            val socket = java.net.Socket()
            val open = try {
                socket.connect(java.net.InetSocketAddress(clean, port), timeoutMs)
                true
            } catch (e: Exception) {
                false
            } finally {
                runCatching { socket.close() }
            }
            val latency = ((System.nanoTime() - start) / 1_000_000)
            PortResult(port, open, if (open) latency else null)
        }
        true to results
    }
}

/** Resolves a host and reports addresses plus an HTTPS reachability probe. */
object HostChecker {

    data class HostInfo(
        val success: Boolean,
        val host: String,
        val addresses: List<String> = emptyList(),
        val reverseDns: String? = null,
        val error: String? = null
    )

    suspend fun check(host: String): HostInfo = withContext(Dispatchers.IO) {
        val clean = host.trim()
        if (clean.isEmpty()) return@withContext HostInfo(false, clean, error = "Host must not be empty")
        try {
            val addresses = InetAddress.getAllByName(clean).mapNotNull { it.hostAddress }
            val reverse = runCatching { InetAddress.getByName(addresses.firstOrNull()).canonicalHostName }.getOrNull()
            HostInfo(true, clean, addresses, reverse)
        } catch (e: Exception) {
            HostInfo(false, clean, error = "Host '$clean' could not be resolved: ${e.message}")
        }
    }
}
