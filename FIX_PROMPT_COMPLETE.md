# Fix মাস্টার Prompt — নতুন অ্যাপের সব ঘাটতি পূরণ (Google AI Studio-র জন্য)

> **ব্যবহার:** নিচের পুরো prompt-টি copy করে Google AI Studio-র **সেই চ্যাটে**
> paste করুন যেখানে নতুন অ্যাপ (Rivo-vpn-2) বানানো হয়েছিল। এটি `REBUILD_MISSING_LIST.md`-র
> যাচাইকৃত ঘাটতি তালিকার ভিত্তিতে লেখা। মালিকের সিদ্ধান্ত অনুযায়ী: PlusMenu থাকবে,
> .rivo ফরম্যাট নিজেরটাই থাকবে (শুধু সম্প্রসারণ), পুরনো অ্যাপের সঙ্গে মিল লাগবে না।

---

```
In the Rivo VPN project you already built, several features are missing or
behave differently from the reference app. Implement everything below EXACTLY.
Do not change anything else: keep all existing screens, the PlusMenu flow, your
theme, and your own .rivo format (you will EXTEND it backward-compatibly — do
not replace it). Use the exact English UI copy given. No placeholders, no
stubs; keep all existing unit tests passing and add tests where specified.
When finished, print the file list you changed and the acceptance-test results
from the last section.

====================================================================
TASK 1 — DEVICE ACCESS TOKEN (foundation for Tasks 3–4)
====================================================================
1.1 Add a DeviceTokenCodec (core/security) producing this device's stable
    app-specific token:
    - Keep a random secret seed in app-private storage (filesDir, never in
      shared preferences in plain text; generate once, reuse forever; it only
      changes if app data is wiped / the app is reinstalled).
    - tokenBytes = first 16 bytes of HMAC-SHA-256(key = a purpose string bound
      to the seed, message = "RIVO-ACCESS-TOKEN"). token = "RIVO1-" + the
      bytes as UPPERCASE hex grouped in 8 groups of 4 hex chars joined by "-",
      i.e. "RIVO1-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX" (total 47 chars).
    - Validity regex: ^RIVO1(-[0-9A-F]{4}){8}$
    - normalize(input): trim, uppercase, replace every run of [- or
      whitespace] with a single "-", return the result if it matches the
      regex, else null.
    - fingerprint(token): first 8 bytes of SHA-256(token UTF-8), hex pairs
      joined with ":".
    - The same device must always produce the same token. Expose the current
      device token through AppGraph.
1.2 Add a Device Access screen, route "device-access" (pushed screen, back
    arrow + title "Device Access"):
    - Intro: "Authorize which devices can open a recipient-restricted .rivo
      file."
    - Card section "This device's token": fingerprint icon in a SoftPurple
      tile, "App-specific token", "Fingerprint <fingerprint with ':' replaced
      by spaces>"; below, the full token in a SoftPurple rounded box
      (letterSpacing 1); a full-width purple button with copy icon labelled
      "Copy token" — on tap copy to clipboard (clip label "RIVO access
      token") and change the button label to "Copied to clipboard".
    - Card "How recipient export works", numbered purple circles:
      1 "The sender picks this device as a recipient when exporting a .rivo
      file."
      2 "RIVO wraps the file's encryption key to your token only — no server
      involved."
      3 "Only a device whose token matches can decrypt the payload; expiry is
      checked before decryption."
    - Card "Honest limits", four amber warning rows conveying: offline-only,
      no server to revoke a token (ask the sender for a fresh file if a
      device is lost); reinstalling the app, wiping app data, or changing the
      device ID resets the token — keep it safe; this is a client-side
      scheme, not a substitute for server-side access control, and it cannot
      hide metadata; one device's token compromise does not endanger other
      devices.
    - Card "Privacy" with a green verified icon: "No identity, account,
      contact list or advertising ID is used. The token never leaves the
      device unless you copy or share it yourself."
1.3 Settings: add a section "Access Token Manager" (between "Backup & restore"
    and "Security") with ONE navigation row: fingerprint icon, title "Access
    token", subtitle "View, copy and understand this device's token — required
    for recipient-restricted .rivo files", opening the Device Access screen.

====================================================================
TASK 2 — EXTEND YOUR .RIVO FORMAT (backward-compatible)
====================================================================
Your current format has wrapped-key entries with a 1-byte type, a 32-byte
aux hash, a nonce and a wrapped key, and only supports a mandatory password
entry. Extend it WITHOUT breaking files already written:
2.1 Entry types: 1 = password (exists), 2 = recipient (new), 0 = open (new).
2.2 Recipient entry: auxHash = SHA-256 of the UTF-8 bytes of
    ("RIVO-RECIPIENT:" + normalizedToken). The wrapping key is
    PBKDF2-HMAC-SHA256 with the normalized TOKEN string as the secret, the
    file salt, and the iteration count stored in the header (120000 for new
    files), 256-bit output; wrap the content key with AES-256-GCM exactly
    like the password entry (same AAD construction you already use per entry).
2.3 Open entry: auxHash = 32 zero bytes. The wrapping key is the raw SHA-256
    of the bytes ("RIVO-OPEN:" as UTF-8 followed by the file salt), used
    directly as the AES key; wrap the content key the same way.
2.4 Flags byte: bit0 (0x01) set when a password entry exists; bit1 (0x02) set
    when at least one recipient entry exists; bit2 (0x04) set when expiresAt
    is present (as today).
2.5 Writer API: options become title, password: String? (nullable),
    recipients: List<String> (normalized, de-duplicated, may be empty),
    expiresAt: Long?, collectionName. Rules: if password != null it must be
    >= 6 chars and a password entry is written; one recipient entry per
    recipient; if password == null AND recipients is empty, write exactly one
    open entry. Payload/metadata stay as they are today (keep writing schema
    "rivo/1"; STOP writing the "message" payload field — see Task 5).
2.6 Reader API: read(bytes, deviceToken: String?, password: String?). After
    structural parsing and the expiry check (keep expiry BEFORE any key
    work, as today), resolve the content key in this strict priority:
    (a) if a recipient entry whose auxHash equals this device's token hash
        exists: unwrap with the token; tag failure => Tampered; success =>
        remember viaRecipient = true.
    (b) else if a password entry exists: password == null/empty =>
        PasswordRequired; unwrap failure => BadPassword; success =>
        viaPassword = true.
    (c) else if an open entry exists: unwrap with the open key; tag failure
        => Tampered.
    (d) else (entries exist but none is usable by this device) => a NEW
        result AccessDenied.
    Success results must carry viaRecipient and viaPassword flags. Files that
    contain ONLY a password entry (everything you have written until now)
    must keep reading exactly as before.

====================================================================
TASK 3 — EXPORT SCREEN CHANGES
====================================================================
Keep everything that works today (target resolving, labels, included list,
title, expiry chips incl. the Settings default, CreateDocument flow, status
messages). Change only these parts:
3.1 Protection card becomes a SWITCH row: Lock icon, "Password protect"
    (SemiBold), subtitle "Recipient devices with the password can open the
    file", and a Switch whose INITIAL value comes from the existing setting
    exportPasswordProtection (read it on open — today the screen ignores it;
    wire it). The password field (label "Password (min 6 characters)") is
    shown ONLY when the switch is ON. Pressing Export with the switch ON and
    password < 6 chars sets the field error "Password must be at least 6
    characters" and stops (as today). With the switch OFF, export writes the
    file with no password entry (recipients may still restrict it — 3.2), and
    the title/expiry behaviour is unchanged.
3.2 Add a "Recipients (optional)" section (glass card) under Protection:
    - Explanation text: "Restrict this file to specific devices. Paste a
      recipient's access token (RIVO1-…). No recipient selected = anyone with
      the file can open it."
    - A row: token text field (label "RIVO1-XXXX-…"; typed input converts to
      UPPERCASE live; inline error text support) + a 48dp PrimaryPurple square
      button (12dp corners) with a white Add icon.
    - Add tap: normalize (Task 1.1). Invalid => field error "Not a valid RIVO
      token (expected RIVO1-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX)".
      Already in the list => "Recipient already added". Valid => append,
      clear the field and the error.
    - Each added recipient renders as a row: fingerprint icon, the token
      truncated as first 14 chars + "…" + last 4 chars, and a red delete
      icon-button that removes it.
    - When at least one recipient exists, show an amber warning row under the
      Export button (warning icon + text): "Only the selected devices will be
      able to decrypt this file. Keep a copy if you need it too — add your
      own token as a recipient as well."
3.3 The export call now passes password only when the switch is ON, plus the
    recipients list.

====================================================================
TASK 4 — IMPORT CHANGES
====================================================================
Keep the dialog host, queue, and all existing messages/flows. Change:
4.1 Call the reader with this device's token (AppGraph) and the password
    (null on first attempt).
4.2 Handle the new AccessDenied result: dialog title "Access Denied",
    primary message in Error red: "Access Denied — This RIVO file is not
    authorized for this device.", plus a 12sp grey secondary: "The exporter
    restricted this file to specific device access tokens. Ask them to
    re-export including this device's token (Settings → Device Access)."
4.3 Success dialog: show the green line "Authorized via this device's access
    token." when viaRecipient, and "Unlocked with password." ONLY when
    viaPassword is true (today it is shown unconditionally — for
    open/restricted-file imports it must not claim a password was used).
4.4 Fix the invalid-file copy to exactly: "This is not a valid RIVO file (bad
    magic, structure or payload)." and do NOT show the internal technical
    reason string to the user (keep it only in logs).
4.5 Order guarantee on password-protected AND expired files: expiry is
    reported before any password prompt (already true in the reader — keep
    it, and cover it with a test).

====================================================================
TASK 5 — SMALL ALIGNMENTS WITH THE REFERENCE APP
====================================================================
5.1 Remove the separate "Filename" text field from the Export screen. The
    save-picker suggested name is derived from the title only: title trimmed,
    if empty "rivo-export", every run of characters outside [A-Za-z0-9._-]
    replaced by "-", lowercased, + ".rivo".
5.2 Remove the "Message from RIVO" field from Export and stop writing the
    payload "message" field; also remove the message card from the import
    success dialog. The reader must still PARSE old files that contain a
    message (ignore unknown JSON keys — you already do), just never show it.
5.3 Set compileSdk back to 34 (targetSdk is already 34, minSdk 24).
5.4 Keep the PlusMenu flow exactly as it is (it is intentional). Do not
    reformat or "clean up" unrelated code.

====================================================================
TASK 6 — DNSTT NATIVE BINARIES + WORKING CI
====================================================================
The app currently ships no dnstt binaries (there is no jniLibs folder), so a
real tunnel can never connect on a phone. Fix the delivery pipeline:
6.1 Add a GitHub Actions workflow (.github/workflows/android.yml) that, on
    push and on version tags:
    a) Checks out the repo, sets up JDK 17 (temurin) and the Android SDK with
       a step that WORKS — the current workflow fails at "Set up Android SDK"
       before compiling anything. Use android-actions/setup-android@v3 and
       explicitly install: platform-tools, platforms;android-34,
       build-tools;34.0.0, and accept licenses.
    b) Sets up Go (stable) and builds the dnstt client from the PINNED
       upstream source (public domain dnstt, mirrored):
         DNSTT_COMMIT="b2e9bbc2d95a91a265dc43191c673085243040ce"
         DNSTT_TARBALL_SHA256="bfaf91995ba3b387660394c27340917dbfd5b2ca22e8fbd10250519b7a64e374"
         curl -fL https://codeload.github.com/samanajd2/dnstt/tar.gz/$DNSTT_COMMIT
       Verify the tarball's sha256 equals the pinned value and FAIL the job if
       not. Extract and build ./dnstt-client for the four Android ABIs:
         arm64-v8a   GOOS=android GOARCH=arm64
         armeabi-v7a GOOS=android GOARCH=arm GOARM=7
         x86_64      GOOS=android GOARCH=amd64
         x86         GOOS=android GOARCH=386
       Use CGO_ENABLED=0 with -trimpath -ldflags "-s -w". IMPORTANT Go quirk:
       android/arm has no internal linking — if the CGO_ENABLED=0 build fails
       with "requires external (cgo) linking", retry that ABI with
       CGO_ENABLED=1 and CC set to the NDK clang for API 24 (triples:
       aarch64-linux-android24, armv7a-linux-androideabi24,
       x86_64-linux-android24, i686-linux-android24; install NDK
       26.3.11579264 via sdkmanager when needed). Build each ABI as a
       separate sequential step (never hide several ABI builds inside one
       shell function called from an `if !` condition — that swallows
       failures). After each ABI, assert the output file exists and is
       non-empty (test -s), failing loudly otherwise.
       Output targets: app/src/main/jniLibs/<abi>/libdnsttclient.so
       (packaging.jniLibs.useLegacyPackaging = true is already set — keep it,
       it is what makes Android extract the binary so it can be executed).
    c) Runs the unit tests and lint, then assembles the debug APK and FAILS
       the job unless the APK contains lib/<abi>/libdnsttclient.so for ALL
       FOUR ABIs and a release-style check confirms each entry is stored
       deflated/extractable.
    d) On tags v*, also assemble the release APK and attach it to a GitHub
       Release.
6.2 Do NOT commit prebuilt binaries yourself and never fake them; the
    workflow produces them. If the workflow cannot run here, still deliver
    the complete workflow file and keep the app's honest
    "binary not available on this device" behaviour at runtime.
6.3 Local development note (README or workflow comment): dropping real
    libdnsttclient.so files into app/src/main/jniLibs/<abi>/ manually also
    works; they are executables, not real libraries.

====================================================================
TASK 7 — TESTS + ACCEPTANCE (run all, then report)
====================================================================
Add/extend unit tests and verify each item; print PASS/FAIL per item in your
final reply:
 1. Token: same seed -> same token across calls; format matches
    ^RIVO1(-[0-9A-F]{4}){8}$ (47 chars); normalize accepts lowercase/spaced
    input and rejects garbage.
 2. Export with NO password and NO recipients -> import succeeds without any
    prompt and the success dialog shows neither "Unlocked with password."
    nor the token line; the file contains an open entry.
 3. Export with password only -> import prompts; wrong password gives
    exactly "Incorrect password — the file was not modified."; correct
    password imports and shows "Unlocked with password."
 4. Export with password-protect OFF but recipients = [this device's token]
    -> import succeeds with NO password prompt and shows "Authorized via
    this device's access token."
 5. Export with recipients = [some other token] -> import on this device
    shows title "Access Denied" and "Access Denied — This RIVO file is not
    authorized for this device."; nothing is imported.
 6. Export with BOTH a password and recipients=[other token] -> a
    non-recipient who knows the password can still import (password entry is
    the fallback), showing "Unlocked with password.".
 7. Backward compatibility: a file exported BEFORE this change (password
    entry only, with a "message" payload field) still imports successfully.
 8. Expired + password-protected file -> the EXPIRED message appears before
    any password prompt.
 9. Export UI: invalid recipient token shows the exact format error; adding
    the same token twice shows "Recipient already added"; a recipient can be
    removed; with recipients set, the amber self-copy warning is visible.
10. Settings: the "Password-protect exports" toggle now controls the Export
    switch's initial state; "Access token" row opens the Device Access
    screen; the token shown there is identical everywhere it is used.
11. Importing the same file twice still reports duplicates skipped, and
    importing an empty/garbage file still shows the exact original messages
    (including the corrected invalid-file string from 4.4).
12. Existing test suite: all previously passing tests still pass.
In the final reply also list every file you created or modified, grouped by
task (1–6). If anything above could not be implemented, say so explicitly
with the reason instead of skipping it silently.
```

---

## নোট (মালিকের জন্য)

1. এই prompt AI Studio-র **আগের চ্যাটে** paste করুন — AI আগের কোডের উপরেই সব
   ঘাটতি পূরণ করবে।
2. Task 6 (dnstt binary + CI) AI Studio সরাসরি চালিয়ে যাচাই করতে পারবে না —
   ওটা GitHub Actions-এ গিয়ে চলবে। AI workflow ফাইল লিখে দিলে repo-তে push
   করে Actions ট্যাবে দেখতে হবে সত্যিই সবুজ (success) হয় কিনা।
3. AI উত্তর দেওয়ার পর Task 7-এর ১২টা test-এর ফল দেখে নিন — সব PASS বললেই
   বুঝবেন ঘাটতি পূরণ হয়েছে। কোনটা বাদ দিলে তা আলাদা করে বলতে বলা আছে।
4. তৈরি কোড এখানে এনে দিলে আবার মিলিয়ে যাচাই করে দেব।
