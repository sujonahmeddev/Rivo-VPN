# Rivo VPN — সম্পূর্ণ অ্যাপ তালিকা (AI Studio দিয়ে হুবহু পুনর্নির্মাণের ভিত্তি)

> এই ফাইলটি বর্তমান অ্যাপের (v1.1.4) প্রতিটি ফিচার, পর্দা, UI উপাদান ও আচরণের
> যাচাইকৃত তালিকা। মাস্টার prompt এই তালিকা থেকেই লেখা হবে।

## ১. অ্যাপ পরিচয়

| বিষয় | মান |
|---|---|
| নাম | Rivo VPN |
| Package ID | `app.rivo.vpn` |
| বর্তমান version | 1.1.4 (versionCode tag থেকে: v1.1.4 → 10104) |
| সর্বনিম্ন Android | 7.0 (API 24) |
| Target/Compile SDK | 34 |
| ভাষা | শুধু ইংরেজি |
| Developer | sujonahmeddev |
| GitHub | https://github.com/sujonahmeddev/Rivo-VPN |
| Telegram Channel | https://t.me/ItsRivo (UI-তে শুধু "Telegram Channel" লেখা) |
| Contact Developer | https://t.me/RivoDev (UI-তে শুধু "Contact Developer" লেখা) |
| License | Apache-2.0 |
| আইকন | সব density-তে PNG launcher icon (ic_launcher / round) |

**একমাত্র প্রোটোকল: DNSTT + SSH।** অন্য সব প্রোটোকল (VMess/VLESS/Trojan/SS/WG/OpenVPN/Hysteria2/proxy ইত্যাদি) স্থায়ীভাবে মুছে ফেলা হয়েছে — ইঞ্জিন, UI, parser সবসহ।

## ২. প্রযুক্তি (Tech stack)

- Kotlin, Jetpack Compose + Material 3 (single-activity, `MainActivity`)
- Navigation Compose 2.8.2; হাতে-বানানো DI (`AppGraph`, `RivoApplication`-এ) — Hilt নেই
- Room 2.6.1 (DB v3), DataStore Preferences (সেটিংস), kotlinx.serialization (JSON)
- SSH: JSch 0.1.55 (pure Java)
- dnstt client: Go দিয়ে source থেকে build (CI-তে, নিচে দেখুন)
- AGP 8.5.2, JVM target 17, R8 minify শুধু release-এ
- কোনো analytics/account/tracking নেই; `allowBackup=false`

## ৩. Navigation মানচিত্র

নিচের বার (শুধু ৪টা tab পর্দায় দেখায়): **Home · Configs · (মাঝখানে গোল + বোতাম) · Tools · Settings**

+ বোতাম (নিচের বারের মাঝখানেরটা এবং Configs পর্দার ভাসমান + দুটোই) = সরাসরি
**Add VPN (Select Protocol)** পর্দা (§৪.২ক) — আগের Quick Actions bottom sheet আর নেই।
Import / Export / New Collection আগের জায়গাতেই আছে (Configs পর্দা, Collections tab,
ফাইল খোলা) — শুধু + থেকে যাওয়ার পথটা বদলেছে (পরিবর্তনের খাতা §১০ দেখুন)।

সব পর্দা (route):
- Tab: `home`, `configs`, `tools`, `settings`
- Push: `add-vpn` (Select Protocol), `dnstt-ssh` (config editor), `export/{target}`,
  `collection/{id}`, `tool/{toolId}`, `per-app`, `split-tunneling`, `device-access`,
  `logs`, `history`, `about`

বাইরের প্রবেশপথ: `.rivo` ফাইল file manager থেকে খোলা (VIEW intent), অন্য অ্যাপ থেকে share (SEND),
`rivo://import` deep link — তিনটেই import sheet খোলে।

## ৪. পর্দা অনুযায়ী ফিচার

### ৪.১ Home
- উপরের বার: বেগুনি gradient বাক্সে সাদা "R", "Rivo VPN" (letterspacing 2), নিচে ছোট লেখা
  "Private · Encrypted · Fast"; ডানে ঘণ্টা আইকন (connection fail হলে লাল বিন্দু; চাপলে Logs) ও
  প্রোফাইল আইকন (চাপলে Settings tab)
