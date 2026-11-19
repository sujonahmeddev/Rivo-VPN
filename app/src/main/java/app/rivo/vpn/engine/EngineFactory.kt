package app.rivo.vpn.engine

import app.rivo.vpn.core.model.Protocol

/**
 * Single place that maps protocols → engine implementations.
 * SSH and HTTP/SOCKS proxies are built-in and fully functional. Everything else
 * creates a validating engine whose connect() fails with an explicit, honest error —
 * never a simulated success.
 *
 * [protectSocket] must route a socket outside the VPN interface (VpnService.protect)
 * to prevent routing loops. The VPN service passes its own protect() implementation;
 * unit tests pass { true }.
 */
object EngineFactory {

    fun create(
        protocol: Protocol,
        protectSocket: (java.net.Socket) -> Boolean = { true }
    ): TunnelEngine = when (protocol) {
        Protocol.SSH -> SshTunnelEngine()
        Protocol.HTTP_PROXY -> HttpProxyEngine()
        Protocol.SOCKS_PROXY -> SocksProxyEngine()
        Protocol.SSL_TLS -> TlsTunnelEngine()
        Protocol.VMESS, Protocol.VLESS, Protocol.TROJAN, Protocol.SHADOWSOCKS, Protocol.SHADOWSOCKSR -> XrayEngine(protocol)
        Protocol.WIREGUARD -> WireGuardEngine()
        Protocol.OPENVPN -> OpenVpnEngine()
        Protocol.SLOWDNS, Protocol.DNSTT -> DnsTunnelEngine(protocol)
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
