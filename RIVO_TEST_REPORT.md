# RIVO VPN — Test Report (spec §15)

Last updated: 2026-11-19 · Branch: `arena/3332ff3f-rivo-vpn`

## Automated tests that exist (67 JVM unit tests)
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
- PASS: unit-test level only — final number from CI run 44568407347.
- FAIL: 0 known (pending CI confirmation).
- BLOCKED: 3 external test scenarios (BLOCK-001..003).
- NOT TESTED: all runtime/device categories above.
