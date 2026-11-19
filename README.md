# RIVO VPN

Fast, private, encrypted tunnels for Android — built with Jetpack Compose, with **real
engines only** and a fully documented, encrypted `.rivo` configuration format.

- Light, white/purple iOS-glassmorphism design — no dark theme, ever.
- Package `app.rivo.vpn` · minSdk 24 (Android 7.0+) · targetSdk 34
- Kotlin + Coroutines + Flow · Room · DataStore · Navigation Compose
- License: Apache-2.0

> **Status (honest):** the app builds via GitHub Actions (see `.github/workflows/android-build.yml`).
> SSH (JSch) and HTTP/SOCKS proxies carry real traffic today. VMess/VLESS/Trojan/
> Shadowsocks/ShadowsocksR/WireGuard/OpenVPN/SlowDNS/DNSTT are fully managed
> (create/import/export/QR) but their tunnel engines are **not bundled** in this build and
> fail with an explicit, actionable error — never a simulated connection. See
> [docs/ENGINES.md](docs/ENGINES.md).

---

## Screenshots

The UI is the RIVO identity: light background `#F8F7FC`, primary purple `#7950E8`,
cards `#FFFFFF`, soft purple `#EEE8FF`, status green `#16A36A` / red `#E5485D` / amber `#E8A33A`.

## Features

### Connect
- One-tap connect with a glowing purple ring; animated states (idle / connecting / connected / error)
- Live down/up speed, 60-second traffic graph, session duration, live ping (SSH servers)
- Android `VpnService` with a per-app VPN + bypass option (split tunnel), DNS override, MTU, reconnect on network change
- Selected configuration, public IP (via ipify, only when you ask), recent history

### Configuration manager
- All 13 protocol categories: SSH, SSL/TLS, SlowDNS, DNSTT, VMess, VLESS, Trojan,
  Shadowsocks, ShadowsocksR, WireGuard, OpenVPN, HTTP Proxy, SOCKS Proxy
- Search, sort, favorites, collections, multi-select, bulk delete/export, rename/duplicate/favorite
- Engine-bundled badge per configuration; connection test for bundled engines

### `.rivo` files (universal, encrypted)
- Single or multi configuration, metadata, format versioning
- AES-256-GCM with random nonces; PBKDF2-HMAC-SHA256 (120 000 iterations) key derivation for password files
- Per-file content key wrapped separately for a password and/or per recipient; GCM auth tag as integrity
- Duplicate detection, expiry, optional password, recipient restriction (Device Access Tokens)
- Documented binary format: [docs/FORMAT.md](docs/FORMAT.md)
- Import: file manager (SAF), multi-file, VIEW/SEND intents, QR image, clipboard (share links, wg-quick), URL via intent
- Export: selected / all / collection; expiry, password, recipient options

### Device Access Tokens
- Offline-only, app-specific token derived from `ANDROID_ID` (HMAC-SHA-256, deterministic, stable across reinstall on the same device+user)
- Recipient-restricted export: one file, many recipients, optional expiry; opening elsewhere is denied with
  **“Access Denied — This RIVO file is not authorized for this device.”**
- Full contract and limitations (client-side model, reverse-engineerability): [docs/DEVICE_ACCESS_TOKEN.md](docs/DEVICE_ACCESS_TOKEN.md)

### Tools — real operations, no fake results
IP Lookup (public IP + geo) · Ping (TCP RTT, loss, jitter) · Speed Test (Cloudflare endpoints) ·
Host Checker · DNS Lookup (raw RFC 1035 codec) · Port Checker · TLS Checker (chain + expiry) ·
Traceroute (system ping, TTL ladder) · Network Information · Connection Diagnostics.

### Settings
General (language, animations, haptics) · Connection (auto-connect/reconnect, DNS, MTU, timeout) ·
Files (export defaults) · Device Access (token) · Notifications · Privacy (local data, clear history/logs) · About.

---

## Build & run

### Requirements
- JDK 17 (Temurin recommended)
- Android SDK 34 (`platforms;android-34`, `build-tools;34.0.0`) — **no Android Studio required**
- Network access to Google Maven + Maven Central when Gradle downloads dependencies

### Local build
```bash
./gradlew :app:assembleDebug     # debug APK → app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest # unit tests
./gradlew :app:assembleRelease   # release APK (unsigned unless signing secrets are set)
```

### First-time setup on a fresh machine
```bash
git clone https://github.com/sujonahmeddev/Rivo-VPN.git
cd Rivo-VPN
chmod +x gradlew
./gradlew :app:assembleDebug
```

## GitHub Actions

`.github/workflows/android-build.yml` runs on every push (incl. `arena/**` branches), on PRs
to `main`, and via manual dispatch (`workflow_dispatch`). It:

1. Sets up JDK 17 + Android SDK 34 and restores a Gradle cache
2. Runs unit tests (`testDebugUnitTest`)
3. Builds **debug APK** → uploaded as the `rivo-vpn-debug-<sha>` artifact
4. Builds **release APK** → uploaded as the `rivo-vpn-release-<sha>` artifact
5. Optionally publishes a GitHub Release with the APK when the ref is a `v*` tag

