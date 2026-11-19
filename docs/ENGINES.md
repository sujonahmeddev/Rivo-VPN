# Engine status & integration guide

RIVO never ships an engine that doesn't work. This document states exactly what is
bundled, how it reached the device, what is not bundled, and how to add more.

## Currently bundled (functional in this build)

| Protocol | Engine | Provenance & notes |
|---|---|---|
| SSH | JSch 0.1.55 | Password or PEM private key (`privateKey` extra). Host-key pinning via `hostKeyFingerprint` (SHA-256 hex). Keep-alive, connect timeout, compression configurable via extras. |
| SSH + SSL/TLS | `SshTunnelEngine` (TLS transport) | JSch over a **system TLS socket** (`SSLContext`, SNI, TLS endpoint-identification = HTTPS certificate/hostname verification against the system CA store). `extras["sni"]` overrides the SNI host; `extras["caCertPem"]` trusts a private CA instead; `extras["allowInsecure"] = "true"` disables verification (explicit opt-in, logged as WARN). |
| SSH + WebSocket | `SshTunnelEngine` (WebSocket transport) | RFC 6455 client implemented in-tree (`engine/.../WebSocketTransport.kt`): Upgrade handshake with Sec-WebSocket-Accept verification, masked binary frames, ping/pong, fragmentation reassembly. Server bytes ride as binary frames. `extras["wsPath"]`, `wsHost`, `wsTls=true` (wss:// TLS wrap with the same SNI/verification story as SSH+TLS), `wsTlsSni`. |
| HTTP Proxy | Built-in (`ProxyTunnelEngine`, HTTP CONNECT) | Basic auth; chained upstream SOCKS5; per-request timeout; aborts on non-2xx CONNECT. |
| SOCKS Proxy | Built-in (`ProxyTunnelEngine`, SOCKS5 / SOCKS4 / SOCKS4a) | RFC 1929 auth for SOCKS5; SOCKS4a domain resolution; chained upstream SOCKS5. |
| VMess | Xray-core (pinned) | See "Xray-core" below. Networks: tcp/raw, ws, grpc, kcp, httpupgrade, xhttp/splithttp. |
| VLESS | Xray-core (pinned) | TLS & REALITY (`realitySettings`: serverName, fingerprint, publicKey, shortId, spiderX). Flow: `xtls-rprx-vision` supported; `encryption` must be `none` or `mlkem768x25519plus.*` (per pinned core). |
| Trojan | Xray-core (pinned) | Password-only auth (TLS/REALITY as configured); `flow` must be empty (per pinned core). |
| Shadowsocks | Xray-core (pinned) | Legacy ciphers (e.g. `aes-256-gcm`, `chacha20-ietf-poly1305`). |
| Shadowsocks 2022 | Xray-core (pinned) | `2022-blake3-aes-128-gcm` (16-byte key), `2022-blake3-aes-256-gcm` / `2022-blake3-chacha20-poly1305` / `2022-blake3-chacha12-poly1305` (32-byte keys). Keys are base64; length enforced at validation. |
| WireGuard | Xray-core (pinned, wireguard outbound) | UDP endpoint, Noise_IKpsk2 handshake, `noKernelTun` (userspace). `privateKey`, `peerPublicKey`, optional `preSharedKey`, `allowedIps`, `addresses` (required — RIVO tunnels, it does not kernel-bind), `mtu` (default 1380), `keepAlive`. |
| Xray JSON (RAW) | Xray-core (pinned) | User supplies outbounds/routing/dns; RIVO always injects its local SOCKS inbound. Validation requires a non-empty `outbounds` array; unknown fields are preserved — never rewritten. |
| **DNSTT + SSH** | dnstt-client (pinned source build) + JSch | See "DNSTT + SSH" below. dnstt tunnel → local TCP endpoint on 127.0.0.1 → SSH (JSch) through the tunnel → per-flow direct-tcpip channels → TUN. |

### Xray-core

- **Package:** `libv2ray.aar` from the official
  [`2dust/AndroidLibXrayLite`](https://github.com/2dust/AndroidLibXrayLite) release
  **v26.11.9**, built against Xray-core `676eaf66f8f05d4d558ee7a74b4736623d3feeb9`.
- **Provenance & integrity:** CI downloads the AAR at build time and enforces
  `sha256 = cdfef146218233a31a8b52c8b1016557730d3b63fc121d4c84cacea50e669155`
  (see `.github/workflows/android-build.yml`). The binary is cached between runs; the hash
  is checked on every build. The AAR is not committed to git (`/app/libs` is ignored).
- **License:** Xray-core is MPL-2.0; AndroidLibXrayLite packaging is MIT. Both terms
  permit redistribution; attribution is in this document and the About screen.
- **Runtime:** `XrayRuntime` initializes the gomobile core once per process
  (`go.Seq.setContext`, `Libv2ray.initCoreEnv` with an app-private asset dir and the
  device seed), then each `XrayEngine.connect()` builds the JSON config
  (`XrayConfigBuilder`, schema verified against the pinned xray-core source) and starts
  the core on a 127.0.0.1 high port with a no-auth SOCKS inbound (policy level 8). Per-flow
  `openStream()` performs an RFC 1928 SOCKS CONNECT dial to that inbound. The VPN
  process is excluded from the TUN (`addDisallowedApplication(packageName)`), so the
  core's own egress can never loop back into the tunnel.
- **Maturity note:** the configuration generator and validators are unit-tested
  (`XrayConfigBuilderTest`). End-to-end connectivity against live servers is **not**
  verified in CI (no test servers); see the QA report for the compatibility matrix.

### DNSTT + SSH

- **Upstream:** David Fifield's *dnstt* (public domain / CC0,
  `www.bamsoftware.com/software/dnstt/`). Sources mirrored at
  `github.com/samanajd2/dnstt` @ commit `b2e9bbc2d95a91a265dc43191c673085243040ce`,
  downloaded as a tarball with
  `sha256 = bfaf91995ba3b387660394c27340917dbfd5b2ca22e8fbd10250519b7a64e374`
  (verified on every CI build).
- **Build:** CI compiles `dnstt-client` from that source with the Go toolchain
  (`CGO_ENABLED=0`, `GOOS=android`) for `arm64-v8a`, `armeabi-v7a` (GOARM=7) and `x86_64`,
  installs the binaries as `libdnsttclient.so` in `jniLibs`, and Android unpacks them to
  the executable `nativeLibraryDir` — the only location an app can exec a binary from.
  License text: `docs/licenses/dnstt-COPYING` (CC0-1.0).
- **Runtime:** `DnsSshEngine` spawns the client as a subprocess
  (`dnstt-client -udp|-dot|-doh … -pubkey <64hex> <domain> 127.0.0.1:<port>`), waits for
  the local TCP listener (bounded, with early exit + stderr capture on failure), then runs
  a standard JSch SSH session through that endpoint. SSH byte streams therefore ride
  inside DNS queries; the SSH endpoint sees a normal SSH connection.
- **Cleanup:** `disconnect()` closes the SSH session, then destroys the subprocess
  (SIGTERM → wait → SIGKILL). Stream closure closes underlying sockets/channels.
- **Threat model:** DNS transport (and its encryption) is only as strong as the dnstt
  tunnel protocol — Noise IK with the server's public key (authenticated), KCP/smux
  framing. Host-key pinning is available and recommended (carry `hostKeyFingerprint`).

## Not bundled — managed but not connectable in this build

| Protocol | Why not bundled yet |
|---|---|
| ShadowsocksR (SSR) | No maintainable upstream Go core to bundle (xray-core removed SSR years ago). Validation is real; `connect()` fails fast with this anchor. Shipping an abandoned/broken SSR implementation would violate the "no fake engines" rule. |
| Hysteria2 | Requires the hysteria v2/QUIC core; not yet bundled. Validation is real. |
| SlowDNS | dnstt supersedes it in this build; the SlowDNS core is not bundled. |
| OpenVPN | Requires the GPLv2 openvpn-android core; not yet bundled. |
| SSL/TLS (raw) | Raw TLS-tunnel core not bundled; use SSH+TLS or SSH+WebSocket instead (both fully bundled). |

For these, `EngineFactory.create(protocol)` returns a **validating engine**:
`validateConfiguration` performs real checks and `connect()` fails fast with an explicit,
actionable message. No connection is ever simulated. The UI marks such configurations with
an amber **“engine not bundled”** badge.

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

- `connect()` must only report success after the tunnel is genuinely established
  (e.g. the SSH handshake completed, or the Xray core opened its local inbound).
- `openStream()` must route traffic through the established session; it throws for
  not-bundled engines.
- The VPN service calls `attachProtector { socket -> vpnService.protect(socket) }` so the
  engine's sockets bypass the TUN (no routing loop). Unit tests pass `{ true }`.
- Logs through `getLogs()` are redacted by `Redactor` (hosts, credentials, UUIDs).

## ABI / packaging matrix (CI-produced APKs)

| Payload | arm64-v8a | armeabi-v7a | x86_64 |
|---|---|---|---|
| Xray-core (`libgojni.so` via libv2ray.aar, gomobile) | ✓ | ✓ | ✓ |
| dnstt client (`libdnsttclient.so`, static, source-built) | ✓ | ✓ | ✓ |

The CI `Verify APK contains native engine payloads` step fails the build if either
payload is missing from the debug APK.

## Adding another engine

1. Implement `TunnelEngine` (usually `BaseTunnelEngine`) in `engine/<name>/`.
2. Validate for real — no format-passing acceptance of unusable configs.
3. Register in `EngineFactory` and flip `Protocol.<name>.engineBundled = true`.
4. Prefer checksum-pinned artifacts downloaded/verified/built in CI over committed
   binaries or unreviewed dependencies. Record provenance + license + hash here.
5. Add unit tests for the config translation; state honestly what is untested.
