# Rivo VPN — Release APKs

This repository is the standalone download home for Rivo VPN. Downloadable APKs are copied into these GitHub Releases; this repository does not build the app or automatically sync with the app project.

## 📥 Latest release: v1.1.21

Open **Releases → Rivo VPN v1.1.21** and choose the file for your device:

| Device | APK |
|---|---|
| Most modern Android phones (64-bit ARM) | `RivoVPN-v1.1.21-NEW-PHONES-arm64.apk` |
| Older 32-bit ARM phones | `RivoVPN-v1.1.21-OLD-PHONES-arm32.apk` |
| Unsure — universal ARM phone build | `RivoVPN-v1.1.21-ALL-PHONES-universal.apk` |
| 64-bit PC emulator / x86_64 tablet | `RivoVPN-v1.1.21-PC-EMULATOR-x86_64.apk` |
| Older 32-bit x86 emulator | `RivoVPN-v1.1.21-PC-EMULATOR-x86.apk` |

Each APK has a matching `.sha256` file. The import action verified the published checksum before transfer and generated a checksum for the renamed copy. No APK was rebuilt in this repository.

## 📱 Find your phone model

- **Model list:** [DEVICE_MODELS.md](DEVICE_MODELS.md) — searchable by model name (Ctrl+F).
- **How to choose:** [DEVICE_GUIDE.md](DEVICE_GUIDE.md) — CPU/ABI checks, fallback advice, and a copyable prompt for asking an AI.
- If you cannot determine the ABI, choose the **universal** ARM APK. Do not use x86 APKs on phones; those are for emulators/tablets.

## Releases available here

Stable APK copies are available for **v1.1.5–v1.1.13**, **v1.1.15–v1.1.18**, **v1.1.20**, and **v1.1.21**, plus the earlier universal v1.1.4 release. Every imported multi-ABI release has five APKs and five matching checksums.

- **v1.1.14 is intentionally not mirrored:** its publisher marked it as a broken pre-release.
- **v1.1.19 was not published** in the release source when this transfer was made.

## Included protocols

DNSTT + SSH · SSH · VLESS (+Reality) · VMess · Trojan · Shadowsocks / ShadowsocksR / Shadowsocks 2022 · Hysteria2 · TUIC · WireGuard · Proxy (SOCKS/HTTP) · RAW config (JSON)

## Standalone copies

The APKs and checksum files are stored as assets in this repository's Releases. Once downloaded, they do not need the app project or any other repository to install. There is no active workflow here that fetches from or depends on another repository. Future releases are not synchronized automatically.