No secrets are required for the debug build or tests.

## Download the APK

1. Open the repository's **Actions** tab → latest green run of *Android Build*
2. Scroll to **Artifacts** → download `rivo-vpn-debug-<sha>`
3. Unzip, install the APK (enable "Install unknown apps" for your file manager if asked)

## Release signing (optional)

Release builds are wired to **GitHub Secrets only** — never hardcoded:

| Secret | Meaning |
|---|---|
| `RELEASE_KEYSTORE_BASE64` | `base64 -w0 release.keystore` |
| `RELEASE_KEYSTORE_PASSWORD` | keystore password |
| `RELEASE_KEY_ALIAS` | key alias |
| `RELEASE_KEY_PASSWORD` | key password |

The workflow decodes the keystore in a throwaway step and passes the secrets to Gradle as
environment variables. If `RELEASE_KEYSTORE_BASE64` is absent, the release APK is built
**unsigned** (installable with `adb install -r` after signing yourself, or via debug builds).

```bash
keytool -genkeypair -v -keystore release.keystore -alias rivo -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 release.keystore   # paste this as RELEASE_KEYSTORE_BASE64
```

Versioning: `VERSION_NAME` / `VERSION_CODE` env vars override `versionName`/`versionCode`
(default `1.0.0` / `100`).

## Configuring real engines

| Protocol | Status | How |
|---|---|---|
| SSH | **Works out of the box** | Engine: JSch (pure Java). Password or private key PEM. Optional pinned host key (`hostKeyFingerprint`). |
| HTTP Proxy | **Works** | Built-in HTTP CONNECT (Basic auth when username/password set), optional upstream SOCKS5 chain. |
| SOCKS Proxy | **Works** | Built-in SOCKS5 (RFC 1929 auth) and SOCKS4/4a path; optional upstream SOCKS5 chain. |
| SSL/TLS | Not bundled | See [docs/ENGINES.md](docs/ENGINES.md#ssl-tls) |
| VMess / VLESS / Trojan / Shadowsocks / ShadowsocksR | Not bundled | Build with Xray-core — [docs/ENGINES.md](docs/ENGINES.md#xray-core) |
| WireGuard | Not bundled | Build with wireguard-go — [docs/ENGINES.md](docs/ENGINES.md#wireguard) |
| OpenVPN | Not bundled | Build with the OpenVPN engine — [docs/ENGINES.md](docs/ENGINES.md#openvpn) |
| SlowDNS / DNSTT | Not bundled | Build with dnstt — [docs/ENGINES.md](docs/ENGINES.md#dnstt) |

"Not bundled" protocol configurations are still fully created, validated, imported, exported,
shared (QR / share links) — and fail fast with a clear error if you try to connect.

## Documentation

- [docs/ENGINES.md](docs/ENGINES.md) — engine status, validation contracts, how to bundle native cores
- [docs/FORMAT.md](docs/FORMAT.md) — `.rivo` binary format v1 specification (magic, KDF, nonces, AAD, tags)
- [docs/DEVICE_ACCESS_TOKEN.md](docs/DEVICE_ACCESS_TOKEN.md) — token derivation, recipient export/import, honest limitations
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — module/package layout and data flow
- [FILE_MANIFEST.md](FILE_MANIFEST.md) — complete list of files in this repository
- [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) — dependency licenses

## Security & privacy

- Configurations are encrypted at rest (`CredentialCipher`: AES-256-GCM, PBKDF2-derived device key)
- `.rivo` files never store plaintext credentials — payload is AES-256-GCM; password is never logged
- Logs redact secrets (`Redactor`) — hostnames, usernames and UUID-like strings are masked
- No analytics, no accounts, no cloud — the only network calls are the ones a feature you
  invoke needs (e.g. Ping, public-IP lookup)
- VPN traffic is routed through `VpnService` + a user-space TCP/DNS relay; nothing is
  proxied through third parties
- ANDROID_ID is used only as a per-device token seed (documented, offline) — see the
  Device Access doc for its limits

## Known limitations (honest list)

1. Only SSH, HTTP CONNECT and SOCKS4/5 proxy engines are bundled; other protocol families
   are managed configurations, not working tunnels, in this build.
2. The SSH engine does not support TLS-wrapped SSH out of the box (use an SSH server with
   direct TCP or terminate TLS elsewhere).
3. Traceroute depends on the platform `ping` binary (toybox) for TTL expiry; some carriers
   filter ICMP, in which case hops show as timeouts — reported honestly, never guessed.
4. Public-IP and speed-test results require outbound HTTPS access; in fully offline
   environments they report errors instead of fabricated numbers.
5. No Kill Switch is implemented — RIVO never claims one. When the tunnel drops, traffic
   falls back to the underlying network as usual for Android VPNs.
6. The Device Access Token scheme is client-side and reverse-engineerable; it is a
   convenience for casual sharing control, not a security boundary — see the token doc.
7. QR export embeds configuration data in a QR image (optionally including the password);
   anyone with the image can read it. Prefer file export with a password for secrets.

## Contributing

Issues and PRs welcome. Please keep the honesty contract: never stub a feature to look
complete — a disabled-but-explained control beats a fake success toast every time.
