package app.rivo.vpn.engine.xray

import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig
import app.rivo.vpn.core.security.Base64Codec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject

/**
 * Builds Xray-core JSON configurations from a RIVO [VpnConfig].
 *
 * This object is deliberately free of Android and native-library imports so it can be
 * unit-tested on the JVM. The output is valid xray-core JSON as verified against the
 * pinned xray-core source (676eaf66f8f05d4d558ee7a74b4736623d3feeb9, "Xray-core v26.11.9")
 * in the infra/conf package — field names, enum spellings and constraints mirror that source.
 *
 * Architecture note (why the engine can never route traffic back into itself):
 * the Android process is excluded from the TUN via VpnService.Builder.addDisallowedApplication,
 * so sockets dialed by the Xray core to the server always egress directly.
 */
object XrayConfigBuilder {

    private val jsonLens = Json { ignoreUnknownKeys = true; isLenient = true }

    /** Network/transport values the pinned xray-core still supports ("h2"/"http"/"quic" were removed). */
    const val SUPPORTED_NETWORKS = "tcp, raw, ws, grpc, httpupgrade, xhttp, splithttp, kcp"

    /** Build the complete xray config; RIVO always supplies the local SOCKS inbound. */
    fun build(config: VpnConfig, localSocksPort: Int): String {
        require(localSocksPort in 1..65535) { "localSocksPort out of range" }
        if (config.protocol == Protocol.RAW_XRAY) return buildRaw(config, localSocksPort)
        val outbound = outboundFor(config)
        val root = buildJsonObject {
            put("log", buildJsonObject { put("loglevel", JsonPrimitive("warning")) })
            put("inbounds", JsonArray(listOf(localSocksInbound(localSocksPort))))
            put("outbounds", JsonArray(listOf(outbound)))
            put("routing", buildJsonObject {
                put("domainStrategy", JsonPrimitive("AsIs"))
                put("rules", JsonArray(emptyList()))
            })
        }
        return root.toString()
    }

    /** RAW mode: user supplies outbounds/routing/dns; RIVO always injects the local SOCKS inbound. */
    private fun buildRaw(config: VpnConfig, localSocksPort: Int): String {
        val raw = config.extras["rawJson"]?.trim().orEmpty()
        val parsed = runCatching { jsonLens.parseToJsonElement(raw) }.getOrElse {
            throw IllegalArgumentException("RAW Xray JSON does not parse: ${it.message}")
        }
        val obj = parsed as? JsonObject
            ?: throw IllegalArgumentException("RAW Xray JSON must be a JSON object")
        val outbounds = obj["outbounds"] as? JsonArray
            ?: throw IllegalArgumentException("RAW Xray JSON must contain an \"outbounds\" array")
        if (outbounds.isEmpty()) throw IllegalArgumentException("RAW Xray JSON \"outbounds\" must not be empty")

        val merged = buildJsonObject {
            obj.forEach { (k, v) ->
                if (k == "inbounds") return@forEach // RIVO always provides the inbound
                put(k, v)
            }
            put("inbounds", JsonArray(listOf(localSocksInbound(localSocksPort))))
        }
        return merged.toString()
    }

    // --------------------------------------------------------------- inbound

    private fun localSocksInbound(port: Int): JsonObject = buildJsonObject {
        put("tag", JsonPrimitive("socks-in"))
        put("listen", JsonPrimitive("127.0.0.1"))
        put("port", JsonPrimitive(port))
        put("protocol", JsonPrimitive("socks"))
        put("settings", buildJsonObject {
            put("auth", JsonPrimitive("noauth"))
            put("udp", JsonPrimitive(false))
            put("userLevel", JsonPrimitive(8))
        })
        put("sniffing", buildJsonObject {
            put("enabled", JsonPrimitive(true))
            put("destOverride", JsonArray(listOf(JsonPrimitive("http"), JsonPrimitive("tls"))))
        })
    }

    // -------------------------------------------------------------- outbound

