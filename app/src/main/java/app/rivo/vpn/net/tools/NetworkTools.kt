package app.rivo.vpn.net.tools

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import javax.net.ssl.HttpsURLConnection

data class PublicIpInfo(
    val success: Boolean,
    val ip: String? = null,
    val country: String? = null,
    val city: String? = null,
    val isp: String? = null,
    val error: String? = null
)

/**
 * Public IP + coarse geo lookup over HTTPS, using public, unauthenticated endpoints.
 * No keys, no tracking — requests disclose only what any HTTPS connection discloses.
 */
object IpLookup {

    fun lookup(): PublicIpInfo {
        return try {
            val ipJson = httpGet("https://api.ipify.org?format=json", 6_000) ?: return PublicIpInfo(false, error = "Could not determine public IP (network request failed)")
            val ip = Regex("\"ip\"\\s*:\\s*\"([^\"]+)\"").find(ipJson)?.groupValues?.get(1)
                ?: return PublicIpInfo(false, error = "Could not parse IP lookup response")
            val geoJson = httpGet("https://ipwho.is/$ip", 6_000)
            if (geoJson == null) {
                PublicIpInfo(true, ip = ip)
            } else {
                PublicIpInfo(
                    success = true,
                    ip = ip,
                    country = Regex("\"country\"\\s*:\\s*\"([^\"]+)\"").find(geoJson)?.groupValues?.get(1),
                    city = Regex("\"city\"\\s*:\\s*\"([^\"]+)\"").find(geoJson)?.groupValues?.get(1),
                    isp = Regex("\"isp\"\\s*:\\s*\"([^\"]+)\"").find(geoJson)?.groupValues?.get(1)
                        ?: Regex("\"org\"\\s*:\\s*\"([^\"]+)\"").find(geoJson)?.groupValues?.get(1)
                )
            }
        } catch (e: Exception) {
            PublicIpInfo(false, error = e.message ?: "IP lookup failed")
        }
    }

    private fun httpGet(urlString: String, timeoutMs: Int): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                requestMethod = "GET"
                setRequestProperty("User-Agent", "RIVO-VPN/1.0")
                setRequestProperty("Accept", "application/json")
            }
            if (connection.responseCode !in 200..299) return null
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }
}

/** Latency probe using raw TCP connect time (ICMP requires privileges Android apps don't have). */
object TcpPing {

    data class PingResult(val latencies: List<Long>, val error: String? = null) {
        val transmitted get() = latencies.size
        val received get() = latencies.count { it >= 0 }
        val min get() = latencies.filter { it >= 0 }.minOrNull() ?: -1
        val max get() = latencies.filter { it >= 0 }.maxOrNull() ?: -1
        val avg get() = latencies.filter { it >= 0 }.let { l -> if (l.isEmpty()) -1 else l.sum() / l.size }
        val lossPercent get() = if (transmitted == 0) 100 else ((transmitted - received) * 100) / transmitted
    }

    suspend fun ping(host: String, port: Int, attempts: Int = 4, timeoutMs: Int = 2_000): PingResult = withContext(Dispatchers.IO) {
        val clean = host.trim()
        if (clean.isEmpty()) return@withContext PingResult(emptyList(), "Host must not be empty")
        if (port !in 1..65535) return@withContext PingResult(emptyList(), "Port must be between 1 and 65535")
        if (runCatching { InetAddress.getByName(clean) }.getOrNull() == null) {
            return@withContext PingResult(emptyList(), "Host '$clean' could not be resolved")
        }
        val latencies = mutableListOf<Long>()
        repeat(attempts) {
            val start = System.nanoTime()
            val socket = java.net.Socket()
            try {
                socket.connect(java.net.InetSocketAddress(clean, port), timeoutMs)
                latencies.add((System.nanoTime() - start) / 1_000_000)
            } catch (e: Exception) {
                latencies.add(-1)
            } finally {
                runCatching { socket.close() }
            }
        }
        PingResult(latencies)
    }
}

/** Speed test against Cloudflare's public speed-test endpoints (no auth, no keys). */
object SpeedTest {

    data class SpeedResult(
        val success: Boolean,
        val bytesTransferred: Long = 0,
        val elapsedMs: Long = 0,
        val bitsPerSecond: Double = 0.0,
        val error: String? = null
    ) {
        val megabitsPerSecond get() = bitsPerSecond / 1_000_000.0
    }

    /** Downloads [bytes] from speed.cloudflare.com and measures throughput. */
    suspend fun downloadTest(bytes: Long = 10_000_000, capSeconds: Long = 25): SpeedResult = withContext(Dispatchers.IO) {
        try {
            val url = URL("https://speed.cloudflare.com/__down?bytes=$bytes")
            val connection = url.openConnection() as HttpsURLConnection
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.setRequestProperty("User-Agent", "RIVO-VPN/1.0")
            val start = System.nanoTime()
            var total = 0L
            connection.inputStream.use { input ->
                val buffer = ByteArray(16 * 1024)
                val deadline = start + capSeconds * 1_000_000_000L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (System.nanoTime() > deadline) break
                }
            }
            val elapsedMs = (System.nanoTime() - start) / 1_000_000
            val seconds = elapsedMs / 1000.0
            SpeedResult(true, total, elapsedMs, if (seconds > 0) (total * 8.0) / seconds else 0.0)
        } catch (e: Exception) {
            SpeedResult(false, error = e.message ?: "Download test failed")
        }
    }

    /** Uploads [bytes] of zeros to speed.cloudflare.com and measures throughput. */
    suspend fun uploadTest(bytes: Long = 5_000_000): SpeedResult = withContext(Dispatchers.IO) {
        try {
            val url = URL("https://speed.cloudflare.com/__up")
            val connection = url.openConnection() as HttpsURLConnection
            connection.connectTimeout = 8_000
            connection.readTimeout = 15_000
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/octet-stream")
            connection.setRequestProperty("Content-Length", bytes.toString())
            connection.setRequestProperty("User-Agent", "RIVO-VPN/1.0")
            val start = System.nanoTime()
            connection.outputStream.use { output ->
                val buffer = ByteArray(16 * 1024)
                var remaining = bytes
                while (remaining > 0) {
                    val chunk = minOf(remaining, buffer.size.toLong()).toInt()
                    output.write(buffer, 0, chunk)
                    remaining -= chunk
                }
            }
            connection.responseCode // drain
            val elapsedMs = (System.nanoTime() - start) / 1_000_000
            val seconds = elapsedMs / 1000.0
            SpeedResult(true, bytes, elapsedMs, if (seconds > 0) (bytes * 8.0) / seconds else 0.0)
        } catch (e: Exception) {
            SpeedResult(false, error = e.message ?: "Upload test failed")
        }
    }
}
