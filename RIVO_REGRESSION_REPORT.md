# RIVO VPN — Regression Report

Last updated: 2026-11-20

| Bug | Fix | Regression test | Status |
|---|---|---|---|
| BUG-001 "protect failed" (engine connected before TUN existed; protect results discarded) | PR #3 (`9a92a34`): TUN-first ordering, fail-closed `newProtectedSocket`, Boolean-checked relay protectors | `SocketProtectionTest` (6 tests: false/throwing/missing/accepting protector, loopback, ordering) | PASS in CI (runs 44568407347, 44568674843, 44570117329); device retest NOT TESTED |
| BUG-002 SOCKS4 dead code (advertised, unselectable) | This branch (`1ca43f7`): config-driven `socksVersion`, parser stamping, form selector | `ProxyEngineIntegrationTest`: SOCKS4a wire test, SOCKS4+password validation, invalid-version validation, share-link stamping | Pending CI at writing — updated in RIVO_TEST_REPORT.md |
| BUG-003 Custom DNSTT form missing mandatory SSH credentials | This branch: username/password fields added | Covered by engine validation path (DNSTT requires credentials — `DnsSshEngine.validateConfiguration`); form-level UI test does not exist (no UI test harness) | Code-fixed; UI NOT TESTED |
| BUG-004 Custom DNSTT hints contradicting engine rules | This branch: hints corrected (ns domain / 64 hex) | n/a (copy fix) | Fixed |

Standing rule: no failing test has ever been disabled to reach green; the
suite only grows (61 → 67 → 76 tests).
