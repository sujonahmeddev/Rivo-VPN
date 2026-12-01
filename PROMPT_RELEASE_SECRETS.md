# Prompt — Secret তালিকা → "done" → Release APK

> ব্যবহার: নিচের prompt-টি copy করে AI Studio-র আগের চ্যাটে (বা যে agent
> Rivo-vpn-2 repo-তে কাজ করে তাকে) দিন। এটি দুই ধাপে কাজ করবে: প্রথমে
> secret-এর তালিকা দেবে, আপনি GitHub-এ add করে "done" লিখলেই Release
> APK বানিয়ে দেবে।

---

```
This task has TWO PHASES. Do Phase 1 now, then STOP and wait for me.
Never ask me to paste any secret VALUE into this chat — secret values go
only into GitHub Secrets, never into chat, code, commits, or logs.

====================================================================
PHASE 1 — Give me the complete secret list (then STOP)
====================================================================
1.1 Print a table of EVERY GitHub Secret the release workflow needs.
    For this repo (.github/workflows/android.yml + app/build.gradle.kts)
    they are exactly:
    | Secret name            | What it is |
    | RIVO_KEYSTORE_BASE64   | The release .jks keystore file, Base64-encoded |
    | RIVO_KEYSTORE_PASSWORD | The keystore (store) password |
    | RIVO_KEY_PASSWORD      | The key password (often the same as above) |
1.2 Under the table, print exactly how to produce each value:
    - If I already have a keystore file: how to Base64-encode it
      (Windows PowerShell and macOS/Linux commands), and a reminder to
      use the SAME passwords chosen when the key was created.
    - If I have none: the full keytool command to create one
      (RSA 2048, validity 10000 days) — recommend alias "upload",
      because app/build.gradle.kts signs with keyAlias "upload".
    - Where to paste them: GitHub repo -> Settings -> Secrets and
      variables -> Actions -> New repository secret (one per name).
    - A clear warning: back up the .jks file and both passwords
      offline; losing them means this app identity can never sign an
      update again.
1.3 Ask me ONE non-secret question: "What is the alias inside your
    keystore?" (an alias name is not a secret). If my alias is not
    "upload", tell me you will adjust the keyAlias in build.gradle.kts
    to match when I say done.
1.4 Then STOP. Do not change any file, do not commit, do not tag, until
    I reply with the single word: done

====================================================================
PHASE 2 — After I write "done": produce the signed Release APK
====================================================================
2.1 If my keystore alias is not "upload", update keyAlias in
    app/build.gradle.kts to my alias (this is configuration, not a new
    identity — never generate a new keystore yourself).
2.2 Read versionName/versionCode from app/build.gradle.kts. The release
    tag is "v" + versionName; if that tag already exists on GitHub,
    bump the patch version (versionName + versionCode +1), commit it,
    and use the new tag.
2.3 Commit any pending changes, create the tag, and push it so the
    release workflow runs. Watch the run to completion.
2.4 Verify ALL of these and report each with evidence:
    - The workflow's secret-gate step passed (all 3 secrets present).
    - assembleRelease succeeded and the APK is signed with the release
      key — apksigner output must NOT say "Android Debug".
    - The APK contains libdnsttclient.so AND the sing-box core for all
      4 ABIs, deflated/extractable (workflow verification step).
    - The GitHub Release for the tag exists with the APK and its
      .sha256 file attached.
2.5 If any step fails: read the workflow annotations/log, fix the ROOT
    CAUSE (missing secret, wrong alias, wrong password handling, build
    error), and re-run. Never fall back to debug signing, never publish
    an unsigned/debug APK as the release, never invent a secret value.
2.6 Final report: release page URL, APK file name + size, the tag, the
    signer certificate SHA-256 fingerprint (so I can record it as the
    app's permanent identity), and confirmation that no secret value
    was printed, committed, or logged anywhere.
```

---

## নোট (মালিকের জন্য)
1. ⚠️ **Secret-এর আসল মান কখনো চ্যাটে/AI-কে দেবেন না** — শুধু GitHub-এর
   Settings → Secrets-এ paste করবেন।
2. আপনার আগের keystore ব্যবহার করলে alias মিলিয়ে নেওয়া হবে (Phase 1.3);
   নতুন key বানালে alias "upload" রাখুন।
3. keystore ফাইল + পাসওয়ার্ডের ব্যাকআপ (`Rivo Vpn backup key.txt` ধরনের)
   নিজের কাছে রাখুন — হারালে একই অ্যাপের আপডেট আর কখনো সাইন করা যাবে না।
