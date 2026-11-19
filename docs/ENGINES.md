# Engine status & integration guide

RIVO never ships an engine that doesn't work. This document states exactly what is
bundled, what is not, and how to bundle the native cores when building a distribution
that carries them.

## Currently bundled (functional out of the box)

| Protocol | Engine | Notes |
|---|---|---|
| SSH | JSch 0.1.55 | Password or PEM private key. Host-key pinning via `hostKeyFingerprint` (SHA-256 hex). Keep-alive, connect timeout, compression configurable via extras. |
| HTTP Proxy | Built-in (`ProxyTunnelEngine`, HTTP CONNECT) | Basic auth when username/password set; chained upstream SOCKS5 supported; per-request timeout; aborts honestly on non-2xx CONNECT responses. |
| SOCKS Proxy | Built-in (`ProxyTunnelEngine`, SOCKS5 / SOCKS4 / SOCKS4a) | RFC 1929 username/password auth for SOCKS5; SOCKS4a domain resolution; chained upstream SOCKS5 supported. |

## Not bundled — managed but not connectable in this build

| Protocol | Engine to bundle | Anchor |
|---|---|---|
| SSL/TLS | tunnel-tls core | [#ssl-tls](#ssl-tls) |
| VMess / VLESS / Trojan / Shadowsocks / ShadowsocksR | Xray-core via libxray AAR | [#xray-core](#xray-core) |
| WireGuard | wireguard-go (tun library) | [#wireguard](#wireguard) |
| OpenVPN | openvpn-android (ics-openvpn fork or upstream) | [#openvpn](#openvpn) |
| SlowDNS / DNSTT | dnstt-client / slowdns | [#dnstt](#dnstt) |

For these, `EngineFactory.create(protocol)` returns a **validating engine**:
`validateConfiguration` performs real checks (UUIDs, base64 keys, ports, network types,
required SNI/keys) and `connect()` fails fast with an explicit message that includes the
documentation anchor. No connection is ever simulated.

The UI marks such configurations with an amber **“engine not bundled”** badge on the list
and details screens; the Configs detail sheet's *Test connection* action reports the same
honest failure.

## Validation contract

Every engine (bundled or not) implements `TunnelEngine`:

```kotlin
interface TunnelEngine {
    val protocol: Protocol
    suspend fun validateConfiguration(config: VpnConfig): ValidationResult
    suspend fun connect(config: VpnConfig): ConnectionResult
    suspend fun openStream(host: String, port: Int): TunnelStream
    suspend fun disconnect()
    fun getStatus(): EngineStatus
    fun getStatistics(): EngineStatistics
    fun getLogs(): List<EngineLogEntry>
    fun cleanup()
    fun attachProtector(protectSocket: (java.net.Socket) -> Boolean)
}
```

- `connect()` must only report success after the tunnel is genuinely established and
  authenticated (e.g. JSch session opened + `session.connect()` returned).
- `openStream()` must route traffic through the established session; it throws
  `UnsupportedOperationException` for not-bundled engines.
- The VPN service calls `attachProtector { socket -> vpnService.protect(socket) }` so the
  engine's sockets bypass the TUN (no routing loop). Unit tests pass `{ true }`.
- Logs through `getLogs()` are already redacted by `Redactor` (hosts, credentials, UUIDs).

## Bundling Xray-core

1. Add the Xray library dependency (e.g. `app.rivo:libxray` AAR or an internal fork of
   `Xray-core` with an AAR packaging). Licenses: Xray-core is MPL-2.0 — comply per its
   terms.
2. Create `XrayTunnelEngine : BaseTunnelEngine(protocol)`:
   - `connect()`: translate `VpnConfig` + `extras` (uuid, network, wsPath/wsHost, sni,
     security, reality keys, …) into an Xray client config JSON; start the in-process core;
     wait for readiness; set state `READY`.
   - `openStream()`: dial through the core (e.g. `libXray.Dial(network, address)`).
3. Register it in `EngineFactory`:
   ```kotlin
   Protocol.VMESS, Protocol.VLESS, Protocol.TROJAN, Protocol.SHADOWSOCKS, Protocol.SHADOWSOCKSR -> XrayEngine(protocol)
   ```
4. Flip `Protocol.*.engineBundled = true` for the enabled protocols — the UI badge and
   the "engine not bundled" notes disappear automatically.
5. Add integration tests that connect to a local Xray server fixture in CI.

## Bundling WireGuard

1. Add `com.wireguard.android:tunnel` or build `wireguard-go` as an `.so` + thin JNI
   wrapper. Licenses: wireguard-go is MIT; the Android tunnel library is Apache-2.0.
2. Implement `connect()`:
   - Parse `VpnConfig.extras` (`privateKey`, `peerPublicKey`, `allowedIps`, `dns`, `keepAlive`, `mtu`).
   - Establish the UDP socket through `protect()` before handshaking.
   - Report `READY` only after the handshake completes (first valid peer response).
3. MTU default 1420; DNS pushed to the TUN via `VpnService.Builder.addDnsServer`.
4. Allowed-IPs map directly onto `VpnService.Builder.addRoute(...)`.

## Bundling OpenVPN

1. Use the `ics-openvpn`/`openvpn-android` library or embed `openvpn` 3.x core with its
   JNI bindings. License: GPLv2 — this affects your distribution; check before shipping.
2. `.ovpn` profiles are imported via the existing parser path (see
   `net/parsers/`) into `VpnConfig.extras["ovpnProfile"]`.
3. The engine must honor `auth`, `ca`, `cert`, `key` blocks; never log them (use `Redactor`).

## Bundling DNSTT / SlowDNS

1. Ship the `dnstt-client` binary for the supported ABIs (arm64-v8a, armeabi-v7a, x86_64)
   with `useLegacyPackaging(true)` or an extracted-native-libs setup.
2. `connect()`: spawn the client as a subprocess pointed at a local SOCKS/HTTP port on
   `127.0.0.1`, or embed the Go core via gomobile (`gomobile bind`).
3. Wire `openStream()` to dial the local port.
4. Keys live in `extras["publicKey"]` (dnstt) as base64.

## SSL/TLS

`SSL_TLS` is a shared category; today no raw TLS-tunnel core ships. Two common paths:
stunnel-style TLS termination (wrap SSH/HTTP in TLS), or a CONNECT-over-TLS engine.
Either way, implement `TunnelEngine` exactly as above and register it for `Protocol.SSL_TLS`.

## Why the current build ships only three engines

Each native core is megabytes of binaries with its own license terms, ABI matrix and
update cadence. Bundling them unreviewed would violate the "no unverified dependencies"
rule. The app is structured so each engine is an isolated drop-in — see
`engine/EngineFactory.kt`.
