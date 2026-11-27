package app.rivo.vpn.engine

import app.rivo.vpn.core.model.Protocol

/**
 * Single place that maps protocols → engine implementations.
 *
 * Rivo VPN is a DNSTT + SSH-only client: [Protocol.DNSTT] is the only
 * protocol and [app.rivo.vpn.engine.dnstt.DnsSshEngine] (source-built dnstt
 * client carrying a JSch SSH session) is the only engine. All other protocol
 * engines were permanently removed.
 *
 * [protectSocket] must route a socket outside the VPN interface
 * (VpnService.protect) to prevent routing loops. The VPN service passes its
 * own protect() implementation and establishes the TUN *before* connecting
 * the engine, so protect() always runs against a live VPN interface. Engines
 * fail closed: if protect() returns false the socket is closed and connect()
 * fails — an engine socket is never silently used unprotected.
 */
object EngineFactory {

    fun create(
        protocol: Protocol,
        protectSocket: (java.net.Socket) -> Boolean = { true }
    ): TunnelEngine = when (protocol) {
        Protocol.DNSTT -> app.rivo.vpn.engine.dnstt.DnsSshEngine()
    }.also { engine -> engine.attachProtector(protectSocket) }
}
