# Fix Prompt — Export ও Import সম্পূর্ণ করা (Google AI Studio-র জন্য)

> **ব্যবহার:** নিচের পুরো prompt-টি (``` ব্লকের ভেতরের অংশ) copy করে Google
> AI Studio-র **সেই একই চ্যাটে** paste করুন যেখানে অ্যাপ বানানো হয়েছিল —
> যাতে AI আগের কোড ঠিক করে Export ও Import হুবহু আসল অ্যাপের মতো করে দেয়।
>
> **আসল অ্যাপে যা যা আছে (যাচাইকৃত):** Export-এ শিরোনাম, অন্তর্ভুক্ত config-এর
> তালিকা, password সুরক্ষা, নির্দিষ্ট ডিভাইসের জন্য recipient restriction,
> মেয়াদ (expiry), সিস্টেম Save-picker; Import-এ ফাইল picker/deep link/share —
> সব প্রবেশপথ, password dialog, Access Denied বার্তা, duplicate বাদ, ফলাফলের
> পূর্ণ বিবরণ; আর ফাইলের ভেতরে সত্যিকারের encrypted binary ফরম্যাট (RIVO-1)।
> AI-র বানানো সংস্করণে সাধারণত এগুলোর অনেকগুলোই থাকে না বা সরল করে ফেলা হয়।

---

```
The Rivo VPN app you built has INCOMPLETE Export and Import features. Replace
them completely with the exact implementation specified below. Do not change
any other screen. The .rivo files produced MUST be byte-compatible with this
specification, so a file exported by this app can be imported by the reference
app and vice versa. Use the exact English UI copy given. Nothing may be faked:
encryption, decryption, expiry and duplicate detection must really work.

====================================================================
PART A — EXPORT SCREEN (route export/{target})
====================================================================
A1. ENTRY POINTS & TARGETS. The screen receives a target string:
    "all" (every config), "ids:<comma-separated ids>" (a multi-selection),
    "collection:<collectionId>" (one collection). Entry points that navigate
    here: config card ⋮ menu → Export and the detail sheet Export button
    (single config), the multi-select bar's export icon, a collection card's
    export icon and Collection Detail's export icon, and Settings → "Export
    configuration backup (.rivo)" (target "all").
A2. ON OPEN (resolve the target ONCE): load all configs, compute:
    - config list + a resolved label: "All configurations (<N>)",
      "Selected configuration" (exactly 1 via ids:), "Selected configurations
      (<N>)", or "Collection “<name>” (<N>)" (curly quotes, real name).
    - default title: single config → that config's name; collection target →
      "collection backup"; otherwise → "Rivo backup".
    - initial password-protect switch = Settings value
      exportPasswordProtection (default false).
    - initial expiry = Settings value exportExpiryDays (default 0).
    While resolving show a small spinner + "Resolving selection…" and nothing
    else.
A3. LAYOUT (top bar: back arrow + "Export .rivo"; scrollable, 18dp padding):
    1. Intro text: "Everything is encrypted on-device (AES-256-GCM).
       Passwords never leave the device in plain text."
    2. Section "Included configurations": glass card with the resolved label
       (bold, PrimaryPurpleDark #5B32C9), then up to 8 rows "•  <config name>"
       (1 line, ellipsis) each with the "DNSTT + SSH" protocol badge; if more:
       "…and <N> more" (small grey). If the list is EMPTY: red text "Nothing
       to export — the selection resolved to zero configurations." and the
       rest of the form is NOT shown.
    3. Section "File title": single-line text field holding the default title.
       If the user empties it, exporting uses "Rivo export".
    4. Section "Protection": glass card, lock icon (purple), "Password
       protect" (SemiBold) + "Recipient devices with the password can open the
       file" (small grey) + Switch. When ON, a password field appears inside
       the card, label "Password (min 6 characters)", with inline error text.
    5. Section "Recipients (optional)": glass card with explanation "Restrict
       this file to specific devices. Paste a recipient's access token
       (RIVO1-…). No recipient selected = anyone with the file can open it."
       A row: token text field (label "RIVO1-XXXX-…"; input auto-converts to
       UPPERCASE as typed; inline error support) + a 48dp purple square "+"
       button (12dp corners, white Add icon).
       Add behaviour: normalize the token (trim, uppercase, collapse runs of
       [- or whitespace] into single "-", must match
       ^RIVO1(-[0-9A-F]{4}){8}$): valid → append to the recipient list and
       clear the field; invalid → error "Not a valid RIVO token (expected
       RIVO1-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX)"; already added →
       error "Recipient already added". Each added recipient shows as a row:
       fingerprint icon, token displayed truncated as first 14 chars + "…" +
       last 4 chars, and a red delete icon-button that removes it.
    6. Section "Expiry": filter chips in a row: "Never" (0), "7 days",
       "30 days", "90 days", "1 year" (365). Single selection.
    7. Big button: full width, 52dp high, PrimaryPurple #7950E8, 16dp corners,
       download icon + bold "Export .rivo". Tapping: if password-protect is
       ON and password length < 6 → set the password field error "Password
       must be at least 6 characters" and STOP (no picker). Otherwise launch
       the Android CreateDocument picker (mime "application/octet-stream")
       with a suggested file name: title trimmed (or "rivo-export" if empty),
       every run of characters outside [A-Za-z0-9._-] replaced by "-",
       lowercased, + ".rivo".
    8. After the user picks a location: button shows spinner + "Encrypting…"
       (disabled). Build the .rivo bytes (Part C) off the main thread and
       write them to the chosen URI via ContentResolver. On success show a
       green check + "Saved <fileName> (<size/1024 + 1> KB)" under the button
       and, when returning, a snackbar on the previous screen "Exported to
       <fileName>". On failure show "Export failed: <message>".
    9. If at least one recipient is set, under the button show an amber
       warning row (warning icon + text): "Only the selected devices will be
       able to decrypt this file. Keep a copy if you need it too — add your
       own token as a recipient as well."

====================================================================
PART B — IMPORT (one root-level dialog host above ALL screens)
====================================================================
B1. ENTRY POINTS (ALL of them must exist and behave identically):
    - Configs empty-state "Import .rivo" button and Settings → "Restore from
      backup (.rivo)": open the system document picker (multiple selection
      allowed). Each chosen file is queued; when more than one, show a
      snackbar "Importing <N> files…". Files are processed ONE AT A TIME in
      order via a queue (a global PendingImport bus).
    - Tapping a .rivo file in a file manager (ACTION_VIEW), sharing a file to
      the app (ACTION_SEND with EXTRA_STREAM), and the deep link
      rivo://import: the manifest must declare VIEW filters for schemes file
      and content with pathPattern ".*\\.rivo" (mime */* and
      application/octet-stream), VIEW for scheme "rivo" host "import", and
      SEND for application/octet-stream and */*. MainActivity forwards the
      stream URI into the same queue, including onNewIntent.
B2. DIALOG STATE MACHINE (exactly these states and copies):
    READING (dialog cannot be dismissed): title "Reading file…", spinner +
    "Validating container and decrypting". If the bytes cannot be read →
    FAILED with "Could not read the selected file."
    NEED PASSWORD: title "Password-protected file", text "This RIVO file is
    encrypted with a password. Enter it to import.", a "Password" field
    (error under it: entering <6 chars and pressing Unlock sets "Password
    must be at least 6 characters"), buttons "Cancel" and "Unlock" (retries;
    goes back through READING).
    DONE (success): title "Import complete", buttons: single "Done".
    Content, in order:
      - the file's title in bold typographic quotes: “<title>”
      - if unlocked by device token: green 12sp "Authorized via this device's
        access token."
      - if unlocked by password: green 12sp "Unlocked with password."
      - section label "Imported (<N>)", then up to 6 lines
        "• <name> — DNSTT + SSH" (13sp); if more: "…and <N> more" (12sp grey).
      - if duplicates were skipped: amber 12sp "<N> duplicate(s) skipped".
      - if the file has an expiry: 12sp grey "File expiry: <formatted date-time>".
    FAILED: title "Import failed" — except the access-denied case whose title
    is "Access Denied"; single button "OK". The message is red only for
    access-denied, normal text color otherwise. Access-denied additionally
    shows (12sp grey): "The exporter restricted this file to specific device
    access tokens. Ask them to re-export including this device's token
    (Settings → Device Access)."
B3. EXACT FAILURE MESSAGES by cause:
    empty file bytes → "The selected file is empty"
    wrong password → "Incorrect password — the file was not modified."
    integrity/tag failure → "This file failed its integrity check — it may
      have been modified or damaged. Import rejected."
    not a RIVO file / bad structure → "This is not a valid RIVO file (bad
      magic, structure or payload)."
    newer container or payload version → "This .rivo file uses a newer format
      version than this build supports."
    expired → "This .rivo file has expired and can no longer be imported."
    zero configs inside → "This RIVO file contains no configurations"
    restricted to other devices → "Access Denied — This RIVO file is not
      authorized for this device."
    unreadable file → "Could not read the selected file."
