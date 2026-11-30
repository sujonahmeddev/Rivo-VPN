# Fix Prompt — তৃতীয় রাউন্ড (CI শেষ ফিক্স + Lock + Message + QR + Editor)

> ব্যবহার: নিচের prompt-টি copy করে AI Studio-র আগের চ্যাটে paste করুন।

---

```
Apply the five parts below to the Rivo VPN project. Keep everything else
as it is: all existing features, the PlusMenu flow, the .rivo format
(extend compatibly only), the minimal-text style, and all passing tests.
No placeholders. All new UI text follows the one-short-line rule.

====================================================================
PART 1 — CI: fix the last failing step
====================================================================
In .github/workflows/android.yml the per-ABI dnstt build steps call a bare
`sdkmanager "ndk;..."` inside the CGO fallback, but sdkmanager is not on
PATH on the runner — the armeabi-v7a step fails with exit code 127 and the
whole build stops. Replace EVERY bare sdkmanager call in those build steps
with the full path:
  "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" "ndk;${ANDROID_NDK_VERSION}"
Change nothing else in the workflow. The build must then proceed through
unit tests, debug APK assembly, and the 4-ABI verification.

====================================================================
PART 2 — Simplify the DNSTT + SSH editor
====================================================================
In DnsttSshEditorScreen remove the "Advanced Settings (Optional)"
collapsible section AND every field inside it (SSH port, and any other
advanced inputs). The editor keeps exactly six fields, in this order:
Remarks, DNS address, Nameserver, Public key, Username, Password
(plus the existing Save behaviour). The removed values keep working from
the model's existing defaults. Important: when editing an existing
configuration, do not wipe its previously stored advanced values — load
and save them back untouched; only the six visible fields are editable.

====================================================================
PART 3 — File Lock (locked configurations)
====================================================================
3.1 Format: add an optional per-config boolean "locked" (default false)
    to the .rivo payload config objects, and an optional per-config
    "locked" flag on the stored VpnConfig (DB column with a proper
    migration, default false). Old files (no flag) import as unlocked.
3.2 Export screen: add a switch row above the Export button — Lock icon,
    title "Lock file", one-line subtitle "Usable, but not viewable or
    editable.", switch starts OFF. When ON, every config in the exported
    file is written with locked=true. When OFF, behaviour is exactly as
    today.
3.3 A locked config can never become unlocked: if a locked config is
    re-exported, it is written locked=true regardless of the switch.
3.4 Imported locked configs behave as follows:
    - Configs list: name (Remarks) is visible; show a small lock badge.
    - Detail sheet and any other place that displays field values: show
      NO values at all (no DNS address, nameserver, public key, username,
      password, host, port). Show one line: "Locked configuration".
    - Edit is impossible: no Edit action; opening the editor with a
      locked config must be blocked. Duplicate and any "copy details"
      actions are disabled for locked configs (they would bypass the
      lock). Delete and Favorite remain allowed.
    - Connect works fully and normally.
    - LOGS: while a locked config is connected (or tested), no
      server-identifying value may appear in any log line: no nameserver
      or domain, resolver/DNS address, public key, SSH host/IP, port, or
      username. Route such values through the existing Redactor (or
      equivalent masking) whenever the active config is locked, so the
      Logs screen never reveals them.
    - Config Tester and Tools must not leak a locked config's data
      either: testing a locked config reports stage results and latency
      only, with no host/domain/IP details. (Tools used with manually
      typed input are unaffected.)

====================================================================
PART 4 — Export message + link
====================================================================
4.1 Settings: add a small section "Export message" with two editable,
    persisted values: "Message" and "Channel link" (e.g. a Telegram
    link). Stored in the settings data store; empty by default.
4.2 Export screen: add two optional fields, "Message (optional)" and
    "Link (optional)", prefilled from those saved settings (editable for
    this export only — editing them here does not overwrite Settings).
    Write them into the .rivo payload as file-level "message" and "link"
    (the reader must also accept older files without them; this field
    existed in an earlier format version — parse it the same way).
4.3 On import, attach the file's message/link to every imported config
    (store as sourceMessage / sourceLink on the config, with migration).
4.4 Home screen: while the VPN is CONNECTED with a config that has a
    message, show a slim bar at the bottom (above the bottom navigation)
    containing the message text; if a link is present, the bar (or a link
    icon in it) is tappable and opens the link (Telegram/browser via
    ACTION_VIEW). It disappears on disconnect. No message = no bar.

====================================================================
PART 5 — QR share + QR import
====================================================================
5.1 Export screen: add a secondary button "Share as QR" next to the
    Export button. It builds the file with exactly the same options
    (title, password, recipients, expiry, lock, message/link) and opens
    a QR screen instead of the file picker.
5.2 QR screen: encode the file bytes (Base64) as one or more QR codes.
    A single QR holds the whole payload when it fits safely; otherwise
    split into chunks formatted "RIVOQR <index>/<total> <base64chunk>"
    (chunk size <= 1000 chars), show one QR at a time with a "<i>/<total>"
    counter, auto-advance every 2 seconds, and allow manual swipe/tap to
    move between them. Use com.google.zxing:core for generation.
5.3 Import: add "Scan QR" where imports start (PlusMenu Import gets a
    second option "Scan QR code", and the Configs empty state may link
    it too). The scanner uses the camera (add the CAMERA permission and
    request flow) with ZXing scanning; it collects chunks until all
    parts arrive (show progress "2/5"), reassembles the bytes, and feeds
    them into the EXISTING import pipeline — password prompt, recipient /
    Access Denied, expiry, duplicates, lock and message handling all work
    exactly as with a picked file. Also accept a single un-prefixed QR
    containing the whole Base64 payload.
5.4 QR transport changes nothing about security: a password-protected QR
    still asks for the password; a locked QR imports locked; a
    recipient-restricted QR still requires this device's token.

====================================================================
ACCEPTANCE — verify and report PASS/FAIL for each
====================================================================
1. CI: the workflow now passes the armeabi-v7a step and completes unit
   tests + APK + 4-ABI binary verification (state clearly if you cannot
   run it here).
2. Editor shows only the six fields; no Advanced section; editing an old
   config and saving keeps it connecting (advanced values preserved).
3. Export with Lock OFF -> imported configs viewable/editable as today.
4. Export with Lock ON -> imported config: name visible, Connect works,
   detail shows only "Locked configuration", Edit/Duplicate disabled,
   Logs and Config Tester reveal no server values.
5. Re-exporting a locked config (switch OFF) -> file still imports locked.
6. Export with message+link -> after import and Connect, Home shows the
   message bar; tapping opens the link; Disconnect hides it. Settings
   values prefill the Export fields.
7. QR: a locked, password-protected single-config export shown as QR
   scans back in (chunked or single), asks for the password, imports
   locked with its message; wrong-password and expired QR files behave
   exactly like file imports.
8. Backward compatibility: a .rivo file exported before this change
   (password-only, no lock/message) still imports fine.
9. All previously passing unit tests still pass; add tests for the lock
   flag round-trip, lock-on-re-export, and message round-trip.
In your final reply list files changed per part (1–5) and the PASS/FAIL
results; say explicitly if anything was not done, with the reason.
```

---

## নোট (মালিকের জন্য)
1. AI Studio-র আগের চ্যাটে paste করুন।
2. আসল প্রমাণ: GitHub Actions সবুজ + ফোনে Lock/QR নিজে পরীক্ষা করা।
3. ফলাফল এলে কোড এখানে এনে দিলে যাচাই করে দেব।
