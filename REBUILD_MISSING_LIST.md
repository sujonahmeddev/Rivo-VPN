# নতুন অ্যাপে (Rivo-vpn-2) যা যা মিসিং / আলাদা — যাচাইকৃত তালিকা

> যাচাইয়ের ভিত্তি: https://github.com/sujonahmeddev/Rivo-vpn-2 (clone করে পুরো
> কোড পড়া হয়েছে) বনাম `APP_INVENTORY.md` + `MASTER_PROMPT.md` (আসল অ্যাপের
> স্পেসিফিকেশন)। তারিখ: ২০২৬-১১-৩০।

---

## আপডেট (2026-11-30) — FIX_PROMPT_COMPLETE প্রয়োগের পর যাচাই (commit `7b5ff5f`)

**হয়ে গেছে (কোড পড়ে যাচাইকৃত):** Task 1 DeviceTokenCodec + Device Access screen +
Settings "Access Token Manager"; Task 2 .rivo সম্প্রসারণ (open/recipient/password
entry, AccessDenied, viaRecipient/viaPassword); Task 3 Export switch + Recipients +
Settings toggle wire; Task 4 Import Access Denied + সঠিক বার্তা; Task 5 Filename/
Message বাদ, compileSdk 34; Task 7-এর ১–৮ নম্বর test লেখা হয়েছে।

**এখনো বাকি/ভুল:**
1. **CI এখনো ভাঙা** — দুটো নতুন run-ই (46392280906, 46392280834) আবার "Set up
   Android SDK" ধাপে fail; compile/test একবারও চলেনি, তাই উপরের সবই *অচালিত* যাচাই।
2. **android.yml-তে DNSTT_URL ভুল** — bamsoftware snapshot URL দেওয়া, কিন্তু
   DNSTT_SHA256 codeload (samanajd2) tarball-এর → hash মিলবে না, ঐ ধাপ fail হবেই।
   সঠিক: `https://codeload.github.com/samanajd2/dnstt/tar.gz/$DNSTT_COMMIT`।
3. **android.yml লাইন 206 টাইপো** — `KEYSTORE_PATH: ${{ runner.temp }}/rivo-release.jks`
   (`}}` নেই) → tag build ভাঙবে।
4. **তিনটা workflow একসাথে** (ci.yml, release.yml, নতুন android.yml) — duplicate run;
   পুরনো দুটো মুছে শুধু android.yml রাখা উচিত।
5. jniLibs এখনো নেই (CI ঠিক হলে আসবে) — ফোনে connect এখনো অসম্ভব।

---

## মালিকের নতুন ডিজাইন সিদ্ধান্ত (2026-11-30, স্ক্রিনশট দেখে)

1. **Settings থেকে দুই সেকশন সরবে (শুধু Settings UI থেকে):** "Config management"
   (Import duplicates / Password-protect exports / Default export expiry) এবং
   "Backup & restore" (Export backup / Restore)। Functionality অন্য জায়গা থেকে
   থাকবে: Export Configs স্ক্রিন থেকেই হবে (Password switch default **বন্ধ**,
   Expiry default **Never** — বর্তমান default-ই), Import ফাইল/Restore আগের মতোই।
2. **পুরো অ্যাপে বাড়তি লেখা সরবে:** option-এর নিচের লম্বা ব্যাখ্যা/subtitle-এর
   কারণে premium লাগে না। নিয়ম: শুধু **এক লাইনের ছোট subtitle** থাকতে পারে
   (যেমন timeout মান, SSID নাম); ২+ লাইনের ব্যাখ্যা-প্যারাগ্রাফ সব স্ক্রিন থেকে বাদ।
3. **সতর্ক লেখাও ব্যতিক্রম নয়:** Kill switch ব্যাখ্যা, Export amber warning,
   Device Access-এর Honest limits-জাতীয় লেখাও বাদ বা সর্বোচ্চ এক লাইনে।
   (Functional লেখা — error message, status, button label, dialog-এর মূল বার্তা —
   থাকবে।)