B4. IMPORT PIPELINE (strict order): read bytes → reject empty →
    structural parse (Part C; file must be ≤ 32 MiB) → EXPIRY CHECK (from the
    plaintext metadata, before any decryption; expired → FileExpired) →
    resolve the content key in this priority: (1) this device's recipient
    entry (device token, Part D) — tag failure here means TAMPERED;
    (2) else the password entry — no password given → PasswordRequired;
    wrong password (unwrap tag failure) → BadPassword; (3) else the open
    entry — tag failure → Tampered; (4) else (entries exist but none usable)
    → AccessDenied → AES-GCM-decrypt the payload (tag failure → Tampered) →
    parse payload JSON; wrong payload schema "rivo/1" → UnsupportedVersion →
    check payload expiry again → if 0 configurations → EMPTY failure →
    duplicate detection (B5) → save the fresh configs to the database →
    report Success with (imported list, duplicatesSkipped, title, expiresAt,
    viaRecipient, viaPassword). Imported configs keep their file ids and
    appear in the Configs list immediately.
B5. DUPLICATE DETECTION (exact): a config's fingerprint is the string
    protocol.name + "|" + host.trim().lowercase() + "|" + port + "|" +
    username.trim().lowercase() + "|" + (extras["serverName"] trimmed
    lowercase or "") + "|" + (extras["wsPath"] trimmed or "").
    First de-duplicate WITHIN the incoming file by fingerprint (first
    occurrence wins); then any incoming config whose fingerprint matches an
    existing stored config is a duplicate: skipped and counted; the rest are
    inserted. The result dialog reports the skipped count (B2).