- Error banner (শুধু FAILED অবস্থায়): গোলাপি পটভূমি, warning আইকন, পুরো error লেখা, × দিয়ে বন্ধ
- Status glass card: রঙিন status dot + বড় অবস্থা-লেখা + নিচে ছোট বিবরণ + ডানে protocol badge
  - Disconnected / "Tap the ring to connect"
  - Establishing tunnel… / "Authenticating and negotiating keys"
  - Protected connection / সার্ভারের host
  - Reconnecting… / "Network changed — rebuilding the tunnel"
  - Disconnecting… / "Closing sessions and flushing state"
  - Connection failed / "Tap the ring to try again"
  - Kill switch — traffic blocked / "Tunnel down — tap the ring to reconnect, or disconnect to release"
- **Glowing Ring Button** (মাঝখানে বড় গোল power বোতাম): ঘূর্ণায়মান sweep animation + pulse;
  রঙ: বেগুনি (disconnected/connecting), সবুজ (connected), হলুদাভ (reconnecting), লাল (failed/blocked);
  মাঝে power আইকন + লেখা: CONNECT / LINKING / ACTIVE / RELINKING / CLOSING / RETRY / BLOCKED
- "Selected configuration" সারি (চাপলে Configs): বর্তমান config-এর নাম, না থাকলে "None — import a .rivo file"
- ৪টা stat tile: **Download** (live speed), **Upload**, **Duration** (session timer), **Ping**
- "Live throughput" glass card: live speed graph (line chart) + মোট ↓/↑ bytes
- "Connection details" card: Public IP (copy বোতামসহ), Protocol, Server, Ping/latency, MTU
- "Recent connections" তালিকা (সাম্প্রতিক session গুলো: নাম, protocol, সময়কাল, মোট data, তারিখ;
  ✓ সবুজ / ✗ লাল আইকন) + "View all" → History পর্দা
- নিচে "Connection logs" শর্টকাট সারি → Logs পর্দা
- Connect চাপলে: notification permission (Android 13+) → VPN permission dialog → foreground service চালু

### ৪.২ Configs
- শিরোনাম "Configurations" + "N saved · DNSTT + SSH only"
- Sort মেনু: Recently updated / Name (A–Z) / Favorites first
- Auto Best Config বোতাম (✨): সব config যাচাই করে আসল TCP latency (3 বার probe, median) দিয়ে
  সাজায়, কেন winner তা কারণসহ দেখায়, "Connect best" বোতাম; 10 মিনিটের cache; অযোগ্য
  (invalid/expired/unreachable) বাদ
- Multi-select mode: একাধিক বেছে export / collection-এ move / একসাথে delete; "N selected" বার
- Search: name, host, username দিয়ে
- Tabs: **Configs** | **Collections (N)**
- Filter chips: ★ Favorites / All
- প্রতিটা config কার্ড: বামে বেগুনি টাইলে protocol-এর প্রথম ২ অক্ষর ("DN"), নাম, host:port · username,
  "DNSTT + SSH" badge, মেয়াদ থাকলে expiry লেখা (মেয়াদ শেষ হলে লাল), ♥ favorite বোতাম,
  ⋮ মেনু: Details / Rename / Duplicate / Export / Delete; সক্রিয় config-এ সবুজ "ACTIVE" ট্যাগ
- কার্ড চাপলে নিচ থেকে detail sheet: সব তথ্য (password ও secret extras "••••••••" মাস্ক করা),
  "Built-in DNSTT + SSH engine available" ✓, বোতাম: **Set active** / **Export** /
  **Test connection** (আসল engine দিয়ে 12 সেকেন্ডের মধ্যে handshake পরীক্ষা, ফলাফলে latency ms) /
  **Duplicate** / **Delete**; Rename ও Delete-এ confirm dialog
- খালি অবস্থায়: "No configurations yet" + **Import .rivo** বোতাম + "Create custom configuration" লিংক
- ভাসমান গোল **+** বোতাম (নিচে ডানে) → Add VPN (Select Protocol) পর্দা (§৪.২ক)
- Collections tab: রঙসহ collection তালিকা ("+ New collection", নাম+রঙ বেছে তৈরি), প্রতিটিতে
  config সংখ্যা, export/rename/delete; collection খুললে ভেতরের config তালিকা (CollectionDetail)