**যাচাই (2026-11-30): Settings বাদে Export/Import যেখানে আছে, সেখানেই থাকবে —**
- *Export:* Configs-এ প্রতি-config detail sheet ও ⋮ মেনুতে "Export", multi-select-এ
  "Export selected", collection-এ export আইকন, CollectionDetail থেকেও; নিচের **+**
  (PlusMenu) → Export → select screen (Select all = পুরো backup)। অর্থাৎ Settings-এর
  "Export configuration backup (all)" নিছক duplicate।
- *Import:* PlusMenu → Import, Configs খালি থাকলে "Import .rivo" বাটন, আর বাইরে থেকে
  .rivo ফাইলে ট্যাপ/share (manifest intent)। Settings-এর "Restore"ও duplicate।
→ Settings থেকে দুই সেকশন সরালেও **কোনো functionality হারাবে না**।

---

## চূড়ান্ত বাকি-কাজের লিস্ট (2026-11-30 — দ্বিতীয় fix রাউন্ডের ভিত্তি)

**A. CI / বিল্ড (সবচেয়ে জরুরি):**
1. সব workflow run "Set up Android SDK" ধাপে fail — অ্যাপ একবারও compile/test হয়নি।
2. `android.yml`-তে dnstt URL ভুল (bamsoftware) বনাম pinned hash (codeload) — মিলবে না।
3. `android.yml`-তে `KEYSTORE_PATH`-এ `}}` টাইপো — release/tag build ভাঙবে।
4. তিনটি workflow একসাথে (ci.yml + release.yml + android.yml) — একটিই থাকবে।
5. jniLibs নেই → CI ঠিক না হলে ফোনে connect অসম্ভব।

**B. মালিকের ডিজাইন পরিবর্তন:**
6. Settings থেকে "Config management" + "Backup & restore" সেকশন অপসারণ
   (Export/Import আগের জায়গাগুলোতেই থাকবে; Export default: password বন্ধ, expiry Never)।
7. পুরো অ্যাপে লম্বা ব্যাখ্যা-লেখা অপসারণ — সর্বোচ্চ এক লাইনের ছোট subtitle;
   সতর্ক লেখাও বাদ/এক লাইন (premium minimal লুক)।

**C. যাচাই বাকি:**
8. Unit test একবারও চলেনি (CI-র কারণে) — সবুজ CI দিয়ে প্রমাণ করতে হবে।
9. ফোনে আসল connect test — কখনোই হয়নি (সব প্ল্যাটফর্মেই অপরীক্ষিত)।

---

## চূড়ান্ত লিস্ট (2026-11-30) — তৃতীয় রাউন্ড (মালিক prompt বললে দেবে)

### হয়ে গেছে (দ্বিতীয় রাউন্ড, commit `e6ebe4c`)
- Workflow এখন একটাই (android.yml); পুরনো ci.yml/release.yml মুছে গেছে
- SDK install ধাপ ঠিক — CI তে পাস করেছে; dnstt tarball + hash যাচাই পাস; arm64 binary তৈরি
- Settings থেকে "Config management" + "Backup & restore" সেকশন সরে গেছে
- পুরো অ্যাপে টেক্সট ছোট করা হয়েছে (refactor commit)

### বাকি — ১. CI শেষ ধাপ
- armeabi-v7a (ও x86/x86_64) ধাপে bare `sdkmanager` (লাইন ৭০/৯১/১১২) PATH-এ নেই →
  exit 127 fail. সঠিক: `"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"`।
  এটা ঠিক হলেই test → APK → ৪ ABI যাচাই।

### বাকি — ২. ফিচার: File Lock (মালিকের সিদ্ধান্তসহ)
- Export-এ Lock সুইচ; অফ থাকলে সব আগের মতো (দেখা+Edit যাবে)
- Lock থাকলে Import-এর পর: নাম (Remarks) দেখা যাবে, Connect চলবে; কিন্তু
  কোনো field দেখা যাবে না, Edit হবে না, Log-এ সার্ভারের তথ্য আসবে না,
  Config Tester/Tools দিয়েও তথ্য ফাঁস হবে না
