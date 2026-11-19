# RIVO VPN — UI Functional Audit (spec §14)

Last updated: 2026-11-19 · Method: source-level audit of every screen's
handlers against real implementations. **No runtime/instrumentation UI test
has ever been executed in this project** (no emulator/device) — every row is
therefore "implemented & wired (source-verified)", runtime result NOT TESTED.

| Screen | Interactive elements | Wiring (source-verified) | Runtime |
|---|---|---|---|
| Home | Glowing-ring connect button, config picker, stats (speed/IP/ping/duration) | Connect → VPN permission flow → `RivoVpnService`; stats from relay counters / real TCP latency; unavailable shown as such | NOT TESTED |
| Configs | List, search, select, edit, delete, duplicate-check, "engine not bundled" badge | Room-backed CRUD; badge from `Protocol.engineBundled` | NOT TESTED |
| FAB (+) sheet | Import, Export, Custom, QR Code, New Collection, Clipboard | Import sheet (file/link/clipboard), Export → `.rivo`, Custom form, QR scan/generate (zxing), collection create | NOT TESTED |
| Custom config | Per-protocol forms, inline validation errors, Save blocked until valid | Real engine `validateConfiguration` on save | NOT TESTED |
| DNSTT + SSH form | Remarks, DNS Address (help dialog, default 8.8.8.8), Nameserver, Public Key, Username, Password (show/hide), Advanced (port/transport/DoH URL/host-key/keep-alive/timeout/key), Cancel/Save | Matches spec §6 field-for-field; validation errors listed, save disabled while invalid | NOT TESTED |
| QR | Scan (image-based decode), generate/share config QR | `RivoQrCodec` + zxing core | NOT TESTED |
| Tools | Diagnostics, ping/DNS/TLS/traceroute tools, config validator, JSON validator, speed/IP tools | All perform real network operations (`net/tools`); results show failures honestly | NOT TESTED |
| Settings | DNS, MTU, timeouts, auto-reconnect, per-app routing (mode + app picker w/ icons/search), notifications, backup/restore | DataStore-persisted; per-app applied at TUN establish (reconnect applies) | NOT TESTED |
| Subscriptions | Add/refresh/delete, auto-update interval | WorkManager 6 h refresh + manual refresh; additive dedup merge | NOT TESTED |
| History / Logs / About / Device access | Session history, redacted app log viewer, engine provenance + licenses, access-token screen | Real repository data; log redaction via `Redactor` | NOT TESTED |

Known UI honesty rules in force: no fake statuses/stats; not-bundled engines
are badged; every button in the shipped UI has a handler (dead buttons were a
standing acceptance criterion in earlier passes). Automated Compose UI tests:
**none exist** — recorded as a gap, not disguised.