### ৪.২ক Add VPN — Select Protocol (নতুন পর্দা, + বোতাম থেকে)
- উপরে: বামে back arrow, মাঝে "Add VPN", ডানে বেগুনি গোল "?" (help) আইকন
- সাজানো হেডার: হালকা world map-এর উপর বেগুনি gradient ঢাল (shield) যার মাঝে সাদা "+",
  চারপাশে orbit বলয় ও বিন্দু
- বড় শিরোনাম "Select Protocol", নিচে "Choose a protocol to add a new VPN configuration"
- Protocol কার্ড (একটাই): উপরে-বামে ছোট বেগুনি "Available" ব্যাজ, বেগুনি টাইলে সাদা
  terminal (`>_`) আইকন, "**DNSTT + SSH**", নিচে "Fast & Secure Connection",
  ডানে বাছাই করা (ভরা বেগুনি) radio চেনাশোনা
- হালকা বেগুনি নোট বাক্স (lightbulb আইকন): "More protocols will be available in future updates."
- নিচে পুরো চওড়া বেগুনি gradient pill বোতাম "**Next >**" → DNSTT + SSH Configuration পর্দা
- নিচের দিকে হালকা বেগুনি wave সাজসজ্জা (পুরো অ্যাপের design ভাষার অংশ)

### ৪.৩ DNSTT + SSH Configuration (config editor, নতুন সাজ)
- উপরে: বামে back arrow (আগের Cancel-এর বদলে), মাঝে দুই লাইনের শিরোনাম
  "DNSTT + SSH / Configuration", ডানে বেগুনি গোল "?" আইকন (DNS Address-এর ব্যাখ্যা dialog)
- বেগুনি wave হেডারের উপর protocol কার্ড: বেগুনি টাইলে terminal আইকন, "**DNSTT + SSH**",
  নিচে "Configure your server details"
- Field কার্ডগুলো: সাদা, গোল কোণ, বামে বেগুনি আইকন, গাঢ় label-এর নিচে ধূসর placeholder।
  প্রধান field ঠিক ছয়টা (মালিকের reference ছবি অনুযায়ী, এই ক্রমে):
  1. **Remarks** (pencil আইকন; placeholder "e.g. My SSH Server")
  2. **DNS address** (globe আইকন; default `8.8.8.8`; ডানে "?" help আইকন → ব্যাখ্যা dialog)
  3. **Nameserver** (placeholder "ns.example.com")
  4. **Public key** (64 hex digit, monospace; শুধু hex অক্ষর ঢুকতে পারে)
  5. **Username** (person আইকন; "Enter username")
  6. **Password** (lock আইকন; ডানে চোখ show/hide; "Enter password")