- Locked config আবার Export করা যাবে — Lock থেকেই যাবে (কখনো খুলবে না)

### বাকি — ৩. ফিচার: Message + লিংক
- Settings-এ ম্যাসেজ + Telegram/চ্যানেল লিংক সেভ; Export-এ অটো আসবে (ঐবার বদলানো যাবে)
- Import পাওয়া ব্যক্তি Connected থাকলে Home-এর নিচে ম্যাসেজ দেখবে; লিংকে ট্যাপ → চ্যানেল

### বাকি — ৪. ফিচার: QR Share
- Export-এর সব অপশন (Lock/Password/Recipient/ম্যাসেজ) QR-তেও প্রযোজ্য
- Scan করলেই Import (পাসওয়ার্ড থাকলে চাইবে, Lock থাকলে Lockই থাকবে)
- ফাইল বড় হলে পরপর একাধিক QR (১/৩, ২/৩…) — স্ক্যানার জোড়া দেবে

### বাকি — ৫. Editor সরলীকরণ (মালিকের চূড়ান্ত সিদ্ধান্ত, স্ক্রিনশট অনুযায়ী)
- DNSTT+SSH Editor-এ শুধু ৬টা field: Remarks, DNS address, Nameserver,
  Public key, Username, Password
- "Advanced Settings (Optional)" ভাঁজ ও ভেতরের সব field (SSH Port ইত্যাদি) বাদ;
  ওসব internal default-এ চলবে (আগের "সব দেখাবে" সিদ্ধান্ত বাতিল)

### যাচাই বাকি
- সম্পূর্ণ সবুজ CI (testসহ) — এখনো হয়নি
- ফোনে আসল connect test — হয়নি

---

## আপডেট (2026-11-30) — তৃতীয় রাউন্ড + engine prompt প্রয়োগ (commits `d0a0810`, `1faa8fb`)

**হয়ে গেছে (কোড+CI যাচাই):**
- CI-তে sdkmanager ফিক্স কাজ করেছে — **৪টা ABI-র dnstt binary-ই তৈরি সফল** (ইতিহাসে প্রথম)
- Editor থেকে Advanced পুরোপুরি বাদ (শুধু ৬ field)
- File Lock (Export সুইচ, locked flag, DB migration, Redactor, tester/logs সুরক্ষা)
- Message+Link (Settings সেভ, Export field, Home-এ connected অবস্থায় bar)
- QR Share + QR Scan (ZXing/CameraX, chunk codec)
- Engine prompt: SshHostKeyStore (TOFU), SshTunnelEngine বড় আপডেট, IPv6 validation

**একমাত্র বাকি বাধা:** CI এখন "Run unit tests and Android Lint" ধাপে fail
(দুটো run-ই: 46409133598, 46411697313) — annotation-এ KSP error
("ApplicationManager.getApplication() is null")। test নাকি lint, কোনটা —
log এখান থেকে টানা যায় না (blocked host)। সম্ভাব্য কারণ: KSP/Kotlin
সংস্করণের mismatch অথবা নতুন test compile error। পরের ধাপ: ঐ ধাপ দুটো
আলাদা step-এ ভাগ করে আসল error বের করা।

**যাচাই বাকি (আগের মতোই):** সম্পূর্ণ সবুজ CI, ফোনে আসল connect test।

---

## পরবর্তী আপডেটের লিস্ট (2026-11-30 — মালিক prompt বললে দেবে)

### A. আগের বাকি কাজ শেষ করা
1. CI-র "Run unit tests and Android Lint" ধাপের fail ঠিক করা (ধাপ দুটো আলাদা
   করে আসল error বের করা — KSP annotation দেখা গেছে) → সম্পূর্ণ সবুজ CI
2. CI থেকে binaryসহ APK নিয়ে ফোনে আসল Connect test (DNSTT+SSH)

