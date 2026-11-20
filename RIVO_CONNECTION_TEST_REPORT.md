# RIVO VPN — Connection Test Report (Part 7)

Last updated: 2026-11-20. Stages reported separately, per spec: a valid config
≠ reachable server ≠ handshake ≠ tunnel ≠ forwarded traffic.

## Loopback engine tests (this branch — real wire protocols, in-test servers)
| Stage | SOCKS5 | SOCKS4a | HTTP CONNECT |
|---|---|---|---|
| Config validation | PASS | PASS (incl. password-rejection rule) | PASS |
| Engine init / connect probe | PASS | PASS | PASS |
| Handshake | PASS (greeting) | PASS | PASS (CONNECT 200) |
| Authentication | PASS (correct pass accepted; wrong pass & missing creds rejected) | n/a (userid only) | PASS (407 → auth error surfaced) |
| Byte traffic through engine stream | PASS (echo round-trip) | PASS (echo via domain) | PASS (echo round-trip) |
| Disconnect/cleanup | PASS (stream close; engine disconnect) | PASS | PASS |

Evidence: `ProxyEngineIntegrationTest` (10 tests), CI run **44657290536 —
PASS** (HEAD `79c2aa3`). Classification granted: **ENGINE VERIFIED
(loopback)** for SOCKS5, SOCKS4/4a, HTTP Proxy. The loop also caught two
critical wire bugs before they shipped (BUG-005 missing SOCKS5 greeting,
BUG-006 SOCKS4 buffer oversize) — see `RIVO_BUG_TRACKER.md`.

## Everything else
| Test | Status | Missing requirement |
|---|---|---|
| VPN TUN establishment (any engine) | NOT TESTED | Android device/emulator |
| Traffic through the TUN relay | NOT TESTED | device/emulator |
| SSH / SSH+TLS / SSH+WS handshake | NOT TESTED | test SSH server (planned: MINA sshd JVM test) |
| Xray protocols handshake (VMess…WireGuard) | NOT TESTED | emulator (native core) or authorized servers |
| DNSTT + SSH live tunnel | BLOCKED | a dnstt-server + domain delegation |
| External SOCKS5 reference scenario | BLOCKED | credentials (never supplied; never hardcoded) |
| Reconnect / network switch / app restart | NOT TESTED | device/emulator |
| DNS leak behaviour on device | NOT TESTED | device/emulator |

No stage above is inferred from another stage's PASS.
