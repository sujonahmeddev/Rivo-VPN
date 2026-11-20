# RIVO VPN — Engine Compatibility Matrix (Part 10)

Last updated: 2026-11-20 · "Test evidence" states exactly what ran; blank
runtime columns mean NOT TESTED, not "assumed working".

| Protocol | Engine + version | Transports | Auth | TLS | UDP | ABIs | Native libs | Known limitations | Test evidence |
|---|---|---|---|---|---|---|---|---|---|
| VMess | Xray-core v26.11.9 (pinned) | tcp, ws, grpc, kcp, httpupgrade, xhttp | UUID | tls/reality | via core (relay: TCP only) | arm64, armv7, x86_64 | libgojni.so (AAR) | TUN relay is IPv4/TCP+DNS | Config-builder unit tests |
| VLESS | Xray-core | same + xtls-rprx-vision flow | UUID | tls/reality (required by core rules) | same | same | same | `encryption` none/mlkem only | Config-builder unit tests |
| Trojan | Xray-core | tcp, ws, grpc | password | tls/reality | same | same | same | flow must be empty | Config-builder unit tests |
| Shadowsocks | Xray-core | tcp, ws | password + method | optional | same | same | same | legacy ciphers only | Unit tests |
| Shadowsocks2022 | Xray-core | tcp, ws | base64 PSK (16/32 B enforced) | optional | same | same | same | key length per cipher | Unit tests |
| RAW JSON | Xray-core | user-defined | user-defined | user-defined | user-defined | same | same | RIVO injects local SOCKS inbound only | Validation unit tests |
| WireGuard | Xray-core outbound | UDP endpoint (userspace Noise) | keypair + optional PSK | n/a (Noise) | native to protocol | same | same | No kernel TUN; `addresses` required | Key validation unit tests |
| SSH | JSch 0.1.55 | tcp | password / PEM key | n/a | n/a | all (pure Java) | none | JSch unmaintained; no openssh-key-v1 | Validation unit tests |
| SSH + SSL/TLS | JSch + system TLS | TLS 1.2+ (system) | password / PEM key | system CA, SNI, endpoint-id; `allowInsecure` explicit opt-in | n/a | all | none | — | Validation unit tests |
| SSH + WebSocket | JSch + in-tree RFC 6455 | ws / wss | password / PEM key | optional wss (same TLS rules) | n/a | all | none | — | Frame unit tests |
| DNSTT + SSH | dnstt pinned commit + JSch | udp / dot / doh DNS transports | SSH password / PEM key | DoT/DoH transports encrypted; Noise IK tunnel auth | DNS-carried | arm64, armv7, x86_64 | libdnsttclient.so (source-built) | Slow by nature; needs own dnstt-server | Field validation unit tests |
| SOCKS5 | In-tree | tcp | none / RFC 1929 user-pass | n/a | **UDP Associate NOT implemented** (relay answers ICMP unreachable) | all | none | No UDP | **Loopback wire tests (auth matrix)** |
| SOCKS4/4a | In-tree | tcp | userid only (no password exists) | n/a | no | all | none | Password configs rejected by validation | **Loopback wire tests** |
| HTTP Proxy | In-tree | tcp CONNECT | Basic (Proxy-Authorization) | n/a (CONNECT tunnelling) | no | all | none | 407 mapped to auth error | **Loopback wire tests** |
| ShadowsocksR | — | — | — | — | — | — | — | **Engine not bundled** | Validation-only tests |
| Hysteria2 | — | — | — | — | — | — | — | **Engine not bundled** (QUIC core absent) | Validation-only tests |

Upstream chaining (SOCKS5 upstream) is supported by all three proxy engines
and covered by code path sharing; it has no dedicated loopback test yet —
recorded, not hidden.