### B. নতুন Protocol যোগ — মালিকের চূড়ান্ত বাছাই (2026-11-30): **সবগুলো**
- **VLESS**, **VMess**, **Trojan**, **Shadowsocks** (SS 2022সহ), **Hysteria2**,
  **TUIC**, **WireGuard**, **Reality** (VLESS-এর security অপশন হিসেবে),
  **Proxy (SOCKS/HTTP একসাথে)**, **সরাসরি SSH** — বিদ্যমান DNSTT+SSH-এর পাশাপাশি
  (Reality আলাদা protocol নয়, VLESS editor-এর TLS অংশে থাকবে)
- **মালিকের সিদ্ধান্ত:** Proxy-গুলো আলাদা আলাদা নয় — একটাই "Proxy" কার্ড/editor
  থাকবে, ভেতরে **Proxy type বদলানো যাবে** (SOCKS / HTTP ড্রপডাউন)।
- **রেফারেন্স (মালিকের পাঠানো, NetMod 4.3.0):** App size ~91 MB (installed)।
  Protocol: VMess, VLess, Socks, Trojan, ShadowsocksR, Shadowsocks2022,
  WireGuard, RAW config (JSON) — সব XRAY core; SSH ও DNSTT+SSH — NATIVE;
  Hysteria2 — NEW। অর্থাৎ NetMod-এ আমাদের তালিকার বাইরে আছে **ShadowsocksR**
  আর **RAW config (JSON)** import; TUIC নেই। Core হিসেবে ওরা Xray ব্যবহার
  করে (Xray-তে Hysteria2/TUIC চলে না — ওটা আলাদাভাবে যোগ করেছে)।
- **মালিকের চূড়ান্ত সিদ্ধান্ত (2026-11-30): NetMod-এ যা যা আছে সব থাকবে** —
  চূড়ান্ত protocol তালিকা: DNSTT+SSH (আছে), SSH (সরাসরি),
  VMess, VLESS (+Reality), Trojan, Shadowsocks (তিন ধরন এক editor-এ),
  Hysteria2, TUIC (আগের বাছাই থেকে), WireGuard, Proxy (Socks/HTTP এক editor-এ),
  RAW config (JSON)।
- **মালিকের সিদ্ধান্ত:** Shadowsocks, ShadowsocksR, Shadowsocks2022 — এই তিনটা
  আলাদা নয়, **একটাই Shadowsocks কার্ড/editor, ভেতরে type বদলানো যাবে**
  (Proxy-র সিদ্ধান্তের মতোই)।
- প্রতিটা নতুন protocol-এর জন্য যা যা লাগবে: Select Protocol স্ক্রিনে কার্ড,
  স্ক্রিনশটের মতো editor (Remarks/Address/Port/Password/Transport/TLS ইত্যাদি),
  Configs-এ সেভ, আসল core দিয়ে Connect (Xray/sing-box জাতীয়), আর বিদ্যমান
  সবকিছুর সঙ্গে মিল: Export/Import, File Lock, Message, QR, Config Tester

### C. অপরিবর্তিত থাকবে
- বিদ্যমান সব ফিচার (DNSTT+SSH, Token, Lock, Message, QR, PlusMenu ইত্যাদি)
  কোনোটাই বাদ যাবে না — নতুন protocol শুধু যোগ হবে।

---

## ক. একদম মিসিং (কোডে কোথাও নেই)

### ১. পুরো Device Token ব্যবস্থা — **সবচেয়ে বড় ঘাটতি**
আসল অ্যাপে প্রতিটা ডিভাইসের নিজস্ব পরিচয়-টোকেন থাকে: `RIVO1-XXXX-XXXX-...`
(৮ গ্রুপ)। নতুন অ্যাপে **"RIVO1" লেখাটাই কোডে কোথাও নেই**। ফলে মিসিং:
- টোকেন তৈরির কোড (DeviceTokenCodec)
- **Device Access স্ক্রিন** (Settings → Access Token Manager → Access token) —
  যেখানে নিজের টোকেন দেখা ও copy করা যায়
