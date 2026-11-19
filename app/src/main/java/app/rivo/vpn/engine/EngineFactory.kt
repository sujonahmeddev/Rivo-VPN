package app.rivo.vpn.engine

import app.rivo.vpn.core.model.Protocol

/**
 * Single place that maps protocols → engine implementations.
 *
 * Bundled and genuinely functional in this build:
 *   SSH · SSH+TLS · SSH+WebSocket · HTTP Proxy · SOCKS Proxy ·
 *   VMess · VLESS · Trojan · Shadowsocks · Shadowsocks 2022 · WireGuard (via Xray-core) ·
 *   Xray JSON (RAW) · DNSTT + SSH (source-built dnstt client + JSch)
 * Everything else creates a validating engine whose connect() fails with an explicit,
 * honest error — never a simulated success.
 *
 * [protectSocket] must route a socket outside the VPN interface (VpnService.protect)
 * to prevent routing loops. The VPN service passes its own protect() implementation
 * and establishes the TUN *before* connecting the engine, so protect() always runs
 * against a live VPN interface. Engines fail closed: if protect() returns false (or
 * no protector was installed for a non-loopback destination) the socket is closed
 * and connect() fails — an engine socket is never silently used unprotected.
 * Unit tests pass { true }.
 */
object EngineFactory {

    fun create(
        protocol: Protocol,
        protectSocket: (java.net.Socket) -> Boolean = { true }
    ): TunnelEngine = when (protocol) {
        Protocol.SSH -> SshTunnelEngine()
        Protocol.SSH_SSL -> SshTunnelEngine.forTransport(SshTunnelEngine.Transport.TLS, protocol)
        Protocol.SSH_WS -> SshTunnelEngine.forTransport(SshTunnelEngine.Transport.WEBSOCKET, protocol)
        Protocol.HTTP_PROXY -> HttpProxyEngine()
        Protocol.SOCKS_PROXY -> SocksProxyEngine()
        Protocol.SSL_TLS -> TlsTunnelEngine()
        Protocol.VMESS, Protocol.VLESS, Protocol.TROJAN,
        Protocol.SHADOWSOCKS, Protocol.SHADOWSOCKS_2022,
        Protocol.RAW_XRAY, Protocol.WIREGUARD -> app.rivo.vpn.engine.xray.XrayEngine(protocol)
        Protocol.SHADOWSOCKSR -> ShadowsocksREngine()
        Protocol.HYSTERIA2 -> Hysteria2Engine()
        Protocol.OPENVPN -> OpenVpnEngine()
        Protocol.DNSTT -> app.rivo.vpn.engine.dnstt.DnsSshEngine()
        Protocol.SLOWDNS -> DnsTunnelEngine(protocol)
    }.also { engine -> engine.attachProtector(protectSocket) }
}

/**
 * SSL/TLS category: RIVO implements this as a validating engine today; the raw TLS
 * tunnel core is not bundled (see docs/ENGINES.md#ssl-tls). Validation is real.
 */
private class TlsTunnelEngine : NotBundledEngine(Protocol.SSL_TLS, "SSL tunnel", "docs/ENGINES.md#ssl-tls") {
    override fun validateExtras(config: app.rivo.vpn.core.model.VpnConfig): List<String> {
        val errors = mutableListOf<String>()
        config.extras["sni"]?.let { if (it.isBlank()) errors += "SNI must not be blank when set" }
        return errors
    }
}
