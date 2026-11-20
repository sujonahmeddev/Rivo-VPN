# RIVO VPN — Regression Report

Last updated: 2026-11-20

| Bug | Fix | Regression test | Status |
|---|---|---|---|
| BUG-001 "protect failed" (engine connected before TUN existed; protect results discarded) | PR #3 (`9a92a34`): TUN-first ordering, fail-closed `newProtectedSocket`, Boolean-checked relay protectors | `SocketProtectionTest` (6 tests: false/throwing/missing/accepting protector, loopback, ordering) | PASS in CI (runs 44568407347, 44568674843, 44570117329); device retest NOT TESTED |
| BUG-002 SOCKS4 dead code (advertised, unselectable) | This branch (`1ca43f7` + `4e64c87` forced-version leftover): config-driven `socksVersion`, parser stamping, form selector | `ProxyEngineIntegrationTest`: SOCKS4a wire test, SOCKS4+password validation, invalid-version validation, share-link stamping | **PASS** — CI run 44657290536 (after failing runs 44653588740/44653922535/44654715493 exposed the leftovers) |
| BUG-005 SOCKS5 openStream never sent RFC 1928 greeting (critical: all SOCKS5 flows hang) | `8da0d2f`: greet+auth on the flow socket before CONNECT | Same loopback suite (SOCKS5 no-auth + auth echo tests) | **PASS** — run 44657290536 |
| BUG-006 SOCKS4 request buffer 2 bytes oversized (payload corruption) | `23668fa`: size formula 2+2+4+… | SOCKS4a echo test (`expected:<[socks4a-check]> but was:<[??socks4a-che]>` before fix) | **PASS** — run 44657290536 |
| Parser `socks4://` dispatch branch lost to an edit race | `79c2aa3` (verified in tree before commit) | Share-link dialect test (ClassCastException before fix) | **PASS** — run 44657290536 |
| BUG-003 Custom DNSTT form missing mandatory SSH credentials | This branch: username/password fields added | Covered by engine validation path (DNSTT requires credentials — `DnsSshEngine.validateConfiguration`); form-level UI test does not exist (no UI test harness) | Code-fixed; UI NOT TESTED |
| BUG-004 Custom DNSTT hints contradicting engine rules | This branch: hints corrected (ns domain / 64 hex) | n/a (copy fix) | Fixed |

Standing rule: no failing test has ever been disabled to reach green; the
suite only grows (61 → 67 → 77 tests). The 6-cycle repair loop on this branch
is documented run-by-run in `RIVO_TEST_REPORT.md`; two of the failures were
caused by parallel-edit races dropping committed edits, so fixes are now
always verified in the committed tree (`git show HEAD:<path>`) before push.
