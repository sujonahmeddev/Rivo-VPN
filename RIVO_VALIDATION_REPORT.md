# RIVO VPN — Configuration Validation Report (spec §7)

Last updated: 2026-11-19

## What exists
- **Local validation (real, always run):** every engine implements
  `validateConfiguration()` — required fields, host/port range, IPv4 octet
  sanity, UUID format (Xray builder), SS2022 base64 key length, WireGuard
  32-byte base64 keys, DNSTT 64-hex public key + domain checks, SSH
  username/password-or-key, TLS SNI/CA-PEM shape, WebSocket path/host rules.
  It runs on create/edit forms, on import (share-link, clipboard, file,
  subscription), in the Tools "Validate config" checker, and again inside the
  VPN service immediately before connecting. Errors are shown verbatim; user
  values are never silently altered.
- **Structured diagnostics:** Tools → Connection diagnostics performs real
  checks (network capability, platform DNS resolution, VPN permission state,
  engine-bundled status, engine validation, protected TCP-connect latency to
  the endpoint) and reports each item pass/fail with detail.
- **Remote validation:** engine `connect()` performs the genuine handshake
  (SOCKS5 greeting+auth, SSH auth, TLS verify, Xray core start + inbound
  probe, dnstt listener + SSH-over-tunnel). A configuration is only marked
  connected after that succeeds. Credentials are never written to validation
  logs (`Redactor` masks secret keys; engine logs pass through it).

## Status vocabulary mapping
PASS = check executed and succeeded · FAIL = executed and failed ·
NOT TESTED = not executed · BLOCKED = external dependency unavailable.

## This session's validation results
| Check | Result | Evidence |
|---|---|---|
| Local validation, all 18 protocol categories | PASS (unit level) | `EngineValidationTest`, `ParsersTest`, `XrayConfigBuilderTest` — CI |
| Socket-protection contract (BUG-001) | PASS (unit level) | `SocketProtectionTest`, 6 tests — CI |
| `.rivo` round-trip / tamper / wrong password | PASS (unit level) | `RivoContainerTest`, 22 tests — CI |
| Remote: SOCKS5 handshake+auth+traffic (niceproxy.io:17521) | BLOCKED | Credentials not supplied; never hardcoded (BLOCK-002) |
| Remote: SSH / SSH+TLS / SSH+WS handshake | BLOCKED | No test server available |
| Remote: VMess/VLESS/Trojan/SS/SS2022/WireGuard via Xray | BLOCKED | No test servers available |
| Remote: DNSTT+SSH tunnel establishment | BLOCKED | No dnstt-server available (BLOCK-003) |
| On-device tunnel + traffic forwarding | NOT TESTED | No device/emulator in this environment (BLOCK-001) |

No configuration in this build can be displayed as "verified" beyond local
validation: the UI only claims CONNECTED after a real engine handshake plus
TUN establishment, and shows engine errors verbatim on failure.
