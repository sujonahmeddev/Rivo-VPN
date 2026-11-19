# Device Access Tokens

RIVO's Device Access Token lets a sender produce **one `.rivo` file that only specific
devices can open** — with no account system, no server and no pairing ceremony. This
document is the normative description plus the honest limitations.

## 1. Token derivation (normative)

```
seed     = Settings.Secure.ANDROID_ID of this app, for this Android user/profile/device
key      = "RivoVPN::DeviceAccessToken::v1::" + seed          (UTF-8)
digest   = HMAC-SHA256(key, "RIVO-ACCESS-TOKEN")
token    = "RIVO1-" + hexUpper(digest[0..16)) grouped into 8 × 4 hex chars, joined by "-"
```

Example shape: `RIVO1-9F2A-61BC-04D7-E118-7A30-05F9-C241-88B0`

Properties:

- **Deterministic** — the same seed always yields the same token, so it survives an
  uninstall/reinstall on the same device+user while `ANDROID_ID` is stable.
- **App-specific** — different apps on the same device derive different tokens (Google
  scopes `ANDROID_ID` per signing key on modern Android).
- **Offline** — no network call is involved in generating or checking a token.
- **Not an identity** — `ANDROID_ID` resets on factory reset and may differ per work
  profile / multiple users on the same device.

Normalization rules for user input: trim, uppercase, strip spaces, must match
`^RIVO1(-[0-9A-F]{4}){8}$`.

A truncated SHA-256 fingerprint (`DeviceTokenCodec.fingerprint`) may be shown in the UI
for identification; the raw token is only shown on the Device Access screen and is never
written to logs.

## 2. Recipient-restricted export

1. Sender opens **Export**, optionally selects configurations, and pastes one or more
   recipient tokens (`RIVO1-…`).
2. The writer wraps the per-file content key once per recipient:
   - entry id = `SHA-256("RIVO-RECIPIENT:" + token)[0..8)`
   - wrap key = PBKDF2-HMAC-SHA256(token, per-file salt, 120 000)
3. If a password is *also* set, a password entry is added alongside the recipient
   entries. Each entry wraps the **same content key independently** (OpenPGP/age-style
   recipients): knowing the password is sufficient, and being a recipient is sufficient.
   The two are alternatives, not factors.
4. Recipients are stored only as KDF inputs — the token itself never appears in the file.

## 3. Recipient-restricted import

The reader, in order:

1. Checks expiry (before decryption).
2. Looks up an entry whose id matches `SHA-256("RIVO-RECIPIENT:" + thisDeviceToken)[0..8)`.
3. If found → unwrap the content key with PBKDF2(thisDeviceToken) and decrypt.
4. If this device is not a recipient but a password entry exists → the file requires the
   password: `PasswordRequired` / `BadPassword` semantics apply.
5. If no entry matches and no password/open entry exists → **AccessDenied** with the
   standard message:

   > Access Denied — This RIVO file is not authorized for this device.

6. Payload GCM tag verification happens on the unwrapped content key regardless; a
   corrupted or tampered file fails with `Tampered`.

## 4. Honest limitations (read this before trusting the feature)

This is a **client-side authorization model**, not DRM and not an ACL:

1. **The whole check runs on the device.** Anyone who can run a modified RIVO (or a
   re-implementation of this spec) can try every token offline. The file format is
   documented on purpose: secrecy comes from the password, not from hiding the algorithm.
2. **Tokens are low entropy in practice.** `ANDROID_ID` is a random 64-bit per-install
   value; an attacker who guesses neither the token nor the password cannot open the file,
   but a *leaked* `ANDROID_ID` (rooted device, malicious app with appropriate permissions
   on very old Android, MDM dumps) compromises that device's token permanently.
3. **No revocation.** Once a file is released, you cannot revoke a recipient short of
   changing nothing — request a re-issued file from the sender instead.
4. **Expiry is advisory.** Enforced at import time by honest readers only.
5. **Stability depends on the platform.** Factory reset, work-profile changes and some
   OEM behaviors change `ANDROID_ID`, making old recipient files unreadable on that device.
6. **Not hardware-backed.** The token is not sealed in the TEE/Keystore; it is derived
   from a documented formula so it can survive reinstalls.

What this *is* good for: practical "only these phones can import this backup" sharing,
incident scoping during support handoffs, and accidental-leak damage reduction (a finder of
your exported file cannot open it without the token).

What this is **not**: protection against a determined, capable attacker; a substitute for
end-to-end encrypted messaging; or a way to restrict what someone does with a file *after*
they open it (they can re-export the configurations freely).

## 5. What is intentionally absent

- No backend, no cloud key escrow, no account linking, no phone-home revocation list.
- No server-side verification. Ever. If a future backend is proposed, it must be an
  *optional* transport for file exchange, with the same client-side decryption — never a
  requirement to open RIVO files.
