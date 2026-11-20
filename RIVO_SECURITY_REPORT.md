# RIVO VPN — Security Review (spec §13)

Last updated: 2026-11-19 · Method: source audit. No dynamic security testing
(no device, no network targets) was performed.

## Findings
| Area | Result | Notes |
|---|---|---|
| Credential storage | PASS (design+unit) | Passwords/keys AES-256-GCM encrypted at rest (`CredentialCipher`, device-seeded); tamper/wrong-device rejection unit-tested |
| `.rivo` encryption | PASS (unit) | AES-256-GCM, PBKDF2-HMAC-SHA256 120k + per-file salt, unique nonces, AAD-bound header, wrong-password & corruption detection tested (22 tests) |
| Hardcoded secrets | PASS | None found; SOCKS5 reference credentials never entered source, tests or reports |
| Log safety | PASS (design) | `Redactor` masks password/token/private-key material; engine logs pass through it |
| TLS verification | PASS with documented opt-out | System CA + endpoint identification by default app-wide (`network_security_config`: cleartext off, system anchors only). Per-config `allowInsecure=true` disables verification **only** for SSH+TLS/WS, is explicit user opt-in and WARN-logged |
| SSH host keys | WARNING (documented) | Unpinned keys are accepted on first use with a WARN log; pinning via `hostKeyFingerprint` (SHA-256) rejects mismatches. Surfaced in docs/UI copy |
| Exported components | PASS | VPN service `exported=false` + `BIND_VPN_SERVICE`; BootReceiver guarded by `RECEIVE_BOOT_COMPLETED`; MainActivity exported (launcher + `.rivo`/share intents — intended) |
| Backup leakage | PASS | `backup_rules.xml` excludes the credential database and DataStore from cloud backup |
| Import safety | PASS (design) | `.rivo` size cap (32 MiB), AEAD integrity before parse, malformed share links rejected with errors, no silent data discard |
| Release signing | BLOCKED | No signing secrets configured → release APK unsigned; BUILD SUCCESSFUL at best, never "VERIFIED RELEASE" |
| Dependency risk | NOT TESTED | JSch 0.1.55 is old (2018) — functional, BSD-licensed, but unmaintained; recorded as accepted risk in `docs/ENGINES.md`. No automated vuln scan exists in CI |
| Token/device binding claims | PASS (honesty) | Recipient restriction documented as offline practical restriction, explicitly not DRM/unbreakable binding |

## Rules enforced
No TLS verification was weakened globally to make anything "work"; the one
opt-out is per-config, explicit and logged. No secret has been printed in any
report (credentials for the SOCKS5 reference scenario were never supplied and
never invented).