- Settings-এ **"Access Token Manager" বিভাগটাই** নেই
- নতুন অ্যাপের কোনো route-ই Device Access-এর জন্য নেই

### ২. Export-এ Recipients (নির্দিষ্ট ডিভাইসের জন্য ফাইল)
টোকেন না থাকায় এই পুরো অংশটাই নেই:
- "Recipients (optional)" কার্ড — অন্য ডিভাইসের টোকেন বসিয়ে ফাইল শুধু ওই
  ডিভাইসের জন্য বন্ধ করে দেওয়া
- টোকেন যাচাই ও error ("Not a valid RIVO token…", "Recipient already added")
- "শুধু বাছাই করা ডিভাইসই খুলতে পারবে" সতর্কবার্তা

### ৩. Import-এ token-ভিত্তিক খোলা ও Access Denied
- "Authorized via this device's access token." সাফল্য-বার্তা নেই
- অন্য ডিভাইসের জন্য বন্ধ ফাইলে **"Access Denied — This RIVO file is not
  authorized for this device."** বার্তা ও পরামর্শ দেখানোর ধারাই নেই
  (আসলে এমন ফাইল নতুন অ্যাপ চিনতেই পারবে না — নিচের খ.১ দেখুন)

---

## খ. আছে কিন্তু আসলটার মতো নয় (আচরণ/গঠনে পার্থক্য)

### ১. .rivo ফাইলের ফরম্যাট আলাদা — **দুই অ্যাপের ফাইল পরস্পর চলবে না**
নতুন অ্যাপ নিজের মতো করে ফরম্যাট বানিয়েছে। আসল RIVO-1-এর সঙ্গে মিল নেই:
- header-এর গঠন ও AAD (integrity বাঁধার) পদ্ধতি আলাদা
- password ছাড়া খোলার "open entry" নেই; recipient entry-এর জায়গাই নেই
- metadata-তে `appVersion` নেই; payload-এ আসল অ্যাপে নেই এমন বাড়তি
  **"message"** field আছে
- (পরিণতি: পুরনো অ্যাপের export করা .rivo ফাইল নতুন অ্যাপে import হবে না —
  মালিকের সিদ্ধান্ত অনুযায়ী এটি গ্রহণযোগ্য।)

### ২. Export-এ password বাধ্যতামূলক (আসলে ঐচ্ছিক)
- আসল: "Password protect" **switch** — বন্ধ রাখলে password ছাড়াই export হয়;
  switch-এর ডিফল্ট Settings-এর "Password-protect exports" থেকে আসে
