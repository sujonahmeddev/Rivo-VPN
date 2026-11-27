package app.rivo.vpn.core.model

import kotlinx.serialization.Serializable

/**
 * The one and only protocol Rivo VPN supports: **DNSTT + SSH**.
 *
 * Every other protocol (VMess, VLESS, Trojan, Shadowsocks(R), WireGuard,
 * OpenVPN, Hysteria2, HTTP/SOCKS proxies, standalone SSH variants, Xray RAW,
 * SlowDNS, raw TLS…) was permanently removed from the app — engines, parsers,
 * UI and build pipeline — by explicit product decision. Do not re-add entries
 * here without also shipping a real engine for them.
 *
 * [fromName] stays tolerant for persistence: databases and .rivo files from
 * older builds may name removed protocols; those rows resolve to null and are
 * filtered out on load (never silently relabelled as DNSTT).
 */
@Serializable
enum class Protocol(
    val label: String,
    val engineBundled: Boolean,
    val engineNote: String,
    val category: String
) {
    DNSTT("DNSTT + SSH", true, "Built-in: source-built dnstt client (pinned commit) forwarding SSH — see docs/ENGINES.md", "DNS Tunnel");

    companion object {
        val allCategories: List<String> get() = entries.map { it.category }.distinct()
        fun fromName(name: String): Protocol? = entries.firstOrNull { it.name == name }
    }
}
