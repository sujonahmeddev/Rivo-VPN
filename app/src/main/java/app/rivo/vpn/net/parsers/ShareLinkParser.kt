package app.rivo.vpn.net.parsers

import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig
import app.rivo.vpn.core.security.Base64Codec
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLDecoder

sealed interface ShareLinkResult {
    data class Success(val configs: List<VpnConfig>) : ShareLinkResult
    data class Error(val message: String) : ShareLinkResult
}

/**
 * Parses well-known share links into [VpnConfig] records. Supported:
 *   vmess://   base64-json (v2rayN style)
 *   vless://   uuid@host:port?params#name
 *   trojan://  password@host:port?params#name
 *   ss://      SIP002 variants
 * These links carry secrets in their natural encoding; they are handed straight to
 * the encrypted configuration store — never logged, never echoed into errors.
 */
object ShareLinkParser {

    fun parse(text: String): ShareLinkResult {
        val input = text.trim()
        return when {
            input.startsWith("vmess://", true) -> parseVmess(input.substring(8))
            input.startsWith("vless://", true) -> parseUriStyle(input, "vless", Protocol.VLESS)
            input.startsWith("trojan://", true) -> parseUriStyle(input, "trojan", Protocol.TROJAN)
            input.startsWith("ss://", true) -> parseShadowsocks(input.substring(5))
            input.startsWith("socks://", true) -> parseUriStyle(input, "socks", Protocol.SOCKS_PROXY)
            input.startsWith("socks5://", true) -> parseUriStyle(input, "socks5", Protocol.SOCKS_PROXY)
            input.startsWith("http://", true) || input.startsWith("https://", true) ->
                parseUriStyle(input, input.substringBefore("://"), Protocol.HTTP_PROXY)
            else -> ShareLinkResult.Error("Unrecognized share link scheme")
        }
    }

    // ---------------------------------------------------------- vmess://

    private fun parseVmess(body: String): ShareLinkResult {
        return try {
            val jsonBytes = Base64Codec.decode(normalizeBase64(body))
            val json = kotlinx.serialization.json.Json.parseToJsonElement(String(jsonBytes, Charsets.UTF_8)).jsonObject
            fun field(key: String): String = json[key]?.jsonPrimitive?.content?.trim() ?: ""
            val host = field("add")
            val port = field("port").toIntOrNull() ?: 443
            val uuid = field("id")
            if (host.isBlank() || uuid.isBlank()) {
                return ShareLinkResult.Error("vmess link is missing host or uuid")
            }
            val name = field("ps").ifBlank { "VMess $host" }
            val extras = mutableMapOf(
                "uuid" to uuid,
                "aid" to field("aid").ifBlank { "0" },
                "network" to field("net").ifBlank { "tcp" },
                "scy" to field("scy").ifBlank { "auto" },
                "security" to if (field("tls").lowercase() == "tls") "tls" else "none"
            )
            field("path").takeIf { it.isNotBlank() }?.let { extras["wsPath"] = it }
            field("host").takeIf { it.isNotBlank() && it != host }?.let { extras["wsHost"] = it }
            field("sni").takeIf { it.isNotBlank() }?.let { extras["sni"] = it }
            ShareLinkResult.Success(
                listOf(
                    VpnConfig(
                        name = name, protocol = Protocol.VMESS, host = host, port = port,
                        password = uuid, extras = extras
                    )
                )
            )
        } catch (e: Exception) {
            ShareLinkResult.Error("Could not parse vmess link: ${e.message}")
        }
    }

    // -------------------------------------------- vless:// trojan:// socks:// http://