- **Advanced Settings (Optional)** — gear আইকনসহ খোলা-যায় এমন সারি (chevron); ভেতরে:
  SSH Port (default 22), DNS transport chips (**UDP :53** / **DoT :853** / **DoH (HTTPS)**),
  DoH URL (default https://dns.google/dns-query, শুধু DoH বাছলে দেখায়),
  Host key fingerprint (optional, SSH key pinning), Keep-alive (30s), Timeout (15s),
  Private key (optional, PEM, একাধিক লাইন)
- সেভ: একদম নিচে পুরো চওড়া বেগুনি gradient বোতাম "**Save Configuration**" (save আইকনসহ);
  উপরে আলাদা Cancel/Save আর নেই
- Save চাপলে আসল engine validation: ভুল থাকলে লাল card-এ পয়েন্ট ধরে error তালিকা; সঠিক হলে তবেই সেভ
- নিচে "How it works" ব্যাখ্যা card

### ৪.৪ Tools (2-কলাম grid, মোট ১২টা)
শিরোনামে লেখা: "Real network operations — nothing here is simulated"
1. **IP Lookup** — public IP ও geo তথ্য
2. **Ping Test** — TCP latency, loss, jitter
3. **Speed Test** — download/upload Mbps (আসল data transfer দিয়ে মাপা)
4. **Host Checker** — resolve ও reverse DNS
5. **DNS Lookup** — A, AAAA, MX, NS, TXT records
6. **Port Checker** — port খোলা আছে কিনা
7. **TLS Checker** — certificate chain ও মেয়াদ
8. **Traceroute** — hop-by-hop route
9. **Network Information** — transport, link, addresses
10. **Connection Diagnostics** — end-to-end স্বাস্থ্য পরীক্ষা
11. **Config Tester** — সেভ করা config-এর ১১-ধাপের পরীক্ষা: Syntax → Required fields → Format →
    Cross-field → DNS resolution → Server reachability → Engine initialisation → Handshake →
    Authentication → Tunnel establishment → Traffic forwarding; প্রতিটা PASS/FAIL/WARNING/NOT_TESTED,
    শেষে রায় (verdict) লাইন
12. **JSON Validator** — syntax ও error অবস্থান

### ৪.৫ Settings (বিভাগ অনুযায়ী)
- **General:** Language (শুধু English — dialog-তে সেটাই লেখা), Animations (on), Haptic feedback (on)
- **Connection:** Auto connect (off), Auto reconnect (on, নেটওয়ার্ক বদলালে সর্বোচ্চ ৩ বার চেষ্টা),
  DNS (default 1.1.1.1; পছন্দ: 1.1.1.1 / 1.0.0.1 / 8.8.8.8 / 9.9.9.9 + custom),
  MTU (default 1500; পছন্দ 1500/1420/1280/576 + custom 576–9000),
  Connect timeout (default 10s; 5/10/15/30 + custom 1–120s),
  Per-app routing → PerApp পর্দা, Smart Split Tunneling → Split পর্দা,
  **Kill switch** (off; tunnel অপ্রত্যাশিতভাবে মরলে blocking interface ধরে রাখে — নিচে ৪.৮)
- **Auto-connect rules:** On Wi-Fi (off), On mobile data (off), Selected Wi-Fi networks
  (SSID তালিকা লিখে দেওয়া যায়); নিচে সতর্ক লেখা: অ্যাপ force-stop থাকলে নিয়ম কাজ নাও করতে পারে
- **Config Management:** Import duplicates (একই config import-এ নিজে থেকে skip — তথ্য সারি),
  Password-protect exports (off), Default export expiry (No expiry / 7 / 30 / 90 / 365 দিন)
- **Backup & Restore:** Export configuration backup (.rivo), Restore from backup (.rivo)
- **Access Token Manager:** Access token → Device Access পর্দা (৪.৯)
- **Security:** শুধু তথ্য সারি — Encrypted storage (AES-256-GCM), Transport verification,
  Token honesty note (device token client-side নিয়ন্ত্রণ, DRM নয়)
- **Notifications:** Connection notifications (on), Traffic notifications (off), Error notifications (on)
- **Privacy:** Local data only (তথ্য), Clear connection history, Clear logs, Open log viewer
- **Debug & Diagnostics:** Debug logs, Export diagnostic report (দুটোই Logs পর্দায় যায়)
- **About:** About Rivo VPN (version + Apache-2.0)
- একদম নিচে: "Rivo VPN • sujonahmeddev/Rivo-VPN / No analytics. No accounts. No cloud."

### ৪.৬ About
- অ্যাপের বর্ণনা অনুচ্ছেদ ("open-source VPN client… always tells you the truth…")
- **Developer & community:** Telegram Channel (Send আইকন; "Announcements and release news"),
  Contact Developer (Forum আইকন), GitHub repository, Issues লিংক; "Independent developer…" নোট
- **Supported protocols:** "The one protocol this app runs" — DNSTT + SSH; অন্য সব স্থায়ীভাবে সরানো
- **Privacy & terms:** Privacy Policy ও Terms of Service চাপলে dialog-এ স্থানীয় সারসংক্ষেপ
  (কোনো hosted URL নেই — মিথ্যা লিংক দেখানো হয় না), Apache License 2.0 লিংক
- **Open source licenses:** Kotlin & Jetpack Compose (Apache-2.0), dnstt (CC0-1.0/public domain),
  JSch 0.1.55 (BSD-style), kotlinx.coroutines/serialization (Apache-2.0), Room/DataStore (Apache-2.0)
- Version সবসময় installed package থেকে পড়া (hardcode নয়)

### ৪.৭ History
- সব পুরনো session-এর তালিকা: config নাম, protocol, host, শুরু সময়, সময়কাল, ↑/↓ bytes, ফলাফল
  (SUCCESS / FAILED / STOPPED); উপরে "N sessions"; Clear history (confirm dialog)

### ৪.৮ Logs
- Live log তালিকা (সময়, level, tag, বার্তা), "Filter logs…" search, মোট সংখ্যা,
  Clear all (confirm), share/export ("RIVO logs"); password জাতীয় তথ্য লগে যাওয়ার আগেই মাস্ক (Redactor)

### ৪.৯ Per-app routing ও Smart Split Tunneling
- PerApp: mode বাছাই — **Exclude** (বাছাই করা অ্যাপ tunnel-এর বাইরে) / **Include** (শুধু বাছাই
  করা অ্যাপ tunnel দিয়ে); ইনস্টল করা সব অ্যাপের search-যোগ্য তালিকা checkboxসহ (আইকন+নাম);
  "Applied the next time the tunnel is established"
- Split পর্দা: একই সেটিংসের visual overview — বর্তমান mode ("All apps" / "Selected apps only (N)" /
  "Excluded apps (N)"), OPEN status, "Choose apps" → PerApp পর্দা

### ৪.১০ Device Access
- এই ডিভাইসের **RIVO access token** (ফরম্যাট `RIVO1-XXXX-XXXX-…`, ৮ গ্রুপ), fingerprint (ছোট আকারে),
  token copy করার সুবিধা, ব্যাখ্যা: recipient-restricted .rivo ফাইল খুলতে এই token লাগে

### ৪.১১ Export (.rivo তৈরি)
- কী export হচ্ছে তার তালিকা (single config / multi-select / collection / সব)
- Title field (default "Rivo export")
- **Password protect** switch + password (কমপক্ষে ৬ অক্ষর)
- **Recipient restriction:** অন্য ডিভাইসের RIVO1- token বসালে শুধু ওই ডিভাইসই খুলতে পারবে
  (একাধিক token যোগ করা যায়; সতর্ক লেখা: নিজের token-ও যোগ না করলে নিজেও খুলতে পারবেন না)
- Expiry (Settings-এর default অনুযায়ী/বাছাই) → "Export .rivo" বোতাম → system share/save

### ৪.১২ Import (sheet + ফাইল খোলা)
- প্রবেশ: Configs-এর খালি অবস্থার "Import .rivo" বোতাম, Settings → Restore, .rivo ফাইলে tap, share, `rivo://import`
- ধাপগুলো দেখায়: Reading file… → password লাগলে "Password-protected file" dialog (ভুল হলে error) →
  "Import complete": কোন config এলো (সর্বোচ্চ ৬টা নাম + "…and N more"), duplicate skip সংখ্যা,
  expiry তারিখ; recipient মিললে "Authorized via this device's access token", password দিয়ে খুললে
  "Unlocked with password"; Access Denied হলে আলাদা লাল বার্তা:
  "Access Denied — This .rivo file is not authorized for this device."
- একই config (protocol+host+port+user+অন্যান্য মিল) import-এ নিজে থেকে skip

## ৫. UI / Design system

- **একটাই light theme** (dark mode ইচ্ছা করে নেই): সাদা + বেগুনি glassmorphism
- রঙ (hex): Background `#F8F7FC`, Card `#FFFFFF`, PrimaryPurple `#7950E8`,
  SecondaryPurple `#A78BFA`, SoftPurple `#EEE8FF`, Border `#E9E2F7`, PrimaryText `#211A31`,
  SecondaryText `#817A91`, Success `#16A36A`, Error `#E5485D`, Warning `#E8A33A`,
  PrimaryPurpleDark `#5B32C9`, PrimaryPurpleLight `#B9A3FF`
- Primary gradient: `#7950E8 → #A78BFA` (বোতাম, logo বাক্স, ring)
- GlassCard: সাদা আধা-স্বচ্ছ, 24dp গোল কোণ, হালকা বেগুনি ছায়া, 1dp সাদা border;
  SolidCard: 20dp গোল, `#E9E2F7` border
- Protocol badge: ছোট বেগুনি-পটভূমির pill-এ "DNSTT + SSH"
- Status dot: অবস্থা অনুযায়ী রঙ (ধূসর/বেগুনি/সবুজ/হলুদাভ/লাল)
- ভাগ করা উপাদান: GlassCard, ProtocolBadge, StatusDot, DetailRow, EmptyState, SpeedGraph,
  GlowingRingButton, NewCollectionDialog, QuickActionsSheet
- Typography: Material 3 default; শিরোনাম ExtraBold/Black, section label ছোট বেগুনি-ধূসর
- সব icon: Material Icons (Filled)
- Bottom sheet গুলো সাদা, উপরে 26–30dp গোল কোণ

## ৬. ভেতরে যেভাবে কাজ করে (ইঞ্জিন)

1. **dnstt client (native):** CI প্রতিটা build-এ `github.com/samanajd2/dnstt`-এর pinned commit
   (`b2e9bbc…`) source tarball নামিয়ে SHA-256 মিলিয়ে (`bfaf9199…3754`) Go দিয়ে ৪টা ABI-র
   জন্য compile করে: arm64-v8a, armeabi-v7a (NDK clang, cgo), x86_64, x86।
   ফল `libdnsttclient.so` নামে jniLibs-এ; `useLegacyPackaging=true` বলে install-এর সময়
   `nativeLibraryDir`-এ extract হয়ে executable হয়। APK-তে না থাকলে অ্যাপ মিথ্যা না বলে
   "not available on this device (processor type: …)" error দেখায়।
2. **চালু:** `dnstt-client -udp|-dot|-doh <resolver> -pubkey <64hex> <nameserver-domain> 127.0.0.1:<free port>`
   — transport অনুযায়ী পতাকা বদলায় (UDP :53 / DoT :853 / DoH URL)।
3. **SSH স্তর:** JSch দিয়ে 127.0.0.1-এর ওই port-এ SSH (user/password অথবা PEM key),
   host key fingerprint pinning থাকলে যাচাই; keep-alive ও timeout config থেকে।
4. **TUN relay (userspace):** VPN service TUN খোলে — ঠিকানা `10.77.0.2/32`, route `0.0.0.0/0`,
   MTU settings থেকে, DNS = settings-এর resolver (না পেলে 1.1.1.1), `setBlocking(true)`;
   raw IPv4 packet পড়ে TCP flow গুলো SSH `direct-tcpip` channel দিয়ে পাঠায়, DNS (UDP 53)
   relay করে; **সীমাবদ্ধতা (ইচ্ছাকৃত, documented): IPv4 শুধু, non-DNS UDP-তে ICMP unreachable,
   IPv6 relay হয় না।**
5. **Kill switch:** tunnel অপ্রত্যাশিতভাবে মরলে blocking TUN ধরে রাখে (status BLOCKED,
   কোনো traffic বাইরে যায় না) — এটি app-level; OS lockdown-এর জন্য Android-এর
   "Block connections without VPN" আলাদাভাবে চালু করতে হয় (Settings-এ লেখা আছে)।
6. **আচরণ:** নেটওয়ার্ক বদলালে auto-reconnect (সর্বোচ্চ ৩ বার), প্রতি সেকেন্ডে speed/bytes
   sampling → Home graph ও notification; session শেষে History-তে রেকর্ড; সব ঘটনা Logs-এ।
7. **Auto connect:** app launch ও boot (BootReceiver)-এ শেষ config দিয়ে connect;
   Wi-Fi/mobile/SSID নিয়ম AutoConnectRules দিয়ে (process বেঁচে থাকলে)।

## ৭. ডেটা ও ফাইল ফরম্যাট

- **VpnConfig:** id, name, protocol (শুধু DNSTT), host (= DNS resolver ঠিকানা), port (53),
  username, password, createdAt/updatedAt, expiresAt (nullable), favorite, comment,
  collectionId, extras (map: nameserver, publicKey, sshPort, dnsTransport, dohUrl,
  hostKeyFingerprint, keepAlive, timeout, privateKey)
- **স্থানীয় DB (Room v3):** `configurations` (password ও extras AES-256-GCM-এ encrypted —
  CredentialCipher, device seed থেকে key), `collections` (name+color), `connection_history`,
  `connection_logs`
- **Settings:** DataStore `rivo_settings` (defaults §৪.৫-এ)
- **.rivo ফরম্যাট (RIVO-1 binary):** magic "RIVO" + version 1 + flags (password / recipients / expiry),
  PBKDF2-HMAC-SHA256 (120,000 iterations, প্রতি ফাইলে আলাদা salt), AES-256-GCM
  (header-সহ পুরোটা AAD দিয়ে বাঁধা), metadata JSON (title, তারিখ, config সংখ্যা) plaintext,
  payload-তে সব config-এর JSON (`rivo/1` schema); সর্বোচ্চ ফাইল 32 MiB; password কমপক্ষে ৬ অক্ষর
- **Device token:** `RIVO1-` + HMAC-SHA-256 থেকে নেওয়া ১৬ byte, ৮ গ্রুপে hex
  (`RIVO1-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX`) — ডিভাইসের পরিচয় থেকে তৈরি,
  recipient-restricted ফাইল শুধু তালিকাভুক্ত token-এর ডিভাইসে খোলে

## ৮. Permission

INTERNET, ACCESS_NETWORK_STATE, ACCESS_WIFI_STATE, CHANGE_NETWORK_STATE, FOREGROUND_SERVICE,
FOREGROUND_SERVICE_SPECIAL_USE, POST_NOTIFICATIONS, RECEIVE_BOOT_COMPLETED +
ইনস্টল করা অ্যাপের তালিকার জন্য LAUNCHER queries। Location/contacts জাতীয় কিছু নেই।

## ৯. Build ও Release (CI)

- GitHub Actions: dnstt source build → unit tests → lint → debug APK যাচাই (৪ ABI payload) →
  release APK (payload extractable কিনা + apksigner যাচাই) → artifact
- Tag `vX.Y.Z` দিলে: version নাম/কোড tag থেকে, GitHub Release-এ owner key দিয়ে signed APK
- Signing: GitHub Secrets-এর keystore (`RELEASE_KEYSTORE_*`), না থাকলে debug-key fallback
  (কোডে কোনো password/key রাখা নেই)

## ১০. পরিবর্তনের খাতা (মালিকের নির্দেশে যোগ করা)

1. **+ বোতামে নতুন ধারা (Select Protocol):** নিচের বারের + এবং Configs-এর ভাসমান +
   এখন সরাসরি config editor খোলে না। প্রথমে **Add VPN — Select Protocol** পর্দা আসে
   (shield ছবি, "Available" ব্যাজসহ একমাত্র DNSTT + SSH কার্ড,
   "More protocols will be available in future updates." নোট, Next বোতাম),
   Next চাপলে DNSTT + SSH Configuration ফর্ম। আগের Quick Actions bottom sheet
   (Import/Export/New Collection/DNSTT + SSH) বাদ — ওই কাজগুলো Configs পর্দার
   নিজের জায়গা থেকে আগের মতোই হয়।
2. **Editor-এর নতুন সাজ (মালিকের দেওয়া ছবি অনুযায়ী):** উপরে back arrow +
   দুই লাইনের "DNSTT + SSH Configuration" শিরোনাম + "?" আইকন; বেগুনি wave হেডারে
   protocol কার্ড; আইকনসহ field কার্ড (Remarks ✎, Address 🌐, Port, Username,
   Password); নিচে বড় gradient "**Save Configuration**" বোতাম (উপরের Cancel/Save বাদ)।
3. **Field মিল (মালিকের সিদ্ধান্ত):** ছবির **Address = DNS Address** (resolver,
   default 8.8.8.8), **Port = SSH Port** (default 22)। **Nameserver** ও
   **Public Key** প্রধান তালিকা থেকে সরে **Advanced Settings (Optional)**-এর ভেতরে
   গেছে — তবে দুটোই আগের মতোই বাধ্যতামূলক (খালি রাখলে সেভ হবে না)।
   ডেটা মডেল (VpnConfig) অপরিবর্তিত — শুধু কোন field কোন পর্দার কোথায় বসে তা বদলেছে।
   → **পরের এন্ট্রি (৪) দিয়ে এই সিদ্ধান্ত বদলে গেছে।**
4. **আসল ছয়টা field-ই প্রধান (মালিকের reference ছবি, এন্ট্রি ৩ বাতিল):** DNSTT + SSH
   ফর্মের প্রধান field ছয়টাই — **Remarks, DNS address (8.8.8.8, "?" help সহ),
   Nameserver (ns.example.com), Public key, Username, Password** — নকশা-ছবির
   Address/Port প্রধান field হিসেবে থাকছে না; SSH Port আগের মতোই Advanced-এর ভেতরে।
   পর্দার সাজ আগের design ছবির মতোই (wave হেডার, আইকন field কার্ড, নিচে
   Save Configuration বোতাম)।