- নতুন: password **সবসময় দিতেই হয়** ("Every .rivo export is encrypted with
  your password")। Settings-এ "Password-protect exports" toggle থাকলেও
  Export স্ক্রিন সেটা পড়েই না — মানে ওই setting কার্যত মৃত

### ৩. Export স্ক্রিনে বাড়তি দুটি field
- আলাদা **Filename** field (আসলে ফাইলের নাম title থেকেই নিজে বানানো হয়)
- **Message** field (আসল অ্যাপে এমন কিছু নেই; ফাইলের payload-তেও ঢুকে যায়)

### ৪. নিচের বারের + বোতামে বাড়তি মেনু (মালিকের সিদ্ধান্তের বিপরীত)
- আসল (অনুমোদিত ডিজাইন): + চাপলেই সরাসরি **Add VPN — Select Protocol** পর্দা
- নতুন: + চাপলে আগে **PlusMenu** নামে অতিরিক্ত পর্দা আসে (Custom / Import /
  Export — ৩ অপশন), সেখান থেকে Custom বেছে তবেই Select Protocol
  (Configs পর্দার ভাসমান + ঠিকভাবেই সরাসরি যায়)
- Import/Export ওই PlusMenu থেকেও যাওয়া যায় — আসল ডিজাইনে এসব অপশন শুধু
  Configs/Settings-এর নিজের জায়গা থেকে যাওয়ার কথা

### ৫. Export-এর আগে বাড়তি ধাপ
`export-select` নামে আলাদা config-বাছাই স্ক্রিন আছে (আসল অ্যাপে বাছাই কাজটা
Configs-এর multi-select দিয়েই হয়, Export স্ক্রিনে আলাদা ধাপ নেই)।

### ৬. ছোট কপি (লেখা) পার্থক্য
- Import error: নতুনে "This is not a valid RIVO file." — আসলে পুরোটা
  "This is not a valid RIVO file (bad magic, structure or payload)."

### ৭. compileSdk 36 (আসলে 34)
targetSdk ঠিক 34 আছে; শুধু compileSdk বেশি — বড় সমস্যা নয়, তবু পার্থক্য।

---

## গ. অবকাঠামো / চালানোর অবস্থা

### ১. dnstt binary নেই — আসল tunnel চলবে না
`app/src/main/jniLibs/` ফোল্ডারটাই নেই, কোনো ABI-র `libdnsttclient.so` নেই।
Binary খোঁজার কোড ঠিকঠাক আছে (না পেলে সৎ error দেখাবে), কিন্তু binary ছাড়া
ফোনে **সত্যিকারের DNSTT connect কখনো সফল হবে না**। (জানা সীমাবদ্ধতা — মাস্টার
prompt-এও বলা ছিল binary বাইরে থেকে দিতে হবে।)

### ২. CI দুইবারই fail — compile প্রমাণিত নয়
নতুন repo-র GitHub Actions-এর দুটো run-ই **"Set up Android SDK"** ধাপে
fail করেছে — compile/test ধাপ পর্যন্ত পৌঁছায়ইনি। মানে কোড সত্যিই compile
হয় কিনা এখনো কোথাও প্রমাণ হয়নি। (এটা অ্যাপের ফিচার-ঘাটতি নয়, CI সেটআপের
সমস্যা — তবে ঠিক না করলে প্রতিটা পরিবর্তনে অন্ধকারে থাকতে হবে।)

---

## ঘ. যা ঠিকঠাক আছে (যাচাইকৃত — এগুলো নিয়ে চিন্তা নেই)

- **Home**: top bar, status কার্ড (৭ অবস্থার লেখা), glowing ring, selected
  config, ৪ stat tile, live graph, connection details, recent, logs shortcut
- **Configs**: sort (৩ রকম), search, ★ Favorites, multi-select
  (export/move/delete), Auto Best dialog, detail sheet (Set active / Test
  connection — "Reachable — handshake N ms" সহ), Collections tab
- **Add VPN (Select Protocol)** স্ক্রিন: Available ব্যাজ, নোট, Next বোতাম ✓
- **Editor**: ছয়টা প্রধান field ঠিক ক্রমে + Advanced Settings (SSH Port,
  transport chips, DoH URL, fingerprint, keep-alive, timeout, private key)
- **Tools**: ১২টাই আছে; Config Tester-এর ১১ ধাপের কাঠামো আছে; NetworkTools-এ
  আসল network কোড (DNS packet নিজে বানানো সহ)
- **Settings**: বেশিরভাগ বিভাগ ও ডিফল্ট মান ঠিক (Kill switch, SSID নিয়ম,
  export expiry সহ) — শুধু Access Token Manager বিভাগ নেই (ক.১)
- **History / Logs** (level filter + search সহ) **/ About** (Telegram
  Channel t.me/ItsRivo সহ) **/ PerApp / Split / Collections** — আছে
- **ভেতরের কাঠামো**: রঙের palette হুবহু, JSch SSH, TUN relay (IPv4/ICMP
  unreachable সহ), kill switch logic, encrypted storage, ৯টা unit test ফাইল
- **Manifest**: permission ও .rivo deep link (VIEW/SEND/rivo://import) আছে

---

## সারসংক্ষেপ (অগ্রাধিকার অনুযায়ী ঠিক করার ক্রম)

| # | বিষয় | ধরন |
|---|---|---|
| ১ | Device Token + Device Access স্ক্রিন + Settings বিভাগ | পুরোপুরি মিসিং |
| ২ | Export-এ Recipients অংশ | পুরোপুরি মিসিং (১-এর উপর নির্ভরশীল) |
| ৩ | .rivo ফরম্যাট আসল RIVO-1-এর সঙ্গে মেলানো (নইলে দুই অ্যাপের ফাইল চলবে না) | বড় পার্থক্য |
| ৩ | Export password ঐচ্ছিক করা + Settings-এর ডিফল্ট মানা | আচরণের পার্থক্য |
| ৪ | dnstt binary (jniLibs) — বাইরে থেকে দিতে হবে | অবকাঠামো |
| ৫ | CI-র Android SDK ধাপ ঠিক করা (compile প্রমাণের জন্য) | অবকাঠামো |
| ৬ | বাড়তি Filename/Message field ও export-select ধাপ, ছোট কপি, compileSdk | ছোট পার্থক্য |

> দ্রষ্টব্য: (ক) নিচের বারের +-এর PlusMenu মালিকের নিজের নতুন ডিজাইন, (খ) .rivo
> ফরম্যাট পুরনো অ্যাপের (RIVO-1) সঙ্গে না মিললেও চলবে, কারণ পুরনো অ্যাপ আর
> ব্যবহার হবে না — দুটোই ঠিক করার তালিকা থেকে বাদ।

---

## ঙ. Export / Import বিস্তারিত যাচাই (স্ক্রিন ধরে ধরে, ২০২৬-১১-৩০)

ExportScreen.kt (৫১৯ লাইন) ও ImportDialogHost.kt (৩৬৭ লাইন) পুরো পড়ে মেলানো।

### Export — যা মিসিং
1. **Recipients (optional) অংশ পুরোপুরি নেই** — নির্দিষ্ট ডিভাইসের RIVO1 টোকেন
   বসিয়ে ফাইল শুধু ওই ডিভাইসের জন্য বন্ধ করার সুবিধা (টোকেন ব্যবস্থাই নেই, ক.১)।
2. **Password protect switch নেই** — password সবসময় বাধ্যতামূলক। আসল অ্যাপে
   switch বন্ধ রাখলে password ছাড়াও export হয়।
3. **Settings-এর "Password-protect exports" ডিফল্ট মানা হয় না** — Export
   স্ক্রিন শুধু `exportExpiryDays` পড়ে, `exportPasswordProtection` পড়েই না
   (Settings-এর toggle-টা কার্যত মৃত)।
4. Recipients থাকলে দেখানো সতর্কবার্তা ("Only the selected devices will be
   able to decrypt…") — recipients না থাকায় এটাও নেই।

### Export — যা আছে (ঠিকঠাক)
- Target অনুযায়ী তালিকা ও label (all / ids: / collection:), "Resolving
  selection…", খালি হলে "Nothing to export — …"
- অন্তর্ভুক্ত config-এর তালিকা (সর্বোচ্চ ৮ + "…and N more") + protocol badge
- File title (ডিফল্ট: একটা config হলে তার নাম; খালি রাখলে "Rivo export")
- Expiry chips (Never/7/30/90/365), ডিফল্ট Settings থেকে আসে
- CreateDocument সেভ picker, "Encrypting…" অবস্থা, সফল হলে "Saved <file>
  (N KB)" + আগের স্ক্রিনে snackbar, ব্যর্থ হলে "Export failed: …"
- বাড়তি (আসলে নেই, ক্ষতিকর নয়): আলাদা Filename field, "Message from RIVO"
  field, সেভ বাতিল করলে আলাদা বার্তা

### Import — যা মিসিং
1. **Access Denied ধারা নেই** — অন্য ডিভাইসের জন্য restricted ফাইল বোঝার/
   দেখানোর ব্যবস্থা নেই (recipients না থাকারই ফল)।
2. **"Authorized via this device's access token."** সাফল্য-বার্তা নেই।
3. ছোট কপি পার্থক্য: "This is not a valid RIVO file." — আসলে "(bad magic,
   structure or payload)" অংশসহ; নতুনে তার বদলে প্রযুক্তিগত কারণ (reason)
   ছোট লেখায় ব্যবহারকারীকে দেখানো হয়।

### Import — যা আছে (ঠিকঠাক)
- Root-level dialog, ফাইলের queue (একটার পর একটা), picker/VIEW/SEND/deep link
- "Reading file…" (বন্ধ করা যায় না), পড়া না গেলে "Could not read the
  selected file."
- Password dialog: "Password-protected file", ৬ অক্ষরের কমে error, Unlock
- সাফল্য: “title”, "Unlocked with password." (নতুন অ্যাপে সব ফাইলই password-
  সুরক্ষিত বলে সবসময় এটাই দেখায় — নকশা অনুযায়ী ঠিক), Imported তালিকা
  (সর্বোচ্চ ৬ + "…and N more"), "N duplicate(s) skipped", "File expiry: …"
- সব failure বার্তা হুবহু: Incorrect password / integrity / expired / empty /
  no configurations / newer version
- Duplicate চেনা ও ফাইলের ভেতরের পুনরাবৃত্তি বাদ — আছে
- মেয়াদ যাচাই decrypt-এর আগেই হয় — আছে

---

## আপডেট (2026-11-30) — চতুর্থ রাউন্ড প্রয়োগ, PR #1 মার্জ (main `da5392f`)

**হয়ে গেছে:** sing-box (libbox) CI ধাপ ৪ ABI-তেই পাস; ১১ protocol-এর কোড,
minSdk 23, test/lint ধাপ আলাদা — সব main-এ।

**CI এখনো fail — "Run unit tests"-এ ৬টা test fail (annotations থেকে নিশ্চিত):**
1. 🔴 **আসল বাগ:** `LockedAndMigrationRobolectricTest` — "migration from 3 to 5
   was required but not found" → DB v3 ব্যবহারকারীর আপগ্রেডে সমস্যা হতে পারে
   (MIGRATION_3_4 পথ নেই/চেইন ভাঙা)। সবার আগে ঠিক করা জরুরি।
2. `RivoPersistence...manifest` test: minSdk 24 আশা করে, এখন 23 — পুরনো test
   হালনাগাদ বাকি (মালিকের সিদ্ধান্তেই 23, test ঠিক করলেই হবে)।
3. `SelectProtocolUiRobolectricTest` ×৩: "Failed to inject touch input" —
   Robolectric-এ কার্ড স্ক্রল/ক্লিক সমস্যা (test দিকের)।
4. `PlusFlowRobolectricTest`: "component is not displayed" — নতুন ১১ কার্ডের
   স্ক্রিনে পুরনো flow test মিলছে না।
5. ⚠️ sing-box-এর SHA-256 কোনো ABI-র জন্যই pin করা নেই (warning) — যাচাই
   ছাড়া ডাউনলোড হচ্ছে; pin করা বাকি।

**যাচাই বাকি:** সম্পূর্ণ সবুজ CI (lint+APK ধাপ এখনো পৌঁছায়নি), ফোনে টেস্ট।

---

## আপডেট (2026-11-30) — 🎉 CI সম্পূর্ণ সবুজ (run `46599668373`, PR #2 মার্জ)

- **TEST TOTALS: 97 tests, 0 failed, 1 skipped (19 classes) — PASSED**
- আগের ৬টা fail-ই ঠিক হয়েছে (migration 3→5 পথসহ), lint+APK ধাপও পাস
- Per-ABI split APK (debug): arm64 **54.3 MB**, armeabi-v7a **55.2 MB**,
  x86_64 **57.3 MB**, x86 **57.8 MB** (দুটো coreসহ; release আরও ছোট হবে)
- ছোট বাকি: sing-box SHA-256 এখনো pin হয়নি (warning মাত্র) — পরে pin করা ভালো

**এখন একমাত্র বাকি: ফোনে আসল Connect test** — DNSTT+SSH ও প্রতিটা নতুন
protocol আসল সার্ভার দিয়ে মালিকের হাতে যাচাই। এটা ছাড়া "কাজ করে" বলা যাবে না।
