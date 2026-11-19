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

class XrayEngine(protocol: Protocol) : NotBundledEngine(protocol, "Xray-core", "docs/ENGINES.md#xray-core") {
    override fun validateExtras(config: VpnConfig): List<String> {
        val errors = mutableListOf<String>()
        when (protocol) {
            Protocol.VMESS -> if (config.extras["uuid"].isNullOrBlank()) errors += "VMess requires a uuid"
            Protocol.VLESS -> if (config.extras["uuid"].isNullOrBlank()) errors += "VLESS requires a uuid"
            Protocol.TROJAN -> if (config.password.isBlank()) errors += "Trojan requires a password"
            Protocol.SHADOWSOCKS -> {
                if (config.password.isBlank()) errors += "Shadowsocks requires a password"
                if (config.extras["method"].isNullOrBlank()) errors += "Shadowsocks requires an encryption method (e.g. aes-256-gcm)"
            }
            Protocol.SHADOWSOCKSR -> {
                if (config.password.isBlank()) errors += "ShadowsocksR requires a password"
                if (config.extras["method"].isNullOrBlank()) errors += "ShadowsocksR requires a method"
            }
            else -> Unit
        }
        val network = config.extras["network"] ?: "tcp"
        if (network !in listOf("tcp", "ws", "grpc", "httpupgrade", "http", "kcp")) {
            errors += "network must be one of tcp, ws, grpc, httpupgrade, http, kcp"
        }
        if (network == "ws" && config.extras["wsPath"].isNullOrBlank()) {
            // Not fatal — many servers accept the default "/" path
        }
        config.extras["sni"]?.let { if (it.length > 253) errors += "SNI is too long" }
        return errors
    }
}

class WireGuardEngine : NotBundledEngine(Protocol.WIREGUARD, "wireguard-go", "docs/ENGINES.md#wireguard") {
    override fun validateExtras(config: VpnConfig): List<String> {
        val errors = mutableListOf<String>()
        val privateKey = config.extras["privateKey"]
        if (privateKey.isNullOrBlank()) {
            errors += "WireGuard requires a private key"
        } else if (!isBase64Key(privateKey, 32)) {
            errors += "WireGuard private key must be 32 bytes, base64-encoded"
        }
        val peerKey = config.extras["peerPublicKey"]
        if (peerKey.isNullOrBlank()) errors += "WireGuard requires a peer public key"
        else if (!isBase64Key(peerKey, 32)) errors += "WireGuard peer public key must be 32 bytes, base64-encoded"
        config.extras["allowedIps"]?.let { allowed ->
            allowed.split(',').map { it.trim() }.filter { it.isNotEmpty() }.forEach { cidr ->
                if (!cidr.matches(Regex("^(\\d{1,3}\\.){3}\\d{1,3}/\\d{1,2}$|^[0-9a-fA-F:]+/\\d{1,3}$"))) {
                    errors += "Allowed IP entry is not a valid CIDR: $cidr"
                }
            }
        }
        config.extras["mtu"]?.toIntOrNull()?.let { if (it !in 576..9000) errors += "MTU must be between 576 and 9000" }
        return errors
    }

    private fun isBase64Key(value: String, expectedBytes: Int): Boolean {
        return runCatching {
            val decoded = app.rivo.vpn.core.security.Base64Codec.decode(value.trim())
            decoded.size == expectedBytes
        }.getOrDefault(false)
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