====================================================================
PART C — THE .RIVO FILE FORMAT ("RIVO-1") — implement EXACTLY
====================================================================
All integers big-endian. Layout:
  offset 0, 4 bytes: magic "RIVO" (0x52 0x49 0x56 0x4F)
  offset 4, 1 byte: format version = 1
  offset 5, 1 byte: flags — bit0 (0x01) password-protected, bit1 (0x02)
    recipient-restricted, bit2 (0x04) has-expiry
  offset 6, 2 bytes: reserved, zero
  offset 8, 4 bytes: PBKDF2 iteration count = 120000
  offset 12, 32 bytes: random per-file salt
  offset 44, 4 bytes: metadata length N
  offset 48, N bytes: metadata JSON (UTF-8, PLAINTEXT) with fields:
    title (string, default "Rivo backup"), createdAt (epoch ms),
    expiresAt (epoch ms or null), configCount (int), collectionName
    (string or null), appVersion (string)
  then 2 bytes: wrapped-key entry count K (reader rejects K > 1024)
  then K entries, each: 8-byte entry id | 12-byte wrap nonce | 2-byte wrapped
    length L | L bytes wrapped content key (AES-256-GCM sealed; L = 48 for a
    32-byte key + 16-byte tag)
    Entry ids: password entry = 0xFF repeated 8 times; recipient entry =
    first 8 bytes of SHA-256("RIVO-RECIPIENT:" + token); open entry =
    0x00 repeated 8 times.
  then 12 bytes: payload nonce
  then 8 bytes: payload length M (= remaining bytes exactly, tag included)
  then M bytes: payload ciphertext (AES-256-GCM)