    private fun outboundFor(config: VpnConfig): JsonObject = when (config.protocol) {
        Protocol.VMESS -> outbound(config) {
            put("protocol", JsonPrimitive("vmess"))
            put("settings", buildJsonObject {
                put("vnext", JsonArray(listOf(serverEndpoint(config) {
                    put("users", JsonArray(listOf(buildJsonObject {
                        put("id", JsonPrimitive(requireExtra(config, "uuid", "VMess requires a uuid")))
                        put("security", JsonPrimitive(config.extras["scy"]?.ifBlank { null } ?: "auto"))
                        put("level", JsonPrimitive(8))
                    })))
                })))
            })
        }
        Protocol.VLESS -> outbound(config) {
            put("protocol", JsonPrimitive("vless"))
            put("settings", buildJsonObject {
                put("vnext", JsonArray(listOf(serverEndpoint(config) {
                    put("users", JsonArray(listOf(buildJsonObject {
                        put("id", JsonPrimitive(requireExtra(config, "uuid", "VLESS requires a uuid")))
                        config.extras["flow"]?.trim()?.takeIf { it.isNotEmpty() }
                            ?.let { put("flow", JsonPrimitive(it)) }
                        put("encryption", JsonPrimitive(config.extras["encryption"]?.ifBlank { null } ?: "none"))
                        put("level", JsonPrimitive(8))
                    })))
                })))
            })
        }
        Protocol.TROJAN -> outbound(config) {
            put("protocol", JsonPrimitive("trojan"))
            put("settings", buildJsonObject {
                put("servers", JsonArray(listOf(buildJsonObject {
                    put("address", JsonPrimitive(config.host.trim()))
                    put("port", JsonPrimitive(config.port))
                    put("password", JsonPrimitive(config.password))
                    put("level", JsonPrimitive(8))
                })))
            })
        }
        Protocol.SHADOWSOCKS, Protocol.SHADOWSOCKS_2022 -> outbound(config) {
            put("protocol", JsonPrimitive("shadowsocks"))
            put("settings", buildJsonObject {
                put("servers", JsonArray(listOf(buildJsonObject {
                    put("address", JsonPrimitive(config.host.trim()))
                    put("port", JsonPrimitive(config.port))
                    put("method", JsonPrimitive(requireExtra(config, "method", "Shadowsocks requires a method")))
                    put("password", JsonPrimitive(config.password))
                    put("level", JsonPrimitive(8))
                })))
            })
        }
        Protocol.WIREGUARD -> wireguardOutbound(config)
        else -> throw IllegalArgumentException("Protocol ${config.protocol} is not handled by the Xray engine")
    }

    private fun outbound(config: VpnConfig, body: JsonObjectBuilder.() -> Unit): JsonObject {
        return buildJsonObject {
            put("tag", JsonPrimitive("proxy"))
            body()
            put("streamSettings", streamSettings(config))
            if (config.protocol == Protocol.VMESS) {
                put("mux", buildJsonObject { put("enabled", JsonPrimitive(false)) })
            }
        }
    }

    private fun serverEndpoint(config: VpnConfig, body: JsonObjectBuilder.() -> Unit): JsonObject = buildJsonObject {
        put("address", JsonPrimitive(config.host.trim()))
        put("port", JsonPrimitive(config.port))
        body()
    }

    private fun wireguardOutbound(config: VpnConfig): JsonObject {
        val secretKey = requireExtra(config, "privateKey", "WireGuard requires a private key")
        val peerKey = requireExtra(config, "peerPublicKey", "WireGuard requires a peer public key")
        val addresses = (config.extras["addresses"] ?: config.extras["wgAddresses"] ?: "10.66.66.2/32")
            .split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val allowedIPs = (config.extras["allowedIps"] ?: "0.0.0.0/0, ::/0")
            .split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val keepAlive = (config.extras["keepAlive"] ?: config.extras["wgKeepAlive"])?.toIntOrNull()?.takeIf { it in 0..65535 } ?: 0
        val mtu = config.extras["mtu"]?.toIntOrNull()?.takeIf { it in 576..9000 } ?: 1420
        return buildJsonObject {
            put("tag", JsonPrimitive("proxy"))
            put("protocol", JsonPrimitive("wireguard"))
            put("settings", buildJsonObject {
                put("secretKey", JsonPrimitive(secretKey))
                put("address", JsonArray(addresses.map { JsonPrimitive(it) }))
                put("peers", JsonArray(listOf(buildJsonObject {
                    put("publicKey", JsonPrimitive(peerKey))
                    config.extras["presharedKey"]?.trim()?.takeIf { it.isNotEmpty() }
                        ?.let { put("preSharedKey", JsonPrimitive(it)) }
                    put("endpoint", JsonPrimitive("${config.host.trim()}:${config.port}"))
                    if (keepAlive > 0) put("keepAlive", JsonPrimitive(keepAlive))
                    put("allowedIPs", JsonArray(allowedIPs.map { JsonPrimitive(it) }))
                })))
                put("mtu", JsonPrimitive(mtu))
                put("noKernelTun", JsonPrimitive(true))
            })
        }
    }

    // ------------------------------------------------------- streamSettings

