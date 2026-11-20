# Rivo VPN — ULTIMATE MASTER UPDATE (Phases 1–17 record)

Branch: `arena/bc050319-rivo-vpn` (from `main` @ `63c8ca9`). This document is the
Phase 1 audit summary, the implementation record, and the Phase 17 evidence
table. Nothing here upgrades a verification level without evidence.

## Phase 1 — Audit findings (before any change)

- Stack: Kotlin 1.9.24, Jetpack Compose (Material 3), Room/DataStore/WorkManager,
  min/target SDK per `app/build.gradle.kts`; CI-only build path (no local SDK).
- Visible name was still **RIVO VPN** (`strings.xml` `app_name`, Home header,
  Settings, About, notification channel/session, TUN session name, export titles).
  Internal identifiers (package `app.rivo.vpn`, `.rivo` format, `RIVO1-` token
  prefix, engine class names) deliberately kept unchanged.
- Per-App VPN already existed (screen + prefs + `establishTun` wiring) but the
  routing decision logic was inline in the service and duplicated nowhere —
  extracted into one shared resolver (`PerAppRouting`) used by the service,
  the Per-App screen semantics, and the new Smart Split Tunneling screen.
- Traffic monitor already sampled REAL relay counters once per second into a
  60-sample graph, but `VpnState.updateCounters` truncated elapsed time to
  whole seconds, distorting every rate. Fixed with millisecond math
  (`SpeedMath`) — still purely counter-delta based.
- Auto-connect existed only as (a) master toggle + BootReceiver and
  (b) auto-reconnect on network change. No per-network-type rules, no SSID
  rules. Added `AutoConnectRules` + `AutoConnectManager`.
- No kill switch existed. Added an app-level blockade (see honesty note below).
- No config tester / best-config existed. Tools had a paste-in validator only.
- About page hardcoded version strings (1.1.0/110 duplicated in Settings too)
  and had no Telegram integration. Now version comes from `PackageManager`.
- Permissions already declared: INTERNET, ACCESS_NETWORK_STATE,
  ACCESS_WIFI_STATE, FOREGROUND_SERVICE(+SPECIAL_USE), POST_NOTIFICATIONS,
  RECEIVE_BOOT_COMPLETED, `<queries>` for package visibility. No location
  permission is requested; SSID reading therefore only works where Android
  exposes it (WifiInfo transport info, API 31+), which the UI states.

## What was implemented (by phase)

2. **Rename** — `app_name` → "Rivo VPN" (launcher + App Info read this), plus
   notifications, TUN session, Home/Settings/About headers, history export
   header, default `.rivo` export titles. Package/applicationId/icon untouched.
3. **Per-App VPN** — existing screen kept (real names/icons, search,
   checkboxes, Select all/Clear, persisted, applies on next TUN establishment;
   uninstalled selections are skipped safely by the service). Routing decision
   centralised in `PerAppRouting.resolve()` with ALL_APPS / SELECTED_ONLY /
   EXCLUDED semantics and the empty-include-list fallback (tunnel everything,
   loudly logged — never silently tunnel nothing).
4. **Kill Switch** — new `BLOCKED` status. When a LIVE session dies
   unexpectedly with the switch armed, `failAndStop` re-establishes a TUN
   with the same per-app routing but no relay: packets enter and are dropped,
   so tunnelled traffic cannot fall back to the open network. Explicit
   disconnect releases it; a returning network + auto-reconnect rebuilds the
   real tunnel; tapping the ring reconnects manually. HONESTY: this is an
   app-level blockade, not Android Always-on VPN lockdown mode — the Settings
   subtitle says so and points at the system setting. If the process itself
   is killed, Android removes the interface; no app can prevent that.
5. **Auto Connect** — rules: master toggle × {Wi-Fi, mobile}, plus selected
   SSIDs (standalone trigger). `AutoConnectManager` (default-network callback,
   process lifetime) + existing BootReceiver. Consent is checked via
   `VpnService.prepare()` and never forced; duplicates suppressed by status
   checks + 20 s debounce; failures logged, never hidden.
6. **Live Traffic Monitor** — existing real pipeline (relay counters →
   `VpnState` → Home tiles + graph) with the rate math fixed to millisecond
   precision (`SpeedMath.bytesPerSecond`, unit-tested incl. counter-reset
   and sub-second cases). Session vs history: tiles/counters reset per
   session; history entries recorded per session in History. Unavailable
   values render as "—"/"Resolving…", never invented.
7. **Config Tester** — Tools → Config Tester. All 11 stages execute real
   checks (lexical/JSON syntax → required fields → host format → engine
   cross-field validation → DNS → TCP reachability → engine init →
   engine handshake+auth session → tunnel/traffic stages). PASS only when
   executed; failure marks dependents NOT_TESTED; a live session makes
   network stages BLOCKED (never interrupted); tunnel/traffic stages can
   PASS only from live-session evidence. Errors pass through `Redactor`.
