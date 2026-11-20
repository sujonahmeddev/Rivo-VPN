# RIVO VPN — Bug Tracker

Last updated: 2026-11-19 · Branch: `arena/3332ff3f-rivo-vpn`

## BUG-001 — "Could not exclude engine socket from the VPN interface (protect failed)" — FIXED (pending CI + device retest)

**Severity:** critical (blocked every engine connection through the VPN service).

**Root cause (two compounding defects):**
1. **Wrong startup order.** `RivoVpnService.connect()` called
   `engine.connect(config)` *before* `establishTun()`. Every engine socket was
   therefore passed to `VpnService.protect()` while no VPN interface existed.
   `protect()` is only meaningful against an established VPN; on several
   Android builds it returns `false` in that state, and
   `BaseTunnelEngine.protectedSocket()` correctly aborted — so connections
   failed up-front with exactly the reported message, most visibly for the
   SOCKS5 engine, which authenticates during `connect()`.
2. **Discarded protection results in the relay.** `RivoTunRelay` accepted
   `(Socket) -> Unit` protectors, silently throwing away the Boolean result,
   and `DnsRelay` ignored `protect(DatagramSocket)`'s result entirely — a
   failed protect would have used an unprotected DNS socket anyway (routing
   loop risk through the relay answering the query).

**Fix (commit `9a92a34`):**
- `RivoVpnService`: TUN is established **first**; the engine connects second;
  engine failure/timeout tears the TUN down through the existing
  `failAndStop()` path (closes `vpnInterface`, disconnects + cleans up the
  engine). `measureTcpLatency` now honours `protect()` and reports
  "unavailable" instead of measuring through the TUN.
- `BaseTunnelEngine.newProtectedSocket(description, host)`: one fail-closed
  protection path for all engines — protector returning `false` or throwing
  closes the socket and raises `IOException`; **no protector installed** now
  refuses non-loopback destinations instead of silently proceeding (the old
  `protect != null` check skipped protection entirely). Loopback is the only
  exemption (it never enters the TUN; needed by DNSTT's local SSH delegate and
  Xray's local inbound). SSH TLS/WebSocket transports were refactored onto
  this shared path.
- `RivoTunRelay` / `DnsRelay`: protectors are `(…) -> Boolean` and checked;
  a failed DNS protect drops the query with a logged warning rather than
  risking a loop.
- Native engines (Xray-core, dnstt-client subprocess) cannot call
  `VpnService.protect()` per-socket; they rely on Android's own-app TUN
  exclusion (`addDisallowedApplication(packageName)` in exclude mode; the VPN
  app is never in its own allowed list in include mode). Documented in
  `RIVO_ENGINE_STATUS.md` as a known design constraint, not a silent gap.

**Regression tests:** `SocketProtectionTest` (6 tests) — false protector,
throwing protector, missing protector (non-loopback refused pre-connect,
loopback allowed), accepting protector, protect-before-connect ordering.

**Retest status:** unit tests + CI build — see `RIVO_TEST_REPORT.md`.
On-device retest (real SOCKS5 connect through the TUN): **NOT TESTED** —
no device/emulator or test server available in this environment.

## Open items (not code bugs — verification/decision blockers)
| ID | Item | Status |
|---|---|---|
| BLOCK-001 | No on-device/emulator runtime verification of any engine | BLOCKED (no hardware in sandbox) |
| BLOCK-002 | SOCKS5 reference scenario (niceproxy.io:17521) end-to-end | BLOCKED (credentials not supplied; never hardcoded) |
| BLOCK-003 | DNSTT+SSH against a live dnstt-server | BLOCKED (no test server) |
| BLOCK-004 | Release APK unsigned (no signing secrets configured) | BLOCKED (maintainer decision) |
| LIMIT-001 | Relay is IPv4/TCP + DNS-UDP only; IPv6 and non-DNS UDP not relayed | Known limitation, documented in README |
| LIMIT-002 | SSR, Hysteria2, OpenVPN, SlowDNS, raw SSL/TLS engines not bundled; validation is real, connect fails honestly | Known limitation, UI-badged |