    private fun parseUriStyle(input: String, scheme: String, protocol: Protocol): ShareLinkResult {
        return try {
            val body = input.substringAfter("://")
            val fragment = body.substringAfter('#', "")
            val withoutFragment = body.substringBefore('#')
            val query = withoutFragment.substringAfter('?', "")
            val authority = withoutFragment.substringBefore('?')

            val userInfo = authority.substringBefore('@', "")
            val hostPort = authority.substringAfter('@', authority)
            val (host, port) = parseHostPort(hostPort) ?: return ShareLinkResult.Error("Missing or invalid host in $scheme link")

            val params = query.split('&')
                .filter { it.isNotBlank() }
                .mapNotNull {
                    val k = it.substringBefore('=').trim()
                    val v = it.substringAfter('=', "")
                    if (k.isEmpty()) null else k to urlDecode(v)
                }
                .toMap()

            val name = urlDecode(fragment).ifBlank { "${protocol.label} $host" }
            val security = params["security"] ?: "none"
            val network = params["type"] ?: params["network"] ?: "tcp"
            val extras = mutableMapOf(
                "security" to security,
                "network" to network
            )
            params["sni"]?.let { extras["sni"] = it }
            params["peer"]?.let { if (!extras.containsKey("sni")) extras["sni"] = it }
            params["path"]?.let { extras["wsPath"] = it }
            params["host"]?.takeIf { it.isNotBlank() }?.let { extras["wsHost"] = it }
            params["fp"]?.let { extras["fingerprint"] = it }
            params["pbk"]?.let { extras["realityPublicKey"] = it; extras["security"] = "reality" }
            params["sid"]?.let { extras["realityShortId"] = it }
            params["serviceName"]?.let { extras["grpcServiceName"] = it }

            val config = when (protocol) {
                Protocol.VLESS -> VpnConfig(name = name, protocol = protocol, host = host, port = port, password = urlDecode(userInfo), extras = extras + ("uuid" to urlDecode(userInfo)))
                Protocol.TROJAN -> VpnConfig(name = name, protocol = protocol, host = host, port = port, password = urlDecode(userInfo), extras = extras)
                else -> {
                    val credentials = urlDecode(userInfo)
                    val user = credentials.substringBefore(':', "")
                    val pass = credentials.substringAfter(':', "")
                    VpnConfig(name = name, protocol = protocol, host = host, port = port, username = user, password = pass, extras = extras)
                }
            }
            ShareLinkResult.Success(listOf(config))
        } catch (e: Exception) {
            ShareLinkResult.Error("Could not parse $scheme link: ${e.message}")
        }
    }

    // --------------------------------------------------------------- ss://

    private fun parseShadowsocks(body: String): ShareLinkResult {
        return try {
            val fragment = body.substringAfter('#', "")
            val base = body.substringBefore('#')
            val (userInfoPart, hostPortPart) = if (base.contains('@')) {
                base.substringBefore('@') to base.substringAfter('@')
            } else {
                // Whole userinfo+host:port is base64 encoded (legacy SIP002)
                val decoded = String(Base64Codec.decode(normalizeBase64(base.substringBefore('?'))), Charsets.UTF_8)
                if (!decoded.contains('@')) return ShareLinkResult.Error("ss link is missing the host section")
                decoded.substringBefore('@') to decoded.substringAfter('@')
            }

            val methodPassword = if (userInfoPart.contains(':')) userInfoPart
            else String(Base64Codec.decode(normalizeBase64(userInfoPart.substringBefore('?'))), Charsets.UTF_8)

            val method = methodPassword.substringBefore(':').trim()
            val password = methodPassword.substringAfter(':', "").trim()
            if (method.isEmpty() || password.isEmpty()) {
                return ShareLinkResult.Error("ss link is missing method or password")
            }

            val hostPort = hostPortPart.substringBefore('?').substringBefore('/')
            val (host, port) = parseHostPort(hostPort) ?: return ShareLinkResult.Error("ss link has an invalid host:port")
            val name = urlDecode(fragment).ifBlank { "Shadowsocks $host" }

            ShareLinkResult.Success(
                listOf(
                    VpnConfig(
                        name = name, protocol = Protocol.SHADOWSOCKS, host = host, port = port,
                        password = password,
                        extras = mapOf("method" to method, "network" to "tcp", "security" to "none")
                    )
                )
            )
        } catch (e: Exception) {
            ShareLinkResult.Error("Could not parse ss link: ${e.message}")
        }
    }

    // ---------------------------------------------------------------- misc

    /** Parses host:port, [v6]:port or bare host (default port 443). */
    private fun parseHostPort(input: String): Pair<String, Int>? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        // IPv6 literal in brackets
        val v6 = Regex("^\\[([0-9A-Fa-f:.%]+)]:(\\d+)$").find(trimmed)
        if (v6 != null) return v6.groupValues[1] to (v6.groupValues[2].toInt())
        if (trimmed.startsWith("[") && trimmed.contains("]")) {
            return trimmed.substringAfter('[').substringBefore(']') to 443
        }
        val idx = trimmed.lastIndexOf(':')
        if (idx <= 0) return trimmed to 443
        val host = trimmed.substring(0, idx)
        val port = trimmed.substring(idx + 1).toIntOrNull() ?: return null
        if (host.isBlank() || port !in 1..65535) return null
        return host to port
    }

    private fun normalizeBase64(input: String): String {
        var s = input.trim().replace('-', '+').replace('_', '/')
        while (s.length % 4 != 0) s += '='
        return s
    }

    private fun urlDecode(value: String): String = try {
        URLDecoder.decode(value, "UTF-8")
    } catch (e: Exception) {
        value
    }
}
