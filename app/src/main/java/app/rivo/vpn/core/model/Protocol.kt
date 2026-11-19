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
    DNSTT("DNSTT + SSH", true, "Built-in: source-built dnstt client (pinned commit) forwarding SSH — see docs/ENGINES.md", "DNS Tunnel"),
    VMESS("VMess", true, "Built-in via Xray-core", "V2Ray"),
    VLESS("VLESS", true, "Built-in via Xray-core", "V2Ray"),
    TROJAN("Trojan", true, "Built-in via Xray-core", "V2Ray"),
    SHADOWSOCKS("Shadowsocks", true, "Built-in via Xray-core", "Shadowsocks"),
    SHADOWSOCKSR("ShadowsocksR", false, "Requires the ShadowsocksR engine (see docs/ENGINES.md)", "Shadowsocks"),
    WIREGUARD("WireGuard", true, "Built-in via Xray-core (wireguard outbound)", "VPN"),
    OPENVPN("OpenVPN", false, "Requires the OpenVPN engine (see docs/ENGINES.md)", "VPN"),
    HTTP_PROXY("HTTP Proxy", true, "Built-in HTTP CONNECT engine", "Proxy"),
    SOCKS_PROXY("SOCKS Proxy", true, "Built-in SOCKS4/SOCKS5 engine", "Proxy"),
    SHADOWSOCKS_2022("Shadowsocks 2022", true, "Built-in via Xray-core (2022-blake3 AEAD)", "Shadowsocks"),
    RAW_XRAY("Xray JSON (RAW)", true, "Built-in Xray-core engine — full JSON configuration", "V2Ray"),
    HYSTERIA2("Hysteria2", false, "Requires the Hysteria2 runtime — not bundled (see docs/ENGINES.md)", "Hysteria"),
    SSH_SSL("SSH + TLS", true, "Built-in: JSch over a system TLS socket (SNI + cert verification)", "Tunnel"),
    SSH_WS("SSH + WebSocket", true, "Built-in: JSch over an RFC 6455 WebSocket transport", "Tunnel");

    companion object {
        val allCategories: List<String> get() = entries.map { it.category }.distinct()
        fun fromName(name: String): Protocol? = entries.firstOrNull { it.name == name }
    }
}
