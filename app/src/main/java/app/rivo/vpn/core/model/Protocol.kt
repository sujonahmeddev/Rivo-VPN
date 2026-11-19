package app.rivo.vpn.core.model

import kotlinx.serialization.Serializable

/**
 * All protocol categories RIVO VPN understands at the configuration/container layer.
 *
 * [engineBundled] reflects what this build can actually run. RIVO never pretends an
 * engine exists: protocols whose tunnel engine is not bundled can still be created,
 * imported, exported, searched and managed — but attempting to connect fails honestly
 * with an explanation (see engine/EngineFactory and docs/ENGINES.md).
 */
@Serializable
enum class Protocol(
    val label: String,
    val engineBundled: Boolean,
    val engineNote: String,
    val category: String
) {
    SSH("SSH", true, "Built-in JSch engine", "Tunnel"),
    SSL_TLS("SSL/TLS", false, "Requires an external TLS tunnel engine (see docs/ENGINES.md)", "Tunnel"),
    SLOWDNS("SlowDNS", false, "Requires the SlowDNS engine binary (see docs/ENGINES.md)", "DNS Tunnel"),
    DNSTT("DNSTT", false, "Requires the dnstt engine binary (see docs/ENGINES.md)", "DNS Tunnel"),
    VMESS("VMess", false, "Requires the Xray-core engine (see docs/ENGINES.md)", "V2Ray"),
    VLESS("VLESS", false, "Requires the Xray-core engine (see docs/ENGINES.md)", "V2Ray"),
    TROJAN("Trojan", false, "Requires the Xray-core engine (see docs/ENGINES.md)", "V2Ray"),
    SHADOWSOCKS("Shadowsocks", false, "Requires the Xray-core engine (see docs/ENGINES.md)", "Shadowsocks"),
    SHADOWSOCKSR("ShadowsocksR", false, "Requires the ShadowsocksR engine (see docs/ENGINES.md)", "Shadowsocks"),
    WIREGUARD("WireGuard", false, "Requires wireguard-go (see docs/ENGINES.md)", "VPN"),
    OPENVPN("OpenVPN", false, "Requires the OpenVPN engine (see docs/ENGINES.md)", "VPN"),
    HTTP_PROXY("HTTP Proxy", true, "Built-in HTTP CONNECT engine", "Proxy"),
    SOCKS_PROXY("SOCKS Proxy", true, "Built-in SOCKS4/SOCKS5 engine", "Proxy");

    companion object {
        val allCategories: List<String> get() = entries.map { it.category }.distinct()
        fun fromName(name: String): Protocol? = entries.firstOrNull { it.name == name }
    }
}
