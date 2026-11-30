# Fix Prompt — দ্বিতীয় রাউন্ড (CI + Settings trim + minimal text)

> ব্যবহার: নিচের prompt-টি copy করে AI Studio-র আগের চ্যাটে paste করুন।

---

```
Apply these three changes to the Rivo VPN project. Change nothing else:
keep every feature, screen, the PlusMenu flow, and the .rivo format exactly
as they are now. Use the exact copy given. No placeholders.

====================================================================
PART 1 — Fix CI so the app actually builds (highest priority)
====================================================================
1.1 Delete .github/workflows/ci.yml and .github/workflows/release.yml.
    Keep ONLY .github/workflows/android.yml as the single workflow.
1.2 In android.yml, REMOVE the "Set up Android SDK" step that uses
    android-actions/setup-android@v3 (it fails on every run, so the app has
    never compiled). GitHub's ubuntu-latest runners already ship an Android
    SDK. Replace it with:
      - name: Install Android SDK Platform 34 & Build Tools 34.0.0
        run: |
          yes | "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --licenses >/dev/null || true
          "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" "platform-tools" "platforms;android-34" "build-tools;34.0.0"
    Keep the JDK 17 (temurin) and Gradle 9.3.1 setup steps as they are.
1.3 Fix the dnstt download URL. Change DNSTT_URL to exactly:
      https://codeload.github.com/samanajd2/dnstt/tar.gz/b2e9bbc2d95a91a265dc43191c673085243040ce
    (The pinned SHA-256 bfaf91995ba3b387660394c27340917dbfd5b2ca22e8fbd10250519b7a64e374
    belongs to THIS tarball. The current bamsoftware URL can never match it.)
    Keep the sha256 verification failing the job on mismatch, and keep the
    four per-ABI build steps, the CGO fallback, and the APK binary checks
    exactly as they are.
1.4 Fix this broken line in the release step env (missing closing braces —
    it breaks every tag build):
      KEYSTORE_PATH: ${{ runner.temp }}/rivo-release.jks
    must become a valid expression with BOTH closing braces.

====================================================================
PART 2 — Settings cleanup (owner design decision)
====================================================================
2.1 In SettingsScreen, DELETE the whole "Config management" section
    (Import duplicates / Password-protect exports / Default export expiry)
    and the whole "Backup & restore" section (Export configuration backup /
    Restore from backup), including the now-unused expiry dialog and any
    state/callbacks used only by those rows. Remove the now-unused
    onOpenExportAll / onOpenRestorePicker parameters and their wiring in
    RivoNavHost.
2.2 Do NOT remove any functionality: Export stays available from Configs
    (per-config sheet and menu, Export selected, collection export) and from
    the PlusMenu Export flow; Import stays available from the PlusMenu, the
    Configs empty state, and .rivo file intents. The "Access Token Manager"
    section and everything else in Settings stay.
2.3 Export screen defaults after this removal: the "Password protect" switch
    starts OFF and Expiry starts at "Never". (Stop reading
    exportPasswordProtection / exportExpiryDays for the initial values; the
    stored fields themselves may stay in the data store, unused.)

====================================================================
PART 3 — Premium minimal text (whole app, owner design decision)
====================================================================
The app currently has long explanatory text under many options, which makes
it feel non-premium. Apply this ONE rule everywhere (Settings, Home, Configs,
Tools, PlusMenu, Device Access, Export, dialogs):
3.1 Every option/row may show AT MOST ONE short subtitle line (roughly
    <= 55 characters — e.g. a value like "10s", an SSID name, a short state).
    Delete every longer explanation. Where a row needs no subtitle, show
    only the title (plus switch/chevron/value as today).
3.2 Delete multi-line explanatory paragraphs under sections (for example the
    auto-connect footnote "Rules run while the app process is alive…") and
    long card descriptions everywhere.
3.3 Warning texts are NOT exempt: shorten each to a single short line or
    delete it. Examples: the Kill switch explanation becomes at most
    "Blocks traffic if the tunnel drops."; the Export recipients amber
    warning becomes at most "Only selected devices can open this file.";
    on Device Access, remove the "Honest limits" card and shrink
    "How recipient export works" and "Privacy" to single short lines
    (keep the token card and Copy button untouched).
3.4 KEEP all functional text: button labels, error messages, connection
    status, dialog titles and their core one-line messages (e.g.
    "Access Denied — This RIVO file is not authorized for this device."),
    success lines, and short empty-state text (one line). Do not change any
    behaviour, layout structure, colours, or spacing scale — only remove or
    shorten text.

====================================================================
ACCEPTANCE — verify and report PASS/FAIL for each
====================================================================
1. Pushing to main triggers exactly ONE workflow, and it passes the SDK
   install step, compiles, and runs the unit tests green (paste the step
   summary; if you cannot run it here, state that clearly).
2. The debug APK built by CI contains lib/<abi>/libdnsttclient.so for all
   four ABIs (the existing verification step passes).
3. Settings no longer shows "Config management" or "Backup & restore";
   "Access Token Manager" is still there and opens Device Access.
4. Export still opens from Configs and from the PlusMenu; Import still opens
   from the PlusMenu and the Configs empty state; the Export screen starts
   with Password protect OFF and Expiry = Never.
5. No settings row, card, or section anywhere in the app shows an
   explanatory paragraph longer than one short line (spot-check Settings,
   Home, Tools, Device Access, Export and list what you shortened/removed).
6. All previously passing unit tests still pass.
In your final reply, list the files changed per part (1–3) and the
PASS/FAIL results. If anything could not be done, say so with the reason.
```

---

## নোট (মালিকের জন্য)
1. AI Studio-র আগের চ্যাটে paste করুন।
2. Part 1-এর আসল প্রমাণ GitHub Actions-এ: push-এর পর একটাই workflow চলবে এবং
   এবার SDK ধাপ পেরিয়ে compile+test পর্যন্ত যাওয়া চাই — সবুজ হলেই বুঝবেন
   অ্যাপ সত্যিই বিল্ড হয়।
3. কোড হাতে পেলে এখানে এনে দিলে আবার যাচাই করে দেব।
