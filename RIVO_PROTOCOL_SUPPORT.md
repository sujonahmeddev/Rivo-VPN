# RIVO VPN — Protocol Support Matrix

Last updated: 2026-11-20 · App 1.1.0 (110) · Source of truth: `core/model/Protocol.kt`, `engine/EngineFactory.kt`, `docs/ENGINES.md`
Detailed per-protocol verification levels: `RIVO_PROTOCOL_AUDIT.md`. Note
2026-11-20: SOCKS4 is now genuinely selectable (`socksVersion` per config —
BUG-002), and SOCKS5/SOCKS4/HTTP are **ENGINE VERIFIED (loopback wire tests,
CI run 44657290536)**; the loop caught critical BUG-005/BUG-006. Nothing is
device-verified.

"Implemented" = a real engine performs the real handshake and carries bytes.
"Validation only" = full local validation exists; `connect()` fails fast with an
explicit honest error. Nothing in this app simulates a connection.

| # | Protocol (spec §4) | Status | Engine / transport | Remote-verified |
|---|---|---|---|---|
| 1 | VMess | Implemented | Xray-core (pinned libv2ray v26.11.9) | NOT TESTED (no server) |
| 2 | VLESS | Implemented | Xray-core (TLS/REALITY, xtls-rprx-vision) | NOT TESTED |
| 3 | SOCKS (SOCKS5/SOCKS4a) | Implemented | In-tree `ProxyTunnelEngine`, RFC 1929 auth, upstream chaining | NOT TESTED (BLOCK-002) |
| 4 | Trojan | Implemented | Xray-core | NOT TESTED |
| 5 | Shadowsocks | Implemented | Xray-core (legacy AEAD ciphers) | NOT TESTED |
| 6 | Shadowsocks2022 | Implemented | Xray-core (2022-blake3-*, key length enforced) | NOT TESTED |
| 7 | RAW JSON | Implemented (config format, not a protocol — per spec) | Xray-core; user outbounds preserved, local SOCKS inbound injected | NOT TESTED |
| 8 | ShadowsocksR | Validation only | No maintainable upstream core; Xray removed SSR | — |
| 9 | WireGuard | Implemented | Xray-core wireguard outbound (userspace, `noKernelTun`); import via share-link/.conf-ish text | NOT TESTED |
| 10 | SSH | Implemented | JSch 0.1.55, password/PEM key, host-key pinning | NOT TESTED |
| 11 | DNSTT + SSH | Implemented | Source-built dnstt-client (pinned commit, SHA-256 verified in CI) → JSch over 127.0.0.1 | NOT TESTED (BLOCK-003) |
| 12 | Hysteria2 | Validation only | QUIC core not bundled | — |
| 13 | HTTP Proxy | Implemented | In-tree HTTP CONNECT, Basic auth, upstream SOCKS5 chaining | NOT TESTED |
| 14 | SSH + SSL/TLS | Implemented (transport mode, per spec) | JSch over system-TLS socket: SNI, endpoint identification, system CA; `allowInsecure` is explicit opt-in + WARN log | NOT TESTED |
| 15 | SSH + WebSocket | Implemented (transport mode) | JSch over in-tree RFC 6455 transport (optional wss://) | NOT TESTED |

Also present: OpenVPN and SlowDNS and raw SSL/TLS categories — validation only,
honestly badged "engine not bundled" in the UI.

Every protocol has: URI/share-link parsing (`net/parsers`), field validation in
its engine's `validateConfiguration`, duplicate detection, `.rivo` container
support, and unit-test coverage of parsing/validation. No protocol has
device-verified connectivity — see `RIVO_VALIDATION_REPORT.md`.
