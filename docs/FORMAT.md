# RIVO `.rivo` file format — v1 specification

This document is the normative description of the `.rivo` container. The reference
implementation is `app/src/main/java/app/rivo/vpn/core/fileformat/RivoContainer.kt`.

## 1. Overview

A `.rivo` file is a self-describing, encrypted binary container for VPN configurations.
It may hold one or many configurations, optional expiry, and an optional set of
authorized recipients (see [DEVICE_ACCESS_TOKEN.md](DEVICE_ACCESS_TOKEN.md)).

Properties:

- **Confidentiality** — AES-256-GCM with a random per-file content key and random nonces.
- **Integrity** — GCM authentication tags on every wrapped key and on the payload; the
  payload AAD binds it to the exact header bytes, so metadata edits are detected.
- **Key derivation** — PBKDF2-HMAC-SHA256, 120 000 iterations, per-file 32-byte random salt.
- **No plaintext secrets** — configurations (including passwords/private keys) exist only
  inside the encrypted payload. Header metadata is limited to non-secret fields.
- **Random nonces only** — no nonce reuse: every encryption uses a fresh `SecureRandom` 12-byte nonce.

## 2. File layout

All integers are **big-endian**. Offsets in bytes.

| Offset | Length | Field |
|---:|---:|---|
| 0 | 4 | Magic: ASCII `RIVO` (`0x52 0x49 0x56 0x4F`) |
| 4 | 1 | Format version: `0x01` |
| 5 | 1 | Flags: bit0 `FLAG_PASSWORD` (0x01), bit1 `FLAG_RECIPIENTS` (0x02), bit2 `FLAG_EXPIRY` (0x04) |
| 6 | 2 | Reserved / written as `0` |
| 8 | 4 | KDF iterations (big-endian uint32; `120000` = 0x0001D4C0) |
| 12 | 32 | File salt (random per file) |
| 44 | 4 | Metadata length `N` |
| 48 | N | Metadata JSON (UTF-8, **plaintext**, integrity-protected via payload AAD) |
| 48+N | 2 | Wrapped-key entry count `K` |
| … | K×variable | Wrapped-key entries (see §3) |
| after K entries | 12 | Payload nonce |
| … | 8 | Payload length `M` (ciphertext incl. 16-byte tag) |
| … | M | Payload ciphertext (AES-256-GCM) |

`HEADER_SIZE = 48` is the fixed prefix (4+1+1+2+4+32+4) before the variable sections. Implementations must
reject files whose total size exceeds 32 MiB.

## 3. Wrapped-key entries

Each entry stores the content key encrypted under a wrapping key derived from one of:

| Entry id | Wrapping key | Purpose |
|---|---|---|
| 8 × `0xFF` | PBKDF2(password, salt, iterations) | Password-protected file |

Each entry independently wraps the **same** per-file content key (OpenPGP/age-style
"recipients"). Any single entry that unwraps successfully is enough to open the file —
password and recipient mechanisms are alternatives, not factors that must both hold.
| first 8 bytes of `SHA-256("RIVO-RECIPIENT:" + normalizedToken)` | PBKDF2(token, salt, iterations) | Recipient-restricted device |
| 8 × `0x00` | `SHA-256("RIVO-OPEN:" + salt)` | Open (no password, no recipients) |

Entry layout:

| Length | Field |
|---:|---|
| 8 | Entry id |
| 12 | Wrap nonce |
| 2 | Wrapped key length `L` (48 for a 32-byte key + 16-byte tag) |
| L | Wrapped content key (AES-256-GCM, no AAD) |

## 4. Metadata JSON (plaintext)

```json
{
  "title": "my backup",
  "createdAt": 1737300000000,
  "expiresAt": 1737386400000,
  "configCount": 3,
  "collectionName": null,
  "appVersion": "1.0.0"
}
```

`expiresAt` is epoch milliseconds; `null`/absent = never expires. Expiry is enforced
**before decryption**; an expired file fails with `FileExpired` even with a valid password.

Metadata is integrity-protected: the payload decryption uses AAD = every byte from offset 0
up to (but excluding) the payload ciphertext — magic, version, flags, salt, metadata, KDF
parameters and all wrapped-key entries. Editing any of them fails the GCM tag check.

## 5. Payload JSON (encrypted)

```json
{
  "schema": "rivo/1",
  "createdAt": 1737300000000,
  "expiresAt": null,
  "title": "my backup",
  "configurations": [ VpnConfig, ... ]
}
```

`VpnConfig` serialization matches `core/model/VpnConfig.kt` (`@Serializable`).

## 6. Read algorithm (normative)

1. Reject if `size < HEADER_SIZE + …`, `size > 32 MiB`, or magic != `RIVO`.
2. If version != 1 → `UnsupportedVersion`.
3. If metadata parse fails or `expiresAt < now` → `InvalidFile` / `FileExpired` respectively.
4. Resolve the content key, in order:
   a. If an entry id matches `SHA-256("RIVO-RECIPIENT:" + thisDeviceToken)[:8]` → unwrap with PBKDF2(token).
   b. Else if a password entry (`0xFF…`) exists → require a password; unwrap with PBKDF2(password)
      (`PasswordRequired` / `BadPassword`).
   c. Else if an open entry (`0x00…`) exists → unwrap with `SHA-256("RIVO-OPEN:" + salt)`.
   d. Else if entries exist → `AccessDenied` (device not authorized).
5. Decrypt the payload with AAD = header bytes. Tag failure → `Tampered`.
6. Decode `RivoPayload`; reject empty configuration lists.
7. Apply duplicate detection (`DuplicateFinder.fingerprint`) against local storage.

## 7. Write algorithm (normative)

1. Generate 32-byte salt and 32-byte content key; random nonces for every cipher.
2. Serialize `RivoPayload`; encrypt with AAD = header prefix.
3. Wrap the content key once per authorization entry: password (if set), each recipient
   token, and always an open entry if no password and no recipients are set.
4. Serialize metadata with `configCount = configurations.size`.

## 8. Versioning & compatibility

- Readers must reject any `version != 1` with `UnsupportedVersion` — never guess.
- Unknown metadata keys are ignored by this reader (forward-compatible within v1).
- Writers must not change the meaning of existing fields; additive changes only.

## 9. Threat model & limitations

- **Offline format.** There is no revocation list, no timestamping authority, no server.
  Expiry is a courtesy check performed by the reader at import time and can be bypassed by
  a modified client. Do not use `.rivo` expiry as a licensing mechanism.
- **Recipient restriction is not DRM.** See [DEVICE_ACCESS_TOKEN.md](DEVICE_ACCESS_TOKEN.md).
- **Metadata is visible.** Anyone holding the file sees title, config count, dates and
  collection name (never hosts, credentials or payloads).
- **Brute force.** A password-wrapped file is only as strong as its password. Use ≥ 12
  characters for high-value exports; recipients are bound to the token, not to a password.
