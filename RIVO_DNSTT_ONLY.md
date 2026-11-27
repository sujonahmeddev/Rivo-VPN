# DNSTT + SSH-only conversion — session report

Branch: `arena/405bae0c-rivo-vpn` (from `main` @ `c7fdfe9`, PR #6 merge).
Instruction (Bengali): "Keep the DNSTT + SSH protocol and permanently remove
every other protocol from the app — not just from the UI, completely."

## What was removed (permanently, app-wide)

- **Protocols:** VMess, VLESS, Trojan, Shadowsocks, Shadowsocks 2022, SSR,
  WireGuard, OpenVPN, Hysteria2, SlowDNS, raw SSL/TLS, HTTP Proxy, SOCKS4/5,
  Xray JSON (RAW), standalone SSH, SSH+TLS, SSH+WebSocket. `Protocol` enum now
  has exactly one entry: `DNSTT` ("DNSTT + SSH").
- **Engines:** `engine/xray/*` (XrayEngine, XrayConfigBuilder, XrayRuntime,
  LocalSocksClient), `ProxyTunnelEngine` (HTTP CONNECT + SOCKS),
  `NotBundledEngines` (SSR/HY2/OpenVPN/SlowDNS/TLS stubs),
  `net/relay/websocket/WebSocketTransport`. `SshTunnelEngine` was simplified
  to the PLAIN SSH layer that `DnsSshEngine` delegates to (TLS/WS transports,
  trust-manager helpers and `forTransport` deleted). `EngineFactory` maps the
  single protocol.
- **Parsers & import machinery:** `ShareLinkParser`, `WireGuardConfParser`,
  QR scan + QR codec screens, clipboard share-link import, the paste-in
  "Config Validator" tool, the generic Custom config form (the DNSTT + SSH
  form remains the one creation path).
- **Subscriptions** (share-link delivery for the removed protocols): client,
  repository, refresh worker, settings row, screen, auto-refresh scheduling;
  Room `subscriptions` entity/DAO dropped via `MIGRATION_2_3` (DB v3;
  configurations/collections/history/logs untouched).
- **Build pipeline:** libv2ray AAR download/cache/SHA-256 gate and its APK
  payload check removed from CI; ZXing and WorkManager dependencies removed
  from Gradle. The APK now carries only the source-built dnstt client.
- **Docs:** README, docs/ENGINES.md, THIRD_PARTY_LICENSES.md rewritten for the
  single-protocol reality; FILE_MANIFEST regenerated (148 files).

Total: 55+ files changed in the main commit, −4,781 lines.

## What was deliberately kept

DNSTT + SSH engine end-to-end (dnstt subprocess + JSch layer + TUN relay),
`.rivo` import/export + Device Access Tokens, collections, history, per-app
routing / Smart Split, kill switch, auto-connect, live traffic, Config
Tester, Auto Best Config, network tools, premium About + Telegram.

## Compatibility behaviour

Legacy databases / `.rivo` files naming a removed protocol: rows fail
`Protocol.fromName` and are filtered out on load (`ConfigRepository`,
all read paths already `mapNotNull`) — never silently relabelled DNSTT, and
no destructive DB wipe (migration only drops the subscriptions table).

## Verification (CI run 46031969557 + docs runs — all SUCCESS)

| Check | Result |
|---|---|
| Unit tests | PASS — 74 tests (suites belonging to removed code were deleted with it; kept suites adapted to DNSTT-only: engine validation incl. honest-fail connect, container roundtrip, socket protection, best-config/tester, About, navigation) |
| Android lint | PASS — 0 errors |
| Debug APK | PASS (native payload check: dnstt per-ABI present) |
| Release APK (R8) | PASS |
| One intermediate run failed ONLY on artifact-storage quota (upload step; tests+lint had passed) | uploads are now non-gating publishing steps; quota deletion is 403 for this token — noted, not hidden |
| On-device DNSTT tunnel | NOT TESTED — no device/emulator (unchanged blocker) |

No test was disabled to reach green; protocol-code tests were removed only
together with the protocol code they tested.