Crypto rules:
  - A random 32-byte content key encrypts the payload. Payload plaintext is
    the JSON serialization of: {schema: "rivo/1", createdAt, expiresAt
    (or null), title, configurations: [ <full VpnConfig objects with ALL
    fields including extras> ]}. JSON parsing must ignore unknown keys.
  - The payload's GCM AAD is EVERY BYTE BEFORE the payload nonce (the whole
    header including metadata and wrapped entries) — any tampering with
    metadata or entries makes decryption fail (→ Tampered).
  - Key wrapping: KEK = PBKDF2-HMAC-SHA256(secret chars, salt, iterations
    from header) producing a 256-bit key; wrap = AES-256-GCM encrypt of the
    content key with the entry's 12-byte nonce, no AAD. For the password
    entry the secret is the user's password; for a recipient entry the
    secret is the recipient's normalized token string; for the open entry
    the KEK is SHA-256("RIVO-OPEN:" || salt) used directly as the key.
  - Writing: at least one configuration is required; password (when given)
    must be ≥ 6 characters; recipients are normalized (Part D) and
    de-duplicated; when neither password nor recipients are given, write ONE
    open entry so the format stays uniform; flags set accordingly; expiry
    (expiresAt) = now + expiryDays * 86400000 when expiryDays > 0.
  - Reading validation: file smaller than 48+2+12+8+16 bytes or larger than
    32 MiB → InvalidFile; wrong magic → InvalidFile; version byte ≠ 1 →
    UnsupportedVersion; iteration count outside 1000..5000000 → InvalidFile;
    metadata length outside 2..(remaining) or undecodable → InvalidFile;
    truncated entries / wrapped length ≤ 16 or beyond file end → InvalidFile;
    declared payload length ≠ actual remaining bytes → InvalidFile.
  - Passwords/tokens NEVER appear anywhere in the file.

====================================================================
PART D — DEVICE ACCESS TOKEN (needed by recipients; implement if missing)
====================================================================
- Each device has a stable app-specific token derived from a device-bound
  secret seed stored in app-private storage: token = "RIVO1-" + the first 16
  bytes of HMAC-SHA-256(key material bound to the seed) as UPPERCASE hex,
  grouped in 8 groups of 4 hex chars separated by "-":
  "RIVO1-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX".
- Normalization for validation: trim, uppercase, replace every run of
  [- or whitespace] with a single "-", then require
  ^RIVO1(-[0-9A-F]{4}){8}$.
- Display fingerprint (Device Access screen): first 8 bytes of SHA-256 of
  the token string, hex pairs joined with ":". The same device always yields
  the same token unless app data is wiped / the app is reinstalled.
- A Device Access screen must exist (Settings → Access Token Manager →
  Access token) showing this device's full token with a "Copy token" button,
  because recipients are meaningless without it.

====================================================================
PART E — SETTINGS & INTEGRATION HOOKS
====================================================================
- DataStore settings must include: exportPasswordProtection (Boolean,
  default false) shown in Settings → Config Management as "Password-protect
  exports" ("New .rivo exports require a password by default"), and
  exportExpiryDays (Int, default 0) shown as "Default export expiry"
  ("No default expiry" / "Exports expire after <N> days") with a chooser:
  No expiry (0), 7, 30, 90, 365 days. The Export screen initializes from
  these and the user can still change both per-export.
