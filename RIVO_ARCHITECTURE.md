# RIVO VPN — Architecture (summary)

Last updated: 2026-11-19 · Full detail: `docs/ARCHITECTURE.md`, `docs/FORMAT.md`, `docs/ENGINES.md`

- **UI:** Jetpack Compose, light theme only (white + purple, glassmorphism
  cards, glowing-ring connect button), bottom nav Home / Configs / central
  FAB (+) / Tools / Settings. FAB sheet: Import, Export, Custom, QR Code,
  New Collection, Clipboard — each wired to its real flow (file/QR/clipboard
  import, `.rivo` export, custom config form, collection creation).
- **State/persistence:** Room (configs, collections, subscriptions, history),
  DataStore preferences (settings incl. per-app routing), credentials
  AES-GCM-encrypted at rest (`CredentialCipher`, device-seeded key).
- **VPN core:** `RivoVpnService` (VpnService, specialUse FGS) — establishes
  TUN **before** engine connect (BUG-001 fix), owns the 6-state lifecycle
  (DISCONNECTED/CONNECTING/CONNECTED/RECONNECTING/DISCONNECTING/FAILED),
  notification sync, network callback with bounded auto-reconnect (3 tries),
  per-app include/exclude at TUN build, stats ticker from real relay counters.
- **Data path:** TUN → `RivoTunRelay` (userspace IPv4/TCP termination,
  per-flow `engine.openStream`, DNS via protected `DnsRelay`, AAAA NODATA) →
  engine (Xray local SOCKS / SSH direct-tcpip / proxy CONNECT / DNSTT→SSH).
  Statistics are relay byte/packet counters only — nothing is synthesized;
  public IP/ping show "unavailable" until really measured.
- **Containers:** `.rivo` RIVO-1 format — AES-256-GCM, PBKDF2-HMAC-SHA256
  (120k iterations, per-file salt), wrapped content keys (password and/or
  recipient-token entries), header bound as GCM AAD, versioned, 32 MiB cap.
  Recipient restriction is an offline check, honestly documented as a
  practical restriction, not DRM (`docs/DEVICE_ACCESS_TOKEN.md`).
- **Background:** WorkManager unique periodic subscription refresh (6 h,
  connected-network constraint, KEEP policy); failures are logged, never
  destructive (additive, deduplicated merges only).
- **Platform:** minSdk 24, target/compileSdk 34, JDK 17, Kotlin/Compose.
