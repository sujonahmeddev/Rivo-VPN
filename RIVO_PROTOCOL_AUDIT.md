# RIVO VPN — Protocol Audit (Part 1/2)

Last updated: 2026-11-20 · Branch: `arena/e0af208c-rivo-vpn` · Base: main `1905f58`
Method: full source audit (95 Kotlin files), engine-by-engine. Status vocabulary
per Part 16: IMPLEMENTED → LOCALLY VALIDATED → ENGINE VERIFIED → CONNECTION
VERIFIED → TRAFFIC VERIFIED → FULLY VERIFIED. Statuses are **not** combined.

| # | Protocol | Engine | Highest honestly-claimed status | Evidence |
|---|---|---|---|---|
| 1 | VMess | Xray-core (pinned libv2ray v26.11.9) | LOCALLY VALIDATED | `XrayConfigBuilderTest` (12 tests, schema vs pinned core source); **engine never executed** (native, no device) |
| 2 | VLESS | Xray-core | LOCALLY VALIDATED | as above (incl. REALITY/flow rules) |
| 3 | SOCKS5 | In-tree `ProxyTunnelEngine` | **ENGINE VERIFIED (loopback)** | `ProxyEngineIntegrationTest`: real greeting/RFC1929 auth/CONNECT + byte traffic vs in-test server; wrong-password & auth-required rejections pass |
| 4 | SOCKS4/4a | In-tree (same engine, config-selected) | **ENGINE VERIFIED (loopback)** | SOCKS4a domain CONNECT + traffic test. **Was dead code until this branch (BUG-002)** |
| 5 | Trojan | Xray-core | LOCALLY VALIDATED | config-builder tests |
| 6 | Shadowsocks | Xray-core | LOCALLY VALIDATED | config-builder tests |
| 7 | Shadowsocks2022 | Xray-core | LOCALLY VALIDATED | key-length validation tests |
| 8 | RAW JSON | Xray-core (format, not a protocol) | LOCALLY VALIDATED | outbounds-required validation; user JSON preserved verbatim |
| 9 | ShadowsocksR | none bundled | LOCALLY VALIDATED (validation only) | `NotBundledEngine`: connect() fails honestly; UI-badged |
| 10 | WireGuard | Xray-core wireguard outbound (userspace) | LOCALLY VALIDATED | 32-byte key validation tests; no kernel TUN (by design, documented) |
| 11 | SSH | JSch 0.1.55 | LOCALLY VALIDATED | validation unit tests (user/pass-or-key, PEM shape); **no SSH server test exists** — handshake NOT TESTED |
| 12 | DNSTT + SSH | dnstt-client (pinned source build) + JSch | LOCALLY VALIDATED | field validation (64-hex key, NS domain); live tunnel BLOCKED (no dnstt-server) |
| 13 | Hysteria2 | none bundled | LOCALLY VALIDATED (validation only) | honest fail-fast engine |
| 14 | HTTP Proxy | In-tree HTTP CONNECT | **ENGINE VERIFIED (loopback)** | CONNECT + traffic test; 407 → auth-error mapping test |
| 15 | SSH + SSL/TLS | JSch over system TLS | LOCALLY VALIDATED | TLS/SNI/CA validation; handshake NOT TESTED |
| 16 | SSH + WebSocket | JSch over in-tree RFC 6455 | LOCALLY VALIDATED | `WebSocketFrameTest` (3) covers framing only; end-to-end NOT TESTED |

Also managed (not in the 15): OpenVPN, SlowDNS, raw SSL/TLS — validation only.

## Findings this audit (all fixed or recorded — see RIVO_BUG_TRACKER.md)
1. **BUG-002 (high):** SOCKS4 was dead code — advertised ("Built-in SOCKS4/SOCKS5
   engine") but unselectable. Fixed this branch: config-driven dialect.
2. **BUG-003 (medium):** Custom-config DNSTT form omitted the mandatory SSH
   username/password → configs saved there could never validate. Fixed.
3. **BUG-004 (low):** Custom-form DNSTT hints contradicted engine rules
   ("base64 public key" vs required 64 hex; nameserver placeholder showed an
   IP). Fixed.
4. SOCKS "UDP Associate" and "DNS resolution mode" (spec Part 5 advanced list)
   are **not implemented** by the engine/relay (non-DNS UDP gets ICMP
   unreachable) — correctly **not shown** in the form; recorded as limitation,
   not disguised as a feature.
5. No protocol has any device/TUN-level evidence. FULLY VERIFIED: **none**.