8. **Auto Best Config** — Configs (sparkle button). Filters via the tester's
   local stages + bundled-engine + expiry checks, then ranks survivors by
   real median-of-3 TCP latency; reasons shown per config; 10-minute cache
   (labelled when used); "Connect best" still respects VPN consent; manual
   selection is untouched. None-passing is reported, never papered over.
9. **Smart Split Tunneling** — dedicated screen over the SAME preferences +
   `PerAppRouting` (mode radio group, effective through-VPN/bypass summary,
   app picker shortcut). No second routing system exists.
10. **Premium About** — White+Purple glass cards; version strictly from
    installed package metadata; developer, description, real protocol/engine
    lists (bundled vs validation-only), open-source licenses of actual
    dependencies, security model. Privacy Policy / Terms open local factual
    summaries and state that no hosted document exists yet — no URL invented.
11. **Telegram** — two distinct labelled buttons: "Telegram Channel" and
    "Contact Developer" (destinations pinned in `AboutInfo`, unit-tested;
    raw URLs never displayed). Opens the Telegram app when installed, else
    the browser, else copies the link with a toast.
12. **Navigation** — About stays in Settings; Per-App + Smart Split in
    Settings → Connection; Config Tester in Tools; Auto Best in Configs.
    Existing Home/Configs/Tools/Settings structure preserved.
13. **Permissions/compat** — no new permissions needed (network-state and
    Wi-Fi-state were already declared); POST_NOTIFICATIONS requested only at
    connect time (existing behaviour); package visibility via existing
    `<queries>`; Always-on/lockdown availability is a user-controlled system
    setting and is described as such.
14. **Tests** — 77 → **108 unit tests** (13 files), all passing in CI, none
    disabled: `PerAppRoutingTest` (6), `SpeedMathTest` (5),
    `KillSwitchAndAutoConnectTest` (8), `BestConfigAndTesterTest` (8),
    `AboutInfoTest` (4, incl. pinning `app_name` = "Rivo VPN" and both
    Telegram destinations). UI/instrumented tests: NOT RUN (no device/emulator).
15. **Bug-fix loop** — CI 44660983286 failed compile (2 errors: Toast constant,
    ActionButton lambda binding) → fixed in `766fc0c` → CI 44661315393 PASS.
    No failing test was disabled; no check was weakened.
16. **APK** — CI release artifact `rivo-vpn-release-766fc0c…` (73,768,677 B)
    and debug (80,854,713 B), version 1.1.0 (110), label "Rivo VPN",
    **unsigned** (no signing secrets exist in this repo — unchanged policy).
    Install/launch: **BLOCKED** — no Android device or emulator exists in
    this environment, so no install, launch, VPN-consent, or tunnel test on
    hardware has happened. Nothing below claims otherwise.

## Phase 17 — Status table

| Feature | Implemented | Result |
|---|---|---|
| App Name "Rivo VPN" | Yes | PASS (resource-pinned by unit test; CI build green) |
| Per-App VPN | Yes (central `PerAppRouting`) | PASS (unit tests; device apply NOT TESTED) |
| Kill Switch | Yes (app-level blockade) | PASS (policy unit tests; on-device blockade NOT TESTED; not OS lockdown) |
| Auto Connect | Yes (Wi-Fi/mobile/SSID rules) | PASS (rule unit tests; background triggering NOT TESTED on device) |
| Live Traffic | Yes (real counters, fixed math) | PASS (math unit tests; live tunnel values NOT TESTED on device) |
| Config Tester | Yes (11 real stages) | PASS (local-stage + verdict unit tests; network stages need a real server/device) |
| Auto Best Config | Yes (validation + real probes) | PASS (ranking/filter unit tests; probes need network/device) |
| Smart Split Tunneling | Yes (shared routing) | PASS (same resolver tests) |
| Premium About | Yes | PASS (data unit tests; renders real version) |
| Telegram Channel | Yes (label → t.me/ItsRivo) | PASS (mapping unit test; tap-through NOT TESTED on device) |
| Contact Developer | Yes (label → t.me/RivoDev) | PASS (mapping unit test; tap-through NOT TESTED on device) |
| APK Build | Yes (CI debug + release) | PASS — run 44661315393, artifacts recorded above; release unsigned |
| APK Installation | No device available | BLOCKED — no device/emulator in this environment |

Protocol verification levels are unchanged from the merged protocol pass:
SOCKS5/SOCKS4/HTTP engines remain ENGINE VERIFIED (loopback wire tests);
nothing is FULLY VERIFIED; the SOCKS5 remote-server test remains BLOCKED
(credentials never supplied).
