# Rivo VPN

A **DNSTT + SSH only** VPN client for Android — built with Jetpack Compose, with a
**real engine** and a fully documented, encrypted `.rivo` configuration format.

- Light, white/purple glassmorphism design — no dark theme.
- Package `app.rivo.vpn` · minSdk 24 (Android 7.0+) · targetSdk 34
- Kotlin + Coroutines + Flow · Room · DataStore · Navigation Compose
- License: Apache-2.0

> **Status (honest):** the app builds via GitHub Actions (see
> `.github/workflows/android-build.yml`); unit tests and Android lint gate every push.
> The only protocol is **DNSTT + SSH**: a source-built dnstt client (pinned commit,
> compiled in CI) carries a real JSch SSH session through a DNS tunnel, and the
> Android `VpnService` TUN forwards traffic through it. Every other protocol
> (VMess, VLESS, Trojan, Shadowsocks, WireGuard, OpenVPN, proxies, standalone SSH…)
> was **permanently removed** — engines, parsers, UI and build pipeline.
> On-device tunnel verification has not been performed (no device/emulator in the
> development environment); nothing here claims otherwise.

---

## Features

### Connect
- One-tap connect with a glowing purple ring; animated states (idle / connecting /
  connected / blocked / error)
- Live down/up speed from real tunnel counters, traffic graph, session duration, ping
- Android `VpnService` with per-app routing (All apps / Selected only / Excluded —
  one shared implementation behind Per-App VPN and Smart Split Tunneling),
  **kill switch** (app-level blocking interface when the tunnel dies unexpectedly;
  not Android's OS lockdown mode — see Settings for the distinction),
  auto-connect rules (Wi-Fi / mobile data / selected SSIDs), auto-reconnect on
  network change, DNS override, MTU

### Configuration manager (DNSTT + SSH)
- Create via the DNSTT + SSH form (DNS resolver, nameserver domain, dnstt public
  key, SSH credentials/key, transport udp/DoT/DoH)
- Search, sort, favorites, collections, multi-select, bulk delete/export,
  rename/duplicate/favorite
- **Config Tester** (Tools): 11 real diagnostic stages — a stage passes only if it
  actually executed
- **Auto Best Config**: validation filter + real measured latency probes, explained
  ranking, 10-minute labelled cache; manual selection always available

### `.rivo` files (universal, encrypted)
- Single or multi configuration, metadata, format versioning
- AES-256-GCM with random nonces; PBKDF2-HMAC-SHA256 (120 000 iterations) key
  derivation for password files
- Per-file content key wrapped separately for a password and/or per recipient;
  duplicate detection, expiry, recipient restriction (Device Access Tokens)
- Documented binary format: [docs/FORMAT.md](docs/FORMAT.md)
- Import: file manager (SAF), multi-file, VIEW/SEND intents · Export: selected /
  all / collection with expiry, password, recipient options

### Device Access Tokens
- Offline-only, app-specific token derived from `ANDROID_ID` (HMAC-SHA-256)
- Recipient-restricted export: opening elsewhere is denied with
  **“Access Denied — This .rivo file is not authorized for this device.”**
- Full contract and limitations: [docs/DEVICE_ACCESS_TOKEN.md](docs/DEVICE_ACCESS_TOKEN.md)

### Tools — real operations, no fake results
IP Lookup · Ping (TCP RTT, loss, jitter) · Speed Test · Host Checker ·
DNS Lookup (raw RFC 1035 codec) · Port Checker · TLS Checker · Traceroute ·
Network Information · Connection Diagnostics · Config Tester ·
Auto Best Config (in Configs) · JSON Validator.

### Settings
General (language, animations, haptics) · Connection (auto-connect rules,
kill switch, per-app routing, Smart Split Tunneling, DNS, MTU, timeout) ·
Config management · Backup & Restore (.rivo) · Access Token Manager ·
Security · Notifications · Privacy (clear history/logs) · **About** (real version
from package metadata, licenses, Telegram channel / developer contact).

---

## Build & run

### Requirements
- JDK 17 · Android SDK 34 · Go toolchain (CI compiles the dnstt client from
  pinned source; local builds without `app/src/main/jniLibs` report the engine
  unavailable honestly instead of faking it)
- Network access to Google Maven + Maven Central for Gradle dependencies

```bash
./gradlew :app:assembleDebug     # debug APK
./gradlew :app:testDebugUnitTest # unit tests
./gradlew :app:lintDebug         # Android lint (0 errors required)
./gradlew :app:assembleRelease   # release APK — R8-minified; unsigned unless signing secrets are set
```

## GitHub Actions

`.github/workflows/android-build.yml` runs on every push, PRs to `main`, and
manual dispatch: JDK/SDK setup → build dnstt from pinned source → unit tests →
lint → debug APK → release APK (R8) → artifacts `rivo-vpn-debug-<sha>` /
`rivo-vpn-release-<sha>` (retain 14/30 days). Release signing uses GitHub
Secrets only (`RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`,
`RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`); absent secrets → unsigned APK.

Versioning: `VERSION_NAME` / `VERSION_CODE` env vars override the defaults
(`1.1.0` / `110`).

## The engine

| Protocol | Status | How |
|---|---|---|
| DNSTT + SSH | **The only protocol** | dnstt client (source-built in CI from the pinned public-domain source) opens a DNS tunnel to the server's nameserver; a JSch SSH session (password or PEM private key, optional `hostKeyFingerprint` pinning) rides through it; per-flow direct-tcpip channels carry traffic. Details: [docs/ENGINES.md](docs/ENGINES.md) |

Configurations in old databases or `.rivo` files that name a removed protocol
are filtered out on load — never silently relabelled as DNSTT.

## Documentation

- [docs/ENGINES.md](docs/ENGINES.md) — the DNSTT + SSH engine, validation contract
- [docs/FORMAT.md](docs/FORMAT.md) — `.rivo` binary format v1 specification
- [docs/DEVICE_ACCESS_TOKEN.md](docs/DEVICE_ACCESS_TOKEN.md) — token derivation & limits
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — package layout and data flow
- [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) — dependency licenses
- `RIVO_*.md` (repo root) — session-by-session engineering/audit reports

## Security & privacy

- Configurations encrypted at rest (`CredentialCipher`: AES-256-GCM)
- `.rivo` files never store plaintext credentials; logs redact secrets (Redactor)
- No analytics, no accounts, no cloud — network calls only for features you invoke
- The kill switch is app-level; for OS-level lockdown enable Android's
  “Always-on VPN → Block connections without VPN” for Rivo VPN in system settings

## Known limitations (honest list)

1. DNSTT + SSH is the only protocol — by design; there is no fallback protocol.
2. No on-device verification has been performed yet (builds + unit tests + lint
   only); tunnel behaviour on real hardware is unproven until a device pass.
3. Traceroute depends on the platform `ping` binary; ICMP filtering shows as
   timeouts — reported honestly, never guessed.
4. The Device Access Token scheme is client-side and reverse-engineerable; a
   convenience for casual sharing control, not a security boundary.
5. Release APKs are unsigned unless signing secrets are configured.

## Contributing

Issues and PRs welcome. Please keep the honesty contract: never stub a feature
to look complete — a disabled-but-explained control beats a fake success toast.
