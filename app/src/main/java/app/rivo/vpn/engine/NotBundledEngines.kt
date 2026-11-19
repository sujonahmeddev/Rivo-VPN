package app.rivo.vpn.engine

import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig

/**
 * Engines whose native implementations are NOT bundled in this build.
 *
 * These are not placeholders pretending to work: validation is real (field formats are
 * checked), connect() fails fast with an explicit, actionable error, and the UI marks
 * these protocols as "engine not bundled". See docs/ENGINES.md for how to wire in the
 * actual native cores (Xray-core, wireguard-go, OpenVPN, dnstt) when building a
 * distribution that ships them.
 */
abstract class NotBundledEngine(
    protocol: Protocol,
    private val engineName: String,
    private val docsAnchor: String
) : BaseTunnelEngine(protocol) {

    override suspend fun validateConfiguration(config: VpnConfig): ValidationResult {
        val errors = validateHostAndPort(config).toMutableList()
        errors += validateExtras(config)
        return if (errors.isEmpty()) ValidationResult.ok() else ValidationResult.fail(errors)
    }

    protected abstract fun validateExtras(config: VpnConfig): List<String>

    override suspend fun connect(config: VpnConfig): ConnectionResult {
        this.config = config
        val validation = validateConfiguration(config)
        if (!validation.valid) return ConnectionResult(false, validation.errors.joinToString("; "))
        setState(EngineState.FAILED, "$engineName engine not bundled")
        val message = "The $engineName engine is not bundled in this build, so this configuration cannot carry traffic yet. " +
            "The configuration is valid and safely stored — see $docsAnchor for how to build the engine into the app."
        log("ERROR", message)
        return ConnectionResult(false, message)
    }

    override suspend fun openStream(host: String, port: Int): TunnelStream =
        throw UnsupportedOperationException("$engineName engine not bundled — cannot open streams")

    override suspend fun disconnect() {
        sessionStartedAt = null
        setState(EngineState.CLOSED, "Disconnected")
    }
}

class ShadowsocksREngine : NotBundledEngine(Protocol.SHADOWSOCKSR, "ShadowsocksR", "docs/ENGINES.md#shadowsocksr") {
    private val methods = setOf(
        "aes-256-cfb", "aes-192-cfb", "aes-128-cfb",
        "aes-256-cfb1", "aes-192-cfb1", "aes-128-cfb1",
        "aes-256-cfb8", "aes-192-cfb8", "aes-128-cfb8",
        "aes-256-cfb-none", "aes-192-cfb-none", "aes-128-cfb-none",
        "chacha20", "chacha20-ietf", "salsa20", "rc4-md5", "rc4-md5-6",
        "chacha20-ietf-poly1305", "xchacha20-ietf-poly1305", "none"
    )
    private val protocols = setOf(
        "origin", "verify_sha1", "auth_sha1_v4", "auth_aes128_md5", "auth_aes128_sha1",
        "auth_chain_a", "auth_chain_b", "auth_chain_c", "auth_chain_d", "auth_chain_e",
        "auth_chain_f", "auth_chain_g", "auth_chain_h", "auth_chain_i", "auth_chain_x"
    )
    private val obfs = setOf(
        "plain", "http_simple", "http_post", "random_head", "tls1.2_ticket_auth", "tls1.2_ticket_fastauth"
    )

    override fun validateExtras(config: VpnConfig): List<String> {
        val errors = mutableListOf<String>()
        if (config.password.isBlank()) errors += "ShadowsocksR requires a password"
        val method = config.extras["method"]?.trim()?.lowercase().orEmpty()
        if (method.isBlank()) errors += "ShadowsocksR requires an encryption method"
        else if (method !in methods) errors += "Unknown ShadowsocksR encryption method: $method"
        val protocol = config.extras["protocol"]?.trim()?.lowercase().orEmpty()
        if (protocol.isBlank()) errors += "ShadowsocksR requires a protocol (e.g. auth_aes128_md5)"
        else if (protocol !in protocols) errors += "Unknown ShadowsocksR protocol: $protocol"
        val obfuscation = config.extras["obfs"]?.trim()?.lowercase().orEmpty()
        if (obfuscation.isBlank()) errors += "ShadowsocksR requires an obfuscation (e.g. tls1.2_ticket_auth)"
        else if (obfuscation !in obfs) errors += "Unknown ShadowsocksR obfuscation: $obfuscation"
        return errors
    }
}

class Hysteria2Engine : NotBundledEngine(Protocol.HYSTERIA2, "Hysteria2", "docs/ENGINES.md#hysteria2") {
    override fun validateExtras(config: VpnConfig): List<String> {
        val errors = mutableListOf<String>()
        if (config.password.isBlank() && config.extras["authPassword"].isNullOrBlank()) {
            errors += "Hysteria2 requires an authentication password"
        }
        config.extras["sni"]?.let { if (it.isBlank()) errors += "SNI must not be blank when set" }
        config.extras["obfsPassword"]?.let { if (it.isBlank()) errors += "Obfuscation password must not be blank when set" }
        config.extras["upMbps"]?.toIntOrNull()?.let { if (it !in 1..10000) errors += "upMbps must be between 1 and 10000" }
        config.extras["downMbps"]?.toIntOrNull()?.let { if (it !in 1..10000) errors += "downMbps must be between 1 and 10000" }
        return errors
    }
}

class OpenVpnEngine : NotBundledEngine(Protocol.OPENVPN, "OpenVPN", "docs/ENGINES.md#openvpn") {
    override fun validateExtras(config: VpnConfig): List<String> {
        val errors = mutableListOf<String>()
        val profile = config.extras["ovpnProfile"]
        if (profile.isNullOrBlank() && config.host.isBlank()) errors += "OpenVPN requires either an .ovpn profile or a host"
        config.extras["proto"]?.let { proto ->
            if (proto !in listOf("udp", "tcp", "udp4", "tcp4", "udp6", "tcp6")) errors += "proto must be udp or tcp"
        }
        return errors
    }
}

class DnsTunnelEngine(protocol: Protocol) : NotBundledEngine(protocol, if (protocol == Protocol.DNSTT) "dnstt" else "SlowDNS", "docs/ENGINES.md#dnstt") {
    override fun validateExtras(config: VpnConfig): List<String> {
        val errors = mutableListOf<String>()
        if (config.extras["nameserver"].isNullOrBlank() || config.host.isBlank()) {
            errors += "A tunnel domain (host) and a resolver nameserver are required"
        }
        config.extras["publicKey"]?.let { key ->
            if (protocol == Protocol.DNSTT && key.isBlank()) errors += "dnstt requires the tunnel public key"
        }
        return errors
    }
}