    private fun streamSettings(config: VpnConfig): JsonObject {
        val rawNetwork = (config.extras["network"] ?: "tcp").trim().lowercase()
        val network = when (rawNetwork) {
            "raw" -> "tcp"
            "websocket" -> "ws"
            "splithttp" -> "xhttp"
            "mkcp" -> "kcp"
            else -> rawNetwork
        }
        val security = (config.extras["security"] ?: defaultSecurity(config)).trim().lowercase()

        return buildJsonObject {
            put("network", JsonPrimitive(network))
            put("security", JsonPrimitive(security))
            when (security) {
                "tls" -> put("tlsSettings", buildJsonObject {
                    config.extras["sni"]?.trim()?.takeIf { it.isNotEmpty() }?.let { put("serverName", JsonPrimitive(it)) }
                    config.extras["fingerprint"]?.trim()?.takeIf { it.isNotEmpty() }?.let { put("fingerprint", JsonPrimitive(it.lowercase())) }
                    if (config.extras["allowInsecure"]?.equals("true", true) == true) {
                        put("allowInsecure", JsonPrimitive(true))
                    }
                    config.extras["alpn"]?.trim()?.takeIf { it.isNotEmpty() }?.let { csv ->
                        put("alpn", JsonArray(csv.split(',').map { it.trim() }.filter { it.isNotEmpty() }.map { JsonPrimitive(it) }))
                    }
                })
                "reality" -> put("realitySettings", buildJsonObject {
                    config.extras["sni"]?.trim()?.takeIf { it.isNotEmpty() }?.let { put("serverName", JsonPrimitive(it)) }
                    put("fingerprint", JsonPrimitive((config.extras["fingerprint"] ?: "chrome").lowercase()))
                    put("publicKey", JsonPrimitive(
                        config.extras["publicKey"]?.ifBlank { null }
                            ?: config.extras["realityPublicKey"]?.ifBlank { null }
                            ?: throw IllegalArgumentException("REALITY requires a public key (reality pbk)")
                    ))
                    config.extras["shortId"]?.trim()?.let { put("shortId", JsonPrimitive(it)) }
                        ?: config.extras["realityShortId"]?.trim()?.let { put("shortId", JsonPrimitive(it)) }
                    put("spiderX", JsonPrimitive(config.extras["spiderX"] ?: ""))
                })
            }
            when (network) {
                "ws" -> put("wsSettings", buildJsonObject {
                    val path = config.extras["wsPath"]?.trim()?.takeIf { it.isNotEmpty() } ?: "/"
                    put("path", JsonPrimitive(if (path.startsWith("/")) path else "/$path"))
                    val hostHeader = config.extras["wsHost"]?.trim()?.takeIf { it.isNotEmpty() }
                    hostHeader?.let { put("host", JsonPrimitive(it)) }
                    if (hostHeader != null) {
                        put("headers", buildJsonObject { put("Host", JsonPrimitive(hostHeader)) })
                    }
                })
                "grpc" -> put("grpcSettings", buildJsonObject {
                    val svc = config.extras["serviceName"]?.ifBlank { null }
                        ?: config.extras["grpcServiceName"]?.ifBlank { null } ?: ""
                    put("serviceName", JsonPrimitive(svc))
                    if (config.extras["multiMode"]?.equals("true", true) == true) {
                        put("multiMode", JsonPrimitive(true))
                    }
                })
                "httpupgrade" -> put("httpupgradeSettings", buildJsonObject {
                    val path = config.extras["wsPath"]?.trim()?.takeIf { it.isNotEmpty() } ?: "/"
                    put("path", JsonPrimitive(if (path.startsWith("/")) path else "/$path"))
                    config.extras["wsHost"]?.trim()?.takeIf { it.isNotEmpty() }?.let { put("host", JsonPrimitive(it)) }
                })
                "xhttp" -> put("xhttpSettings", buildJsonObject {
                    val path = config.extras["wsPath"]?.trim()?.takeIf { it.isNotEmpty() } ?: "/"
                    put("path", JsonPrimitive(if (path.startsWith("/")) path else "/$path"))
                    config.extras["wsHost"]?.trim()?.takeIf { it.isNotEmpty() }?.let { put("host", JsonPrimitive(it)) }
                    put("mode", JsonPrimitive(config.extras["xhttpMode"] ?: "auto"))
                })
                "kcp" -> put("kcpSettings", buildJsonObject {
                    put("mtu", JsonPrimitive(config.extras["mtu"]?.toIntOrNull()?.takeIf { it in 576..1500 } ?: 1350))
                })
            }
            put("sockopt", buildJsonObject {
                put("domainStrategy", JsonPrimitive("UseIP"))
            })
        }
    }

    private fun defaultSecurity(config: VpnConfig): String = when (config.protocol) {
        Protocol.TROJAN, Protocol.VMESS, Protocol.VLESS, Protocol.SHADOWSOCKS -> "tls"
        else -> "none"
    }

