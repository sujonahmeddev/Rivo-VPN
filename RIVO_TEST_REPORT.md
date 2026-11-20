# RIVO VPN — Test Report (spec §15)

Last updated: 2026-11-20 · Branch: `arena/e0af208c-rivo-vpn`

## Update 2026-11-20 (protocol pass)
- New suite `ProxyEngineIntegrationTest` (10 tests): real wire protocols
  against loopback servers — SOCKS5 no-auth/auth/wrong-password/auth-required,
  SOCKS4a domain CONNECT, SOCKS4+password & invalid-version validation,
  share-link dialect stamping, HTTP CONNECT + 407 mapping.
- **Suite total: 77 JVM unit tests.** Final CI run **44657290536 — PASS**
  (2026-11-20T01:57:12Z→02:03:22Z, HEAD `79c2aa3`): all tests, debug+release
  assemble, native-payload check. Artifacts: `rivo-vpn-debug-79c2aa35…`
  (80,754,031 B), `rivo-vpn-release-79c2aa35…` (73,705,323 B).
- The repair loop took 6 CI cycles (44653588740 → 44657290536) and caught
  three real bugs: BUG-002 completion (forced-SOCKS5 leftover), BUG-005
  (missing SOCKS5 greeting in openStream), BUG-006 (SOCKS4 buffer oversize).
  Full traces: `RIVO_REGRESSION_REPORT.md`, `RIVO_BUG_TRACKER.md`.
- CI diagnosability permanently improved: full test stack traces in logs
  (`app/build.gradle.kts`) + JUnit-XML failure surfacing step in the workflow.

## Automated tests that exist (67 JVM unit tests at the time of the original report)
| Suite | Tests | Covers |
|---|---|---|
| `RivoContainerTest` | 22 | `.rivo` round-trip, password/recipient entries, expiry, tamper/corruption/wrong-password rejection, metadata binding |
| `CredentialCipherTest` + `EngineValidationTest` | 10 | At-rest credential crypto; per-protocol validation incl. honest failure of unbundled/invalid configs |
| `XrayConfigBuilderTest` | 12 | Xray JSON generation per protocol, SS2022 key lengths, REALITY/flow rules, RAW passthrough |
| `ParsersTest` | 10 | Share-link parsing (vmess/vless/trojan/ss/ssr/hysteria2/WireGuard), malformed input |
| `SubscriptionClientTest` | 4 | Subscription fetch/parse/dedup semantics |
| `WebSocketFrameTest` | 3 | RFC 6455 frame encode/decode, masking, fragmentation |
| `SocketProtectionTest` *(new)* | 6 | BUG-001 regression: false/throwing/missing/accepting protector, loopback exemption, protect-before-connect |

## CI evidence
- Previous merged code (`ed8a196`→main): PR run 44529640350 **PASS** (6m54s) —
  dnstt source build, Kotlin compile, unit tests, APK native-payload check.
- This branch (`9a92a34` + reports): run 44568407347 — **PENDING at time of
  writing; this file must be updated with its conclusion before any release
  claim.** (Updated below when complete.)

## Test categories NOT performed (honest)
| Category | Status | Why |
|---|---|---|
| Instrumentation / Compose UI tests | NOT TESTED | None exist; no emulator in sandbox |
| APK install / first launch / permission flow | NOT TESTED | No device/emulator |
| VPN tunnel establishment + traffic forwarding | NOT TESTED | No device; no test servers |
| SOCKS5 reference scenario end-to-end | BLOCKED | Credentials not supplied (BLOCK-002) |
| DNSTT+SSH live tunnel | BLOCKED | No dnstt-server (BLOCK-003) |
| Network-switch / reconnect on hardware | NOT TESTED | No device |
| WorkManager refresh under Doze/battery-saver | NOT TESTED | No device |

## Counts (this session)
- PASS: 67/67 JVM unit tests + CI assemble/payload checks (runs 44568407347,
  44568674843).
- FAIL: 0.
- BLOCKED: 3 external test scenarios (BLOCK-001..003).
- NOT TESTED: all runtime/device categories above.