- Settings → Config Management also has the info row "Import duplicates":
  "Identical configurations (same protocol, host, port, user and SNI/path)
  are skipped automatically on import."
- After a successful export, the screen that opened Export shows the
  snackbar "Exported to <fileName>".
- Imported configurations must immediately appear in the Configs list and be
  stored with passwords/extras encrypted at rest like manually created ones.

====================================================================
PART F — ACCEPTANCE TESTS (verify all, then report results)
====================================================================
1. Export all configs with no password/recipients → file starts with bytes
   "RIVO", version 1, flags 0; re-import in the same app: "Import complete"
   with the same count, 0 duplicates skipped the first time.
2. Import the SAME file again → all configs reported as duplicates skipped,
   nothing inserted twice.
3. Export with password (≥6) → importing asks "Password-protected file";
   correct password imports and shows "Unlocked with password."; a wrong
   password shows exactly "Incorrect password — the file was not modified."
   and imports nothing; a 5-char password cannot be set on export (field
   error, no save picker).
4. Export restricted to ANOTHER device's token → importing on this device
   shows title "Access Denied" with "Access Denied — This RIVO file is not
   authorized for this device."; exporting with THIS device's own token
   added imports and shows "Authorized via this device's access token."
5. Export with expiry 7 days, then import with the device clock set past the
   expiry (or an artificially past expiry) → "This .rivo file has expired
   and can no longer be imported." with nothing imported.
6. Flip one byte in the middle of an exported file → import fails with the
   integrity message, never a crash.
7. Feed a random non-RIVO file (e.g. a text file renamed .rivo) → "This is
   not a valid RIVO file (bad magic, structure or payload)."
8. Invalid recipient token typing shows the exact format error; adding the
   same token twice shows "Recipient already added"; recipients can be
   removed before exporting.
9. Export screen opened for: one config (title = its name), several selected
   ("Selected configurations (<N>)"), a collection ("Collection “<name>”
   (<N>)"), and all; an empty selection shows "Nothing to export — …" and no
   form.
10. Multi-file import: pick 2 files at once → "Importing 2 files…" and the
    two dialogs appear one after another.
11. Rename an exported file to another name — import still works (format is
    magic-based, not name-based).

When finished, print: (1) the list of files you created/changed for Export,
Import, the .rivo container, duplicate detection and the token codec;
(2) the result of each acceptance test above; (3) anything from this spec
you did NOT implement, with the reason — do not silently skip parts.
```

---

## মাস্টার fix-prompt শেষ — নোট (মালিকের জন্য)

1. এই prompt-টা AI Studio-র **আগের চ্যাটেই** paste করুন — তাহলে AI আগের কোডের
   উপরেই ঠিক করবে, নতুন করে শুরু করবে না।
2. সবচেয়ে গুরুত্বপূর্ণ অংশ Part C (.rivo ফরম্যাট): এটা হুবহু মিললেই পুরনো
   অ্যাপের export করা ফাইল নতুন অ্যাপে খুলবে এবং উল্টোটাও হবে। AI অনেক সময়
   নিজে সহজ JSON ফরম্যাট বানিয়ে ফেলে — সেটা হলে দুই অ্যাপের ফাইল পরস্পরের
   সঙ্গে চলবে না। তাই prompt-এ byte-by-byte হিসাব দিয়ে দেওয়া আছে।
3. AI উত্তর দেওয়ার পর acceptance test-এর ফল (Part F) দেখে নিন — সবগুলো
   pass বললেই ধরে নেওয়া যাবে Export/Import সম্পূর্ণ হয়েছে।
4. AI-র ঠিক করা কোড এখানে এনে দিলে আসল অ্যাপের সঙ্গে মিলিয়ে যাচাই করে দেব।