    // ------------------------------------------------------------ validate

    /** Build-time validation; mirrors engine validation so tests pin both. */
    fun validate(config: VpnConfig): List<String> {
        val errors = mutableListOf<String>()
        if (config.protocol == Protocol.WIREGUARD) {
            if (config.extras["privateKey"].isNullOrBlank()) errors += "WireGuard requires a private key"
            if (config.extras["peerPublicKey"].isNullOrBlank()) errors += "WireGuard requires a peer public key"
            return errors
        }
        if (config.protocol == Protocol.RAW_XRAY) {
            val raw = config.extras["rawJson"]?.trim().orEmpty()
            if (raw.isBlank()) return listOf("RAW Xray JSON must not be empty")
            try {
                buildRaw(config, 10808)
            } catch (e: IllegalArgumentException) {
                errors += (e.message ?: "RAW Xray JSON is invalid")
            }
            return errors
        }
        if (config.host.isBlank()) errors += "Host must not be empty"
        if (config.port !in 1..65535) errors += "Port must be between 1 and 65535"
        when (config.protocol) {
            Protocol.VMESS, Protocol.VLESS -> {
                val uuid = config.extras["uuid"]?.trim().orEmpty()
                if (uuid.isBlank()) errors += "${config.protocol.label} requires a uuid"
                else if (!uuid.matches(Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"))) {
                    errors += "UUID must be a canonical 8-4-4-4-12 hex value"
                }
            }
            Protocol.TROJAN -> if (config.password.isBlank()) errors += "Trojan requires a password"
            Protocol.SHADOWSOCKS -> {
                if (config.password.isBlank()) errors += "Shadowsocks requires a password"
                val method = config.extras["method"]?.trim().orEmpty()
                if (method.isBlank()) errors += "Shadowsocks requires a method (e.g. aes-256-gcm)"
                else if (cipherKeyBytes(method) != null && decodedKeyBytes(config.password) != cipherKeyBytes(method)) {
                    errors += "Shadowsocks 2022 method $method requires a base64 key of exactly ${cipherKeyBytes(method)} bytes"
                }
            }
            Protocol.SHADOWSOCKS_2022 -> {
                if (config.password.isBlank()) errors += "Shadowsocks 2022 requires a base64 PSK"
                val method = config.extras["method"]?.trim().orEmpty()
                if (method.isBlank()) errors += "Shadowsocks 2022 requires a cipher (e.g. 2022-blake3-aes-256-gcm)"
                else if (!method.startsWith("2022-blake3-")) errors += "Shadowsocks 2022 cipher must start with \"2022-blake3-\""
                else if (decodedKeyBytes(config.password) != cipherKeyBytes(method)) {
                    errors += "2022-blake3 method $method requires a base64 key of exactly ${cipherKeyBytes(method)} bytes"
                }
            }
            else -> Unit
        }
        val network = (config.extras["network"] ?: "tcp").trim().lowercase()
        if (network !in SUPPORTED_NETWORKS.split(", ")) {
            errors += "network must be one of: $SUPPORTED_NETWORKS (\"h2\"/\"http\"/\"quic\" were removed from xray-core)"
        }
        val security = (config.extras["security"] ?: defaultSecurity(config)).trim().lowercase()
        if (security !in listOf("none", "tls", "reality", "")) errors += "security must be one of none, tls, reality"
        if (security == "reality") {
            if (network !in listOf("tcp", "raw", "grpc", "xhttp", "splithttp")) {
                errors += "REALITY only supports RAW/TCP, XHTTP and gRPC transports"
            }
            if (config.extras["publicKey"].isNullOrBlank() && config.extras["realityPublicKey"].isNullOrBlank()) {
                errors += "REALITY requires a public key (pbk)"
            }
        }
        config.extras["sni"]?.let { if (it.length > 253) errors += "SNI is too long" }
        return errors
    }

    private fun requireExtra(config: VpnConfig, key: String, message: String): String =
        config.extras[key]?.trim()?.takeIf { it.isNotEmpty() } ?: throw IllegalArgumentException(message)

    /** Key length in bytes for Shadowsocks 2022 ciphers, or null for legacy ciphers. */
    internal fun cipherKeyBytes(method: String): Int? = when (method.lowercase()) {
        "2022-blake3-aes-128-gcm" -> 16
        "2022-blake3-aes-256-gcm", "2022-blake3-chacha20-poly1305", "2022-blake3-chacha12-poly1305" -> 32
        else -> null
    }

    internal fun decodedKeyBytes(value: String): Int? = runCatching {
        Base64Codec.decode(value.trim()).size
    }.getOrNull()
}

