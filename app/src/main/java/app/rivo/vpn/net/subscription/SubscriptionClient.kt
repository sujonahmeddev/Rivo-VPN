package app.rivo.vpn.net.subscription

import app.rivo.vpn.core.model.VpnConfig
import app.rivo.vpn.net.parsers.ShareLinkParser
import app.rivo.vpn.net.parsers.ShareLinkResult
import app.rivo.vpn.core.security.Base64Codec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

sealed interface SubscriptionFetchResult {
    data class Success(val configs: List<VpnConfig>, val entriesAttempted: Int, val errorsEncountered: Int) : SubscriptionFetchResult
    data class Failure(val message: String) : SubscriptionFetchResult
}

/**
 * Fetches a subscription URL and extracts share links from it.
 *
 * Supported payloads (detected, not assumed):
 *   - plain text: one share link per line (anything else is ignored as comments)
 *   - base64-wrapped plain text (v2rayN subscriptions)
 *   - a single raw Xray JSON document
 * Schemes understood: vmess:// vless:// trojan:// ss:// ssr:// hysteria2:// hy2:// hysteria:// {json}.
 *
 * Honesty: partial failure is reported as counts; total failure is a Failure —
 * never a silent empty import.
 */
object SubscriptionClient {

    private const val MAX_BYTES = 8 * 1024 * 1024
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 20_000

    suspend fun fetch(url: String): SubscriptionFetchResult = withContext(Dispatchers.IO) {
        val connection = try {
            val parsed = URL(url)
            if (parsed.protocol != "https" && parsed.protocol != "http") {
                return@withContext SubscriptionFetchResult.Failure("Subscription URL must use http or https")
            }
            (parsed.openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "RivoVPN/1.1 (Android)")
                setRequestProperty("Accept", "*/*")
            }
        } catch (e: Exception) {
            return@withContext SubscriptionFetchResult.Failure("Could not open $url: ${e.message}")
        }

        val body: String = try {
            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext SubscriptionFetchResult.Failure("Subscription server returned HTTP $code")
            }
            val input = connection.inputStream
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(64 * 1024)
            var total = 0
            while (true) {
                val n = input.read(chunk)
                if (n < 0) break
                total += n
                if (total > MAX_BYTES) {
                    return@withContext SubscriptionFetchResult.Failure("Subscription payload exceeds ${MAX_BYTES / (1024 * 1024)} MB — refusing to parse")
                }
                buffer.write(chunk, 0, n)
            }
            input.close()
            buffer.toByteArray().toString(Charsets.UTF_8)
        } catch (e: Exception) {
            return@withContext SubscriptionFetchResult.Failure("Could not read the subscription: ${e.message}")
        } finally {
            connection.disconnect()
        }

        parseBody(body)
    }

    /** Pure parser (unit-tested). */
    fun parseBody(body: String): SubscriptionFetchResult {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return SubscriptionFetchResult.Failure("The subscription is empty")

        // Single raw JSON document?
        if (trimmed.startsWith("{")) {
            return when (val parsed = ShareLinkParser.parse(trimmed)) {
                is ShareLinkResult.Success -> SubscriptionFetchResult.Success(parsed.configs, 1, 0)
                is ShareLinkResult.Error -> SubscriptionFetchResult.Failure(parsed.message)
            }
        }

        // Plain-text attempt first.
        val direct = parseLines(trimmed)
        if (direct.configs.isNotEmpty()) return direct

        // Base64-wrapped payload (v2rayN style)?
        val decoded = runCatching {
            val compact = trimmed.replace(Regex("\\s+"), "")
            String(Base64Codec.decode(normalizeBase64(compact)), Charsets.UTF_8)
        }.getOrNull()
        if (decoded != null && decoded != trimmed) {
            val wrapped = parseLines(decoded)
            if (wrapped.configs.isNotEmpty()) return wrapped
        }
        if (direct.configs.isEmpty()) {
            return SubscriptionFetchResult.Failure(
                "No recognizable share links found (${direct.entriesAttempted} line(s) attempted, ${direct.errorsEncountered} parse error(s)). " +
                    "Supported schemes: vmess, vless, trojan, ss, ssr, hysteria2."
            )
        }
        return direct
    }

    private fun parseLines(text: String): SubscriptionFetchResult.Success {
        val configs = mutableListOf<VpnConfig>()
        var attempted = 0
        var errors = 0
        text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("//") }
            .forEach { line ->
                attempted++
                when (val parsed = ShareLinkParser.parse(line)) {
                    is ShareLinkResult.Success -> configs += parsed.configs
                    is ShareLinkResult.Error -> errors++
                }
            }
        return SubscriptionFetchResult.Success(configs, attempted, errors)
    }

    private fun normalizeBase64(input: String): String {
        var s = input.replace('-', '+').replace('_', '/')
        while (s.length % 4 != 0) s += '='
        return s
    }
}
