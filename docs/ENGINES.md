# Engine status & integration guide

Rivo VPN ships exactly **one** engine for exactly **one** protocol: **DNSTT + SSH**.
Every other protocol engine (Xray-core family, HTTP/SOCKS proxies, standalone
SSH variants, and the validation-only stubs for SSR/Hysteria2/OpenVPN/SlowDNS/raw
TLS) was permanently removed — code, parsers, UI and CI pipeline — by product
decision. This document describes what remains.

## The engine: DNSTT + SSH

- **Upstream:** David Fifield's *dnstt* (public domain / CC0,
  `www.bamsoftware.com/software/dnstt/`). Sources mirrored at
  `github.com/samanajd2/dnstt` @ commit `b2e9bbc2d95a91a265dc43191c673085243040ce`,
  downloaded as a tarball with
  `sha256 = bfaf91995ba3b387660394c27340917dbfd5b2ca22e8fbd10250519b7a64e374`
  (verified on every CI build).
- **Build:** CI compiles `dnstt-client` from that source with the Go toolchain
  (`CGO_ENABLED=0`, `GOOS=android`) for `arm64-v8a`, `armeabi-v7a` (GOARM=7),
  `x86_64` and `x86` (32-bit), installs the binaries as `libdnsttclient.so` in
  `jniLibs`, and — because the app sets `jniLibs.useLegacyPackaging=true` —
  Android extracts them at install time to the executable `nativeLibraryDir`,
  the only location an app can exec a binary from. (With AGP 8's default
  packaging the .so would stay inside the APK and could never be executed;
  that was the v1.1.3 "not bundled" field bug.) License text:
  `docs/licenses/dnstt-COPYING` (CC0-1.0).
- **Runtime:** `DnsSshEngine` spawns the client as a subprocess
  (`dnstt-client -udp|-dot|-doh … -pubkey <64hex> <domain> 127.0.0.1:<port>`),
  waits for the local TCP listener (bounded, with early exit + stderr capture on
  failure), then runs a JSch SSH session through that endpoint (the SSH layer is
  `SshTunnelEngine`, kept solely as this engine's delegate). SSH byte streams
  ride inside DNS queries; the SSH endpoint sees a normal SSH connection.
  Per-flow direct-tcpip channels carry the device's traffic to the TUN relay.
- **Cleanup:** `disconnect()` closes the SSH session, then destroys the subprocess
  (SIGTERM → wait → SIGKILL). Stream closure closes underlying sockets/channels.
- **Threat model:** DNS transport (and its encryption) is only as strong as the
  dnstt tunnel protocol — Noise IK with the server's public key (authenticated),
  KCP/smux framing. SSH host-key pinning is available and recommended (carry
  `hostKeyFingerprint`).

## Validation contract

The engine implements `TunnelEngine`:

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

- `connect()` reports success only after the dnstt listener is up **and** the
  SSH handshake has completed. If the dnstt binary is unavailable (e.g. a local
  build without the CI-produced `jniLibs`), connect fails with that exact
  reason — never a simulated success.
- `DnsSshEngine.validateConfiguration` checks, for real: remarks present; DNS
  resolver is a valid IPv4/hostname with port 1–65535; `nameserver` is a valid
  domain; `publicKey` is exactly 64 hex digits; SSH username present and
  password-or-private-key present; `sshPort` numeric/in range; `dnsTransport`
  ∈ {udp, dot, doh} (DoH requires an `https://` URL); timeout/keepAlive ranges.
- The VPN service calls `attachProtector { socket -> vpnService.protect(socket) }`
  and establishes the TUN **before** connecting the engine, so engine sockets
  bypass the TUN (no routing loop) and protect() runs against a live interface.
  Engines fail closed when protect() fails.
- Logs through `getLogs()` are redacted by `Redactor`.

## Persistence note

`Protocol` has a single entry (`DNSTT`). Databases and `.rivo` files from
older multi-protocol builds may name removed protocols; those configuration
rows fail to resolve and are filtered out on load (`ConfigRepository`) —
never silently relabelled as DNSTT. The `subscriptions` table was dropped in
Room `MIGRATION_2_3` together with the subscription feature.

## ABI / packaging matrix (CI-produced APKs)

| Payload | arm64-v8a | armeabi-v7a | x86_64 | x86 |
|---|---|---|---|---|
| dnstt client (`libdnsttclient.so`, static, source-built) | ✓ | ✓ | ✓ | ✓ |

The CI `Verify APK contains native engine payloads` step fails the build if
the dnstt client is missing from the debug APK, and
`Verify release payloads are install-extractable` fails it if any release-APK
payload is stored uncompressed (which would stop the installer extracting
it, making the client unrunnable). There is no longer any libv2ray/Xray
payload in the APK.
