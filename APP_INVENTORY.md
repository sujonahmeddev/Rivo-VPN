# Rivo VPN — সম্পূর্ণ অ্যাপ স্পেসিফিকেশন (AI দিয়ে হুবহু পুনর্নির্মাণের ভিত্তি)

> এই ফাইলটি বর্তমান অ্যাপের (v1.1.4) প্রতিটি ফিচারের **কাজ, আচরণ, ইন্টারঅ্যাকশন,
> স্টেট, কপি (হুবহু ইংরেজি লেখা), validation, এরর মেসেজ ও ডেটা-প্রবাহের** যাচাইকৃত
> বিবরণ। শুধু "কী আছে" নয় — "কোনটা চাপলে কী হয়, কোন অবস্থায় কী দেখায়, ডেটা
> কোথা থেকে আসে কোথায় যায়" — সব এখানে। মাস্টার prompt এই ফাইল থেকেই লেখা হবে।
> UI-র সব লেখা ইংরেজিতে হুবহু যেমন আছে তেমন দেওয়া হলো।

---

## ০. AI-এর জন্য পড়ার নিয়ম

1. অ্যাপটি **হুবহু** বানাতে হবে — একই ফিচার, একই আচরণ, একই লেখা, একই রঙ।
2. একমাত্র প্রোটোকল **DNSTT + SSH**। অন্য কোনো প্রোটোকল যোগ করা যাবে না।
3. কোনো fake/simulated আচরণ নয়: যা সত্যিকারে কাজ করে না, তা error দেখায়।
4. §১০-এ মালিকের অনুমোদিত পরিবর্তনগুলো পুরনো আচরণের উপর প্রাধান্য পায়।

## ১. অ্যাপ পরিচয়

| বিষয় | মান |
|---|---|
| নাম | Rivo VPN |
| Package ID | `app.rivo.vpn` |
| বর্তমান version | 1.1.4 (versionCode 10104) |
| সর্বনিম্ন Android | 7.0 (API 24) |
| Target/Compile SDK | 34 |
| UI ভাষা | শুধু ইংরেজি |
| Developer | sujonahmeddev |
| GitHub | https://github.com/sujonahmeddev/Rivo-VPN |
| Telegram Channel | https://t.me/ItsRivo (UI-তে URL দেখায় না, শুধু "Telegram Channel" লেখা) |
| Contact Developer | https://t.me/RivoDev (UI-তে শুধু "Contact Developer" লেখা) |
| License | Apache-2.0 |
| আইকন | সব density-তে PNG launcher icon (`ic_launcher` + round) |
| Backup | `allowBackup=false` — Android backup-এ ডেটা যায় না |
| Analytics/Account | নেই। কোনো tracking, account, cloud নেই। |

## ২. প্রযুক্তি (Tech stack)

- Kotlin, Jetpack Compose + Material 3, single-activity (`MainActivity`)
- Navigation Compose 2.8.2; হাতে-বানানো DI (`AppGraph` অবজেক্ট, `RivoApplication`-এ তৈরি) — Hilt নেই
- Room 2.6.1 (DB version 3), DataStore Preferences (সেটিংস), kotlinx.serialization (JSON)
- SSH লাইব্রেরি: JSch 0.1.55 (pure Java)
- dnstt client: Go দিয়ে source থেকে build (CI-তে, §৮ দেখুন)
- AGP 8.5.2, JVM target 17, R8 minify শুধু release বিল্ডে
- `MainActivity` হলো `AppCompatActivity`; অ্যাপ চালু হলে সাথে সাথে import intent পরীক্ষা করে

## ৩. গ্লোবাল আচরণ (পুরো অ্যাপজুড়ে)

### ৩.১ Navigation নীতি
- নিচের বার **শুধু ৪টা tab পর্দায়** (Home/Configs/Tools/Settings) দেখা যায়; push পর্দায় (editor, logs, about ইত্যাদি) বার থাকে না।
- Tab বদলানোর একটাই নিয়ম: Home-কে root ধরে pop + state save/restore। একই tab-এ আবার চাপলে কিছু হয় না (duplicate তৈরি হয় না)। প্রতিটা tab-এর scroll/search অবস্থা tab বদলালেও টিকে থাকে।
- Android Back: যেকোনো tab থেকে Back চাপলে **Home**-এ ফেরে; Home থেকে Back চাপলে অ্যাপ বন্ধ। Push পর্দা থেকে Back আগের পর্দায় ফেরে।
- Snackbar (গাঢ় `#211A31` পটভূমি, সাদা লেখা) দেখায়: config সেভ হলে `DNSTT + SSH configuration saved`, export শেষে `Exported to <filename>`, collection তৈরি হলে `Collection "<name>" created`, একাধিক ফাইল import-এ `Importing N files…`।

### ৩.২ সব route
- Tab: `home`, `configs`, `tools`, `settings`
- Push: `add-vpn` (Select Protocol, §৪.২ক), `dnstt-ssh` (editor), `export/{target}`, `collection/{collectionId}`, `tool/{toolId}`, `per-app`, `split-tunneling`, `device-access`, `logs`, `history`, `about`
- `export/{target}`-এর target মান: `all` | `ids:<id,id,...>` | `collection:<collectionId>`

### ৩.৩ বাইরে থেকে প্রবেশ (deep link / intent)
- `.rivo` ফাইলে file manager থেকে tap → VIEW intent → import dialog (§৪.১৩)। Manifest: scheme `file`/`content`, mime `*/*` ও `application/octet-stream`, pathPattern `.*\.rivo`।
- অন্য অ্যাপ থেকে share → SEND intent (`EXTRA_STREAM`) → একই import dialog।
- `rivo://import` deep link → একই import।
- অ্যাপ already খোলা থাকলে `onNewIntent`-এও একই handling।
- Import dialog হলো root-level host — যেকোনো পর্দার উপর দেখা যায়, একবারে একটা করে ফাইল প্রসেস হয় (queue)।

### ৩.৪ অ্যাপ চালু হলে যা হয়
1. `RivoApplication` DI graph তৈরি করে, লগ repository চালু করে।
2. Auto connect চালু থাকলে: শেষে বাছাই করা (না থাকলে সর্বশেষ updated) config দিয়ে boot/launch-এ connect চেষ্টা।
3. BootReceiver: ফোন boot হলে একই auto-connect নিয়ম (AutoConnectRules, §৭.৫)।

### ৩.৫ Connection state machine (UI-র প্রাণ)
`ConnectionStatus` ৭টা: `DISCONNECTED, CONNECTING, CONNECTED, RECONNECTING, DISCONNECTING, FAILED, BLOCKED` (kill switch)। Service প্রতি সেকেন্ডে byte counter, speed (down/up bytes/sec), ping আপডেট করে; UI শুধু পড়ে।

## ৪. পর্দা অনুযায়ী সম্পূর্ণ বিবরণ

### ৪.১ Home (`home`)

উপর থেকে নিচে (পুরো পর্দা scroll হয়):

**ক) Top bar**
- বামে: 46dp বেগুনি-gradient গোল-কোণ (14dp) বাক্সে সাদা বড় **"R"**; পাশে **"Rivo VPN"** (ExtraBold, letterspacing 2) ও নিচে ছোট ধূসর **"Private · Encrypted · Fast"**।
- ডানে ঘণ্টা (Notifications) আইকন: connection `FAILED` হলে আইকনের কোণে **লাল বিন্দু**; চাপলে **Logs** পর্দা খোলে।
- ডানে প্রোফাইল (Person) আইকন: চাপলে **Settings tab** (tab-navigation নিয়মে — push নয়)।

**খ) Error banner** — শুধু `FAILED` অবস্থায় ও error message থাকলে:
- হালকা গোলাপি (`#FDE8EA`) কার্ড, warning আইকন, পুরো error লেখা, ডানে **×**।
- কার্ডের যেকোনো জায়গায় চাপলে banner বন্ধ হয় **এবং status FAILED → DISCONNECTED হয়ে যায়** (error পরিষ্কার)।

**গ) Status glass card** — রঙিন dot + বড় অবস্থা-লেখা + ছোট বিবরণ + ডানে protocol badge (`DNSTT + SSH`):

| Status | বড় লেখা | ছোট লেখা | Dot রঙ |
|---|---|---|---|
| DISCONNECTED | `Disconnected` | `Tap the ring to connect` | ধূসর |
| CONNECTING | `Establishing tunnel…` | `Authenticating and negotiating keys` | বেগুনি |
| CONNECTED | `Protected connection` | সক্রিয় server-এর host (বা config-এর `host:port · username`) | সবুজ |
| RECONNECTING | `Reconnecting…` | `Network changed — rebuilding the tunnel` | হলুদাভ |
| DISCONNECTING | `Disconnecting…` | `Closing sessions and flushing state` | ধূসর |
| FAILED | `Connection failed` | `Tap the ring to try again` | লাল |
| BLOCKED | `Kill switch — traffic blocked` | `Tunnel down — tap the ring to reconnect, or disconnect to release` | লাল |

**ঘ) Glowing Ring Button** (কেন্দ্রীয় connect বোতাম, 244dp এলাকা, মাঝখানে 150dp সাদা গোল core):
- বাইরের বলয়: ঘূর্ণায়মান sweep-gradient arc + pulse animation। গতি: disconnected-এ ধীর (9s), connecting/reconnecting-এ দ্রুত (1.3s) + দ্রুত pulse, disconnecting-এ মাঝারি, animations বন্ধ থাকলে প্রায় স্থির।
- রঙ status অনুযায়ী: বেগুনি (disconnected/connecting), সবুজ (connected, পুরো 360° বলয়), হলুদাভ (reconnecting), ধূসর (disconnecting), লাল (failed/blocked)।
- Core-এর ভেতর হাতে-আঁকা power চিহ্ন + নিচে লেখা: `CONNECT / LINKING / ACTIVE / RELINKING / CLOSING / RETRY / BLOCKED` (status অনুযায়ী, letterspacing 3)।
- **চাপলে (toggle যুক্তি, হুবহু):**
  - Status CONNECTED/CONNECTING/RECONNECTING হলে → **disconnect**।
  - নইলে → connect ধারা: (১) Android 13+ হলে notification permission চায়; (২) VPN permission না থাকলে সিস্টেমের VPN permission dialog; (৩) permission মিললে foreground service-কে `ACTION_CONNECT` + config id পাঠায়।
  - কোনো config-ই না থাকলে: status `FAILED` হয় ও error দেখায় — `No configuration selected. Import a .rivo file or create one in Configs.`
  - "Selected config" নির্ধারণ: settings-এ সংরক্ষিত active id; না থাকলে সবচেয়ে সম্প্রতি updated config।

**ঙ) "Selected configuration" সারি** (চাপলে Configs tab):
- বামে বেগুনি VpnLock আইকন, উপরে ছোট `Selected configuration`, নিচে বড় করে config-এর নাম; না থাকলে `None — import a .rivo file`; ডানে `>` চিহ্ন।

**চ) ৪টা stat tile** (সাদা কার্ড, আইকন+মান+label):
- **Download** (বেগুনি ↓ আইকন), **Upload** (হালকা বেগুনি ↑), **Duration** (হলুদাভ timer), **Ping** (সবুজ speed)।
- Connected না থাকলে: speed `0 B/s`, Duration `--:--`, Ping `—`। Connected থাকলে প্রতি সেকেন্ডে live আপডেট; Duration session শুরুর সময় থেকে গোনা হয় (mm:ss / hh:mm:ss)।

**ছ) "Live throughput" glass card**
- ডানদিকে মোট `↓ X ↑ Y` bytes। নিচে 140dp line graph: শেষ ৬০ সেকেন্ডের (down+up) নমুনা, বেগুনি line + হালকা বেগুনি ভরাট, ৩টা আবছা grid line।
- নমুনা ২টার কম হলে graph-এর বদলে লেখা: connected থাকলে `Gathering samples…`, নইলে `The graph fills in while the tunnel is active`। Disconnect হলে নমুনা মুছে যায়।

**জ) "Connection details" glass card** (label : মান সারি, মাঝে হালকা divider):
- **Public IP**: connected হলে session-এ একবার বাইরের সার্ভিস থেকে আসল IP আনে (ipify/ipwho — tunnel দিয়েই, তাই exit IP দেখায়); পাশে **copy আইকন** (চাপলে clipboard-এ copy)। Connected নয় → `—`; আনতে ব্যর্থ → `Unavailable`; আনার মাঝে → `Resolving…`।
- **Protocol**: `DNSTT + SSH` | **Server**: সক্রিয় host / selected config-এর endpoint | **Ping / latency**: live ping | **MTU**: settings-এর মান।

**ঝ) "Recent connections"** — সর্বশেষ ৩টা session:
- প্রতি সারি: সবুজ ✓ (SUCCESS/STOPPED) বা লাল ✗ বৃত্ত, config নাম, `protocol · duration · ⇅মোট data`, ডানে তারিখ (প্রথম ১২ অক্ষর)।
- খালি থাকলে: `No sessions recorded yet`।
- ডানে **"View all"** → History পর্দা।

**ঞ) "Connection logs" শর্টকাট সারি** (History আইকন + `Connection logs` / `Live engine and tunnel events` + `>`) → Logs পর্দা।

### ৪.২ Configs (`configs`)

**Top bar** (সাধারণ অবস্থায়): শিরোনাম **"Configurations"** + নিচে `N saved · DNSTT + SSH only`। ডানে ৩ আইকন:
1. **Sort** (⇅): মেনু — `Recently updated` / `Name (A–Z)` / `Favorites first`; বর্তমান পছন্দে ✓।
2. **Auto Best Config** (✨ AutoAwesome): dialog খোলে (নিচে ঘ)।
3. **Multi-select** (checkbox আইকন): selection mode চালু করে (নিচে গ)।

**Search bar**: placeholder `Search name, host, username…`; খোঁজে name, host, username, protocol label ও comment-এ; লেখা থাকলে ডানে × (পরিষ্কার)।

**Tabs**: `Configs` | `Collections (N)` — বাছাই করা tab বেগুনি ভরা pill, অন্যটা হালকা বেগুনি।

**Configs tab:**
- Filter chips: `★ Favorites` ও `All` (একটা বাছলে অন্যটা ছাড়ে; Favorites বাছলে শুধু ♥-ওয়ালা)।
- **প্রতিটা config কার্ড** (সাদা glass কার্ড):
  - বামে 52dp হালকা-বেগুনি টাইলে protocol-এর প্রথম ২ অক্ষর `DN` (গাঢ় বেগুনি, Black weight)।
  - নাম (Bold, এক লাইন …) + সক্রিয় config হলে পাশে সবুজ `ACTIVE` ট্যাগ।
  - নিচে `host:port · username` (endpoint summary; username খালি হলে শুধু host:port)।
  - তার নিচে `DNSTT + SSH` ব্যাজ; মেয়াদ থাকলে পাশে আপেক্ষিক মেয়াদ লেখা (যেমন `Expires in 3d`) — মেয়াদ শেষ হলে **লাল**, নইলে হলুদাভ।
  - ডানে ♥ বোতাম (ভরা লাল হলে favorite, নইলে ধূসর outline) ও **⋮ মেনু**: `Details` / `Rename` / `Duplicate` / `Export` / `Delete`।
- **কার্ডে চাপ** → detail bottom sheet (নিচে ঙ)। **Selection mode-এ কার্ডে চাপ** → select/deselect।
- **Duplicate**: একই config নতুন id দিয়ে `"<name> (copy)"` নামে সেভ হয়।
- **Delete** → confirm dialog: শিরোনাম `Delete "<name>"?`, লেখা `This permanently removes the configuration and its stored credentials from this device.`, বোতাম `Cancel` / লাল `Delete`।
- **Rename** → dialog: `Rename configuration`, নামের field (খালি নামে Rename চাপলেও কিছু হয় না), `Cancel` / `Rename`।
- **খালি অবস্থা**: (ক) একদম কোনো config নেই → বড় আইকন, `No configurations yet`, `Import a .rivo file, or build your own DNSTT + SSH configuration.`, বেগুনি বোতাম **"Import .rivo"** (ফাইল picker খোলে) + নিচে লিংক **"Create custom configuration"** (editor খোলে)। (খ) search/filter-এ মিল নেই → `No matches` / `Nothing matches the current search or filters.`

**গ) Multi-select mode** (checkbox আইকন চাপলে):
- Top bar বদলে হালকা-বেগুনি বার: **×** (mode বন্ধ), `N selected`, **All** (দৃশ্যমান সব বাছাই), export আইকন, move (folder) আইকন, লাল delete আইকন।
- প্রতিটা কার্ডের বামে checkbox আসে। একটাও বাছাই না থাকলে mode নিজে থেকে বন্ধ হয়ে যায়।
- **Move মেনু**: `Remove from collection` + প্রতিটা collection (রঙের বিন্দুসহ) — বাছাই করাগুলোর collection বদলে যায়।
- **Delete** → confirm: `Delete N configuration(s)?` / `This permanently removes the selected configurations.` / `Delete all`।
- **Export** → Export পর্দা (`ids:` target নিয়ে)।

**ঘ) Auto Best Config dialog** (✨ চাপলে নিজে থেকে চালু হয়):
- ব্যাখ্যা: `Invalid and unsupported configurations are filtered out first; survivors are ranked by real measured TCP latency (3 probes, median). Nothing is chosen by name or port alone.`
- চলার সময়: spinner + `Validating and probing N configuration(s)…`।
- ফলাফল: প্রতিটা config-এর সারিতে ✓/✗, নাম (winner-এ `★ best`), ও **কারণ লেখা** (কেন eligible বা কেন বাদ — যেমন expired, validation error, unreachable, latency ms)।
- ফল ১০ মিনিট cache থাকে; cache থেকে এলে হলুদ সতর্ক লেখা `Showing cached measurements from Ns ago (10-minute cache).` বোতাম: `Run`/`Re-run` (cache মুছে নতুন করে মাপে), winner থাকলে **"Connect best"**, `Close`।
- Winner না থাকলে লাল লেখা: `No configuration passed. Every candidate was invalid, unsupported, expired, or unreachable — fix or import a working configuration, then run again.`
- **Connect best চাপলে**: config-টি active হিসেবে set হয় ও সরাসরি connect; VPN permission আগে নেওয়া না থাকলে toast: `Grant the VPN permission from the Home screen once, then try again`।

**ঙ) Config detail bottom sheet** (কার্ডে চাপলে, সাদা, উপরে 26dp গোল কোণ):
- শিরোনাম: নাম + endpoint + ডানে protocol badge।
- সবুজ ✓ সারি: `Built-in DNSTT + SSH engine available`।
- তথ্যের সারি (label বামে 110dp, মান ডানে): Username, Password (`••••••••` মাস্ক; খালি হলে `—`), Created (তারিখ+সময়), Expires (থাকলে), Comment (থাকলে), তারপর extras-এর সব key-মান — তবে যেসব key-র নামে `pass|key|secret|uuid|token|psk` (case-insensitive) আছে সেগুলোর মান **সবসময় `••••••••`** দেখায় (publicKey, privateKey, password আড়ালে)।
- বোতাম সারি ১: বেগুনি **"Set active"** (active থাকলে `Selected ✓`) + outline **"Export"** (Export পর্দা)।
- বোতাম সারি ২: outline **"Test connection"** (flask আইকন) + outline **"Duplicate"**।
  - Test: প্রথমে engine validation; তা fail হলে লাল error তালিকা। নইলে **আসল engine দিয়ে সর্বোচ্চ ১২ সেকেন্ড** connect চেষ্টা; চলার সময় spinner + `Testing…`; সফল হলে সবুজ `Reachable — handshake N ms` ও সাথে সাথে disconnect; ব্যর্থ হলে লাল আসল error লেখা (বা `No response (timeout)`)।
- নিচে ডানে লাল **"Delete"** (আইকনসহ) → সেই confirm dialog।

**Collections tab:**
- শিরোনাম `Collections` + ডানে **"+ New collection"** chip → New Collection dialog (§৫.৩)।
- প্রতিটা collection কার্ড: রঙের বৃত্তসহ টাইল, নাম, `N configuration(s)`, ডানে ৩ আইকন — export (বেগুনি), rename (ধূসর), delete (লাল)।
  - Delete confirm: `Delete collection "<name>"?` / `The collection is removed; its configurations are kept and simply become uncategorized.` (মানে config মোছে না, শুধু collectionId খালি হয়)।
  - Rename dialog: `Rename collection` + নামের field।
- খালি থাকলে: `No collections yet` / `Group configurations into collections — for example per country, per provider or per purpose.`
- (দ্রষ্টব্য: collection detail স্ক্রিন §৪.১৫ কোডে আছে; route তৈরি, তবে বর্তমান UI-তে কার্ডে tap-এর navigation বাঁধা নেই — কার্ডের কাজ শুধু export/rename/delete বোতামগুলো।)

**ভাসমান + বোতাম**: Configs tab-এ (selection mode ছাড়া) নিচে-ডানে 54dp বেগুনি গোল **+** → (§১০ অনুযায়ী) **Add VPN — Select Protocol** পর্দা। Collections tab-এ থাকে না।

### ৪.২ক Add VPN — Select Protocol (`add-vpn`) [§১০ অনুযায়ী নতুন]
- উপরে: বামে back arrow, মাঝে **"Add VPN"**, ডানে বেগুনি গোল **"?"** আইকন।
- হেডার সাজ: হালকা world-map-এর উপর বেগুনি gradient ঢাল (shield), মাঝে সাদা **+**, চারপাশে orbit বলয় ও বিন্দু।
- বড় শিরোনাম **"Select Protocol"**, নিচে `Choose a protocol to add a new VPN configuration`।
- Protocol কার্ড (একটাই): উপরে-বামে ছোট বেগুনি **"Available"** ব্যাজ; বেগুনি টাইলে সাদা terminal (`>_`) আইকন; **"DNSTT + SSH"**; নিচে `Fast & Secure Connection`; ডানে ভরা-বেগুনি radio (বাছাই করা অবস্থা)।
- হালকা বেগুনি নোট বাক্স (lightbulb আইকন): `More protocols will be available in future updates.`
- নিচে পুরো চওড়া বেগুনি-gradient pill বোতাম **"Next >"** → DNSTT + SSH Configuration পর্দা।
- পর্দার নিচের দিকে হালকা বেগুনি wave সাজসজ্জা।
- **প্রবেশপথ**: নিচের বারের কেন্দ্রীয় **+** এবং Configs-এর ভাসমান **+** — দুটোই এই পর্দা খোলে। (আগের Quick Actions bottom sheet বাতিল; Import/Export/New Collection তাদের নিজের জায়গা থেকে আগের মতোই।)

### ৪.৩ DNSTT + SSH Configuration (config editor, `dnstt-ssh`) [সাজ §১০ অনুযায়ী]

**সাজ (মালিকের design অনুযায়ী):**
- Top bar: বামে **back arrow** (আগের Cancel লেখা নেই), মাঝে দুই লাইনের শিরোনাম **"DNSTT + SSH"** / **"Configuration"**, ডানে বেগুনি গোল **"?"** আইকন (DNS Address ব্যাখ্যার dialog খোলে — ঙ দেখুন)।
- নিচে বেগুনি wave হেডারের উপর protocol কার্ড: বেগুনি টাইলে সাদা terminal আইকন, **"DNSTT + SSH"**, নিচে `Configure your server details`।
- Field গুলো সাদা গোল-কোণ কার্ড: বামে বেগুনি আইকন, ভেতরে গাঢ় label ও ধূসর placeholder; focus-এ বেগুনি border।
- একদম নিচে পুরো চওড়া বেগুনি-gradient বোতাম **"Save Configuration"** (save আইকনসহ)। উপরে আলাদা Cancel/Save টেক্সট-বোতাম **নেই**।
- Scroll-যোগ্য ফর্ম; keyboard খুললে ফর্ম উপরে সরে (imePadding)।

**ক) প্রধান field — ঠিক ছয়টা, এই ক্রমে** (label, ডিফল্ট, নিয়ম):

| # | Field (আইকন) | ডিফল্ট/Placeholder | ইনপুট নিয়ম |
|---|---|---|---|
| 1 | **Remarks** (✎ pencil) | ডিফল্ট মান `DNSTT + SSH`; placeholder `e.g. My SSH Server` | config-এর নাম; খালি রাখা যাবে না |
| 2 | **DNS address** (🌐 globe) | ডিফল্ট `8.8.8.8` | resolver-এর IPv4 বা hostname; শেষে `:port` দেওয়া যায় (ডিফল্ট 53); ডানদিকে **"?"** আইকন |
| 3 | **Nameserver** (server/stack) | placeholder `ns.example.com` | বৈধ domain (অন্তত একটা `.` থাকতে হবে); tunnel-এর NS domain |
| 4 | **Public key** (key) | placeholder: 64 hex digit নির্দেশনা | **শুধু hex অক্ষর (0-9, a-f) টাইপ করা যায়** — অন্য অক্ষর input-এই বাদ; monospace ফন্টে দেখায়; ঠিক 64 digit হতে হবে |
| 5 | **Username** (person) | placeholder `Enter username` / SSH username | খালি রাখা যাবে না |
| 6 | **Password** (lock) | placeholder `Enter password` / SSH password | ডানদিকে **চোখ আইকন** show/hide; private key দিলে খালি রাখা যায় |

**খ) Advanced Settings (Optional)** — gear আইকনসহ সারি, ডানে chevron; চাপলে খোলে/বন্ধ হয়। ভেতরে:
- **SSH Port**: ডিফল্ট `22`; শুধু সংখ্যা টাইপ করা যায়; 1–65535।
- **DNS transport** chips: `UDP :53` / `DoT :853` / `DoH (HTTPS)` — একটা বাছাই।
- **DoH URL**: ডিফল্ট `https://dns.google/dns-query`; **শুধু DoH বাছলেই দেখা যায়**; `https://` দিয়ে শুরু বাধ্যতামূলক।
- **Host key fingerprint (optional)**: SSH সার্ভারের SHA-256 fingerprint pin করার জন্য; দিলে connect-এ মিলিয়ে দেখা হয়, না মিললে সংযোগ প্রত্যাখ্যান।
- **Keep-alive (s)**: ডিফল্ট `30`; শুধু সংখ্যা; 0 বা বেশি।
- **Timeout (s)**: ডিফল্ট `15`; শুধু সংখ্যা; 1–300।
- **Private key (optional, PEM)**: একাধিক লাইনের field; দিলে password-এর বদলে key দিয়ে SSH login; `PRIVATE KEY` লেখা থাকতে হবে।

**গ) Save-এর আচরণ:**
- Save চাপলে প্রথমে **আসল engine validation** চলে (নিয়ম হুবহু §৭.২)। যেকোনো field-এ টাইপ করলেই পুরনো error তালিকা মুছে যায়।
- ভুল থাকলে সেভ **হয় না**; ফর্মের নিচে লাল কার্ড: `Cannot save — fix the following:` + প্রতিটা error আলাদা `•` লাইনে।
- ঠিক থাকলে: config ডেটাবেসে সেভ (নতুন UUID id), লগে `Saved configuration "<name>"`, আগের পর্দায় ফিরে snackbar `DNSTT + SSH configuration saved`।
- সেভ হওয়া মানের ম্যাপিং: Remarks→`name`, DNS address→`host`, port সবসময় `53` (resolver port host-এ `:port` আকারে থাকতে পারে), username/password সরাসরি, বাকিগুলো `extras` map-এ: `nameserver`, `publicKey`, `sshPort`, `dnsTransport` (udp/dot/doh), `dohUrl` (শুধু DoH হলে), `hostKeyFingerprint` (দিলে), `keepAlive`, `timeout`, `privateKey` (দিলে)।

**ঘ) "How it works" কার্ড** (ফর্মের নিচে, ধূসর ছোট লেখা):
`How it works: the bundled, source-built dnstt client carries SSH inside DNS queries to your recursive resolver. Your traffic never leaves the tunnel except as DNS. If the tunnel cannot be established, connecting fails with an explicit error — nothing is simulated.`

**ঙ) DNS Address help dialog** ("?" চাপলে; শিরোনাম `DNS Address`):
- `The recursive DNS resolver this device will query — not your tunnel.`
- `Default: 8.8.8.8 (Google Public DNS). Any resolver that answers from your network works; a fast nearby resolver reduces latency. Append :port to change the port (default 53 for UDP).`
- `If your carrier blocks or poisons UDP/53, switch DNS transport to DoT (853) or DoH under Advanced Settings.`
- `Nameserver is your tunnel's NS domain (e.g. t.example.com) — the domain you delegated to the dnstt server. Public Key is the server's 32-byte public key as 64 hex digits.`
- বোতাম: `Got it`।

### ৪.৪ Settings (`settings`)

শিরোনাম **"Settings"**। প্রতিটা বিভাগ: ছোট বেগুনি-ধূসর section label + সাদা কার্ডে সারি (আইকন + শিরোনাম + ছোট বিবরণ; toggle থাকলে switch, নইলে `>`; সারির পুরোটায় চাপ যায়)। বিভাগ ও প্রতিটা সারির **কাজ**:

**General**
- **Language** — `English (only language shipped in this build)`; চাপলে dialog: `This build ships English only. Additional languages can be added by translating res/values/strings.xml — see README.md.` বোতাম `OK`। (আচরণ: কোনো ভাষা বদল হয় না।)
- **Animations** (toggle, ডিফল্ট **ON**) — `Ring sweep, pulse and graph motion`; ring ও animation চালু/বন্ধ করে।
- **Haptic feedback** (toggle, **ON**) — `Subtle vibration on connect/disconnect actions`।

**Connection**
- **Auto connect** (toggle, **OFF**) — `Reconnect to the last configuration on app launch and after boot`।
- **Auto reconnect** (toggle, **ON**) — `Rebuild the tunnel automatically when the default network changes (up to 3 attempts)`; network বদলালে সর্বোচ্চ ৩ বার (§৭.৫)।
- **DNS** — `Resolver used by the tunnel: <মান>` (ডিফল্ট `1.1.1.1`); চাপলে radio dialog **"Tunnel DNS resolver"**: `1.1.1.1` Cloudflare — fast, privacy-respecting / `1.0.0.1` Cloudflare (secondary) / `8.8.8.8` Google Public DNS / `9.9.9.9` Quad9 — blocks malicious domains; নিচে custom IP লিখে `Apply custom`; বোতাম `Done`। এই DNS TUN interface-এ বসে।
- **MTU** — `Tunnel MTU: <মান> bytes` (ডিফল্ট `1500`); dialog **"Tunnel MTU"**: 1500 Standard Ethernet / 1420 WireGuard-style headroom / 1280 Safe for cellular/PPPoE / 576 Maximum compatibility + custom (576–9000; সীমার বাইরে দিলে clamp)। পরবর্তী connect থেকে কার্যকর।
- **Connect timeout** — `Engine handshake timeout: <মান>s` (ডিফল্ট `10`); dialog: 5/10/15/30 সেকেন্ড + custom (1–120; সংরক্ষণে 3–120 clamp)।
- **Per-app routing** — বিবরণ অবস্থা অনুযায়ী: বন্ধ থাকলে `All traffic uses the tunnel — tap to choose apps to exclude or include`; চালু থাকলে `Only/Exclude selected · N app(s) — applies on next connect`। চাপলে PerApp পর্দা (§৪.১১)।
- **Smart Split Tunneling** — `<mode label> — same routing, visual overview`; চাপলে Split পর্দা (§৪.১২)। (একই সেটিংসের দুই মুখ — আলাদা কোনো routing নেই।)
- **Kill switch** (toggle, **OFF**) — বিবরণ: `If the tunnel dies unexpectedly, hold a blocking interface so traffic cannot leave unprotected. App-level protection — for OS lockdown also enable "Block connections without VPN" in Android's VPN settings for Rivo VPN.` আচরণ §৭.৪।

**Auto-connect rules**
- **On Wi-Fi** (toggle, **OFF**) — `Connect the saved configuration when a Wi-Fi network becomes the default (needs "Auto connect" on)`।
- **On mobile data** (toggle, **OFF**) — একই কথা mobile data-র জন্য।
- **Selected Wi-Fi networks** — SSID তালিকা; খালি থাকলে `None — tap to add network names (SSIDs) that always trigger a connection`; চাপলে dialog: ব্যাখ্যা + comma-separated SSID লেখার field (placeholder `HomeWiFi, OfficeNet`), `Cancel`/`Save`। তালিকার কোনো Wi-Fi-তে যুক্ত হলেই auto-connect (generic Wi-Fi নিয়ম বন্ধ থাকলেও); SSID মিল Android 12+-এ কাজ করে।
- কার্ডের নিচে সতর্ক লেখা: `Rules run while the app process is alive and after boot. Android can always stop background apps — no VPN app can guarantee a reaction while force-stopped.`

**Config Management**
- **Import duplicates** (তথ্য সারি, চাপ যায় না) — `Identical configurations (same protocol, host, port, user and SNI/path) are skipped automatically on import.`
- **Password-protect exports** (toggle, **OFF**) — `New .rivo exports require a password by default`; Export পর্দায় password switch-এর ডিফল্ট নির্ধারণ করে।
- **Default export expiry** — `No default expiry` (ডিফল্ট) বা `Exports expire after N days`; dialog: No expiry / 7 / 30 / 90 / 365 দিন (1 year)।

**Backup & Restore**
- **Export configuration backup (.rivo)** — `Encrypt all configurations into a portable, optionally password-protected archive` → Export পর্দা (target `all`)।
- **Restore from backup (.rivo)** — `Import an exported .rivo archive — recipient-restricted files enforce this device's access token` → ফাইল picker → import dialog।

**Access Token Manager**
- **Access token** — `View, copy and understand this device's token — required for recipient-restricted .rivo files` → Device Access পর্দা (§৪.১০)।

**Security** (তিনটিই শুধু তথ্য সারি)
- **Encrypted storage** — `Passwords, private keys and tokens are stored on-device encrypted with AES-256-GCM (seed derived from this device). Nothing is uploaded.`
- **Transport verification** — `SSH host keys can be pinned by SHA-256 fingerprint (recommended); TLS transports verify certificates by default — insecure mode is explicit opt-in per configuration.`
- **Token honesty note** — `Device tokens gate which devices may open recipient-restricted exports. They are client-side controls, not server-enforced licensing — a determined attacker with the file could strip them.`

**Notifications**
- **Connection notifications** (toggle, **ON**) — `Show the persistent notification while the tunnel is up`।
- **Traffic notifications** (toggle, **OFF**) — `Include live byte counts in the notification`।
- **Error notifications** (toggle, **ON**) — `Alert when the tunnel drops or authentication fails`।

**Privacy**
- **Local data only** (তথ্য) — `Configurations, history and logs never leave this device. No analytics, no accounts, no tracking.`
- **Clear connection history** → confirm dialog `Clear connection history?` / `Every recorded session (configuration, duration, bytes transferred) will be deleted from this device.` / `Clear history`।
- **Clear logs** → confirm `Clear logs?` / `Stored connection and engine logs will be deleted from this device.` / `Clear logs`।
- **Open log viewer** — `Inspect or export the current logs` → Logs পর্দা।

**Debug & Diagnostics**
- **Debug logs** — `Ring-buffer of connection and engine logs — copy for support` → Logs পর্দা।
- **Export diagnostic report** — `Logs capture every engine and connection event; for live end-to-end probes use Tools → Connection Diagnostics` → Logs পর্দা।

**About**
- **About Rivo VPN** — `Version <version> — Apache-2.0` (version installed package থেকে পড়া) → About পর্দা।
- একদম নিচে: `Rivo VPN • sujonahmeddev/Rivo-VPN` / `No analytics. No accounts. No cloud.`

**সেটিংসের সব ডিফল্ট এক নজরে**: autoConnect=false, autoReconnect=true, dns=`1.1.1.1`, mtu=1500, timeout=10s, animations=true, haptics=true, notifyConnection=true, notifyTraffic=false, notifyError=true, exportPasswordProtection=false, exportExpiryDays=0, killSwitch=false, autoConnectWifi=false, autoConnectMobile=false, SSID তালিকা খালি, perApp বন্ধ (mode=exclude, app তালিকা খালি), language=en। সব DataStore `rivo_settings`-এ সংরক্ষিত; toggle চাপলেই সাথে সাথে সেভ।

### ৪.৫ Tools (`tools`) — তালিকা পর্দা

শিরোনাম **"Tools"** + `Real network operations — nothing here is simulated`। ২-কলাম grid-এ ১২টা কার্ড (বেগুনি বৃত্তে আইকন, শিরোনাম, ছোট বিবরণ); কার্ডে চাপলে সেই tool-এর detail পর্দা (`tool/{id}`, উপরে back + tool-এর শিরোনাম):

| # | Tool | বিবরণ (হুবহু) |
|---|---|---|
| 1 | IP Lookup | `Your public IP & geo` |
| 2 | Ping Test | `TCP latency, loss, jitter` |
| 3 | Speed Test | `Download & upload Mbps` |
| 4 | Host Checker | `Resolve & reverse DNS` |
| 5 | DNS Lookup | `A, AAAA, MX, NS, TXT` |
| 6 | Port Checker | `Is a port reachable?` |
| 7 | TLS Checker | `Cert chain & expiry` |
| 8 | Traceroute | `Hop-by-hop route` |
| 9 | Network Information | `Transport, link, addresses` |
| 10 | Connection Diagnostics | `End-to-end health checks` |
| 11 | Config Tester | `11-stage diagnostic of a saved config` |
| 12 | JSON Validator | `Syntax & error position report` |

### ৪.৬ প্রতিটা Tool-এর কাজ ও আচরণ (`tool/{id}`)

সাধারণ ধাঁচ: উপরে tool-টি কী করে তার ব্যাখ্যা-লেখা, input field, বেগুনি action বোতাম (কাজ চলার সময় বোতামে spinner ও নিষ্ক্রিয়), ফলাফল সাদা কার্ডে সারি সারি (label : মান), ব্যর্থ হলে লাল error লাইন, নিচে অনেক tool-এ ধূসর info-note (ⓘ)।

**৪.৬.১ IP Lookup (`ip`)** — কাজ: বাইরের পৃথিবী এই ডিভাইসকে কোন IP হিসেবে দেখে তা জানা (tunnel চালু থাকলে exit node-এর IP)।
- বোতাম **"Look up public IP"** → `api.ipify.org` ও `ipwho.is` (HTTPS) থেকে আসল তথ্য।
- ফলাফল: বড় বেগুনি-গাঢ় IP, তারপর `Country`, `City`, `ISP` সারি (যা পাওয়া যায়)।
- নিচে নোট: `Queries api.ipify.org and ipwho.is over HTTPS. Nothing is sent except what a normal web request discloses.`
- ব্যর্থ হলে লাল error।

**৪.৬.২ Ping Test (`ping`)** — কাজ: কোনো host:port-এ TCP connect হতে কত ms লাগে মাপা (ICMP ping অ্যাপের অনুমতি নেই, তাই TCP probe)।
- Field: **Host** (ডিফল্ট `1.1.1.1`), **Port** (ডিফল্ট `443`)। বোতাম **"Ping 4 times"** — ৪ বার চেষ্টা, প্রতিটার timeout 2s।
- ফলাফল কার্ড: `Transmitted / received`, `Min latency`, `Avg latency` (বেগুনি-গাঢ়), `Max latency`, `Loss %` (loss থাকলে লাল, নইলে সবুজ), নিচে প্রতিটা attempt-এর তালিকা (`120 ms` বা `timeout`)।
- Host resolve না হলে লাল error লাইন।

**৪.৬.৩ Speed Test (`speed`)** — কাজ: আসল data পাঠিয়ে/নামিয়ে গতি মাপা।
- দুটো বোতাম পাশাপাশি: **"Test download"** (10 MB নামায়) / **"Test upload"** (5 MB পাঠায়) — `speed.cloudflare.com` দিয়ে; সর্বোচ্চ ~25 সেকেন্ড।
- চলার সময়: `Measuring — this can take up to 25 seconds…`
- ফলাফল: `Download: 42.3 Mbps (10.0 MB in 1890 ms)` আকারে (upload-ও একইভাবে)। Tunnel চালু থাকলে গতি tunnel দিয়েই মাপে।
- নোট: `Uses Cloudflare's public speed-test endpoints (speed.cloudflare.com/__down and /__up). No account or key required.`

**৪.৬.৪ Host Checker (`host`)** — কাজ: hostname-এর সব IP address ও reverse DNS বের করা।
- Field: `Hostname or IP (e.g. example.com)`; বোতাম **"Check host"**।
- ফলাফল: `Addresses` সারিতে প্রতিটা ঠিকানা আলাদা লাইনে, `Reverse DNS` (থাকলে)। ব্যর্থ হলে লাল error।

**৪.৬.৫ DNS Lookup (`dns`)** — কাজ: পছন্দের resolver-কে সরাসরি raw DNS query পাঠিয়ে record পড়া (ডিভাইসে নিজে packet বানিয়ে parse করে)।
- Field: **Hostname**, **Resolver (IP)** (ডিফল্ট `1.1.1.1`); record type chips: `A / AAAA / MX / NS / TXT / CNAME`।
- বোতাম **"Look up"**। ফলাফল: প্রতিটা record `<TYPE> · TTL <n>s` : মান; নিচে `Answered by <server> in <ms> ms`।
- Record না থাকলে: `NOERROR — no records of this type (...)`; query ব্যর্থ হলে লাল error।

**৪.৬.৬ Port Checker (`port`)** — কাজ: কোনো host-এর TCP port খোলা (connect গ্রহণ করে) কিনা যাচাই।
- Field: **Host**, **Ports (comma-separated)** (ডিফল্ট `22, 80, 443, 8080, 8443`; সর্বোচ্চ ৩২টা port, 1–65535-এর বাইরের বাদ)।
- বোতাম **"Check ports"**। ফলাফল: প্রতিটা port `OPEN — N ms` (সবুজ) বা `closed / filtered` (ধূসর)।
- Host resolve না হলে আলাদা error কার্ড: `Host could not be resolved`।

**৪.৬.৭ TLS Checker (`tls`)** — কাজ: আসল TLS handshake করে certificate chain পরীক্ষা।
- Field: **Host**, **Port** (ডিফল্ট `443`), **SNI override (optional)**।
- বোতাম **"Inspect TLS"**। ফলাফল: `Protocol`, `Cipher suite`, `Subject`, `Issuer`, `Valid from`, `Valid to`, `Days until expiry` (১৪ দিনের কম বাকি থাকলে হলুদ সতর্ক রঙ); নিচে `Subject alt names (first 6):` তালিকা।
- Handshake ব্যর্থ হলে লাল error।

**৪.৬.৮ Traceroute (`traceroute`)** — কাজ: গন্তব্য পর্যন্ত hop-by-hop পথ (সিস্টেম `ping` binary TTL বাড়িয়ে চালিয়ে)।
- Field: `Host (e.g. 1.1.1.1 or example.com)`; বোতাম **"Trace route"**।
- ফলাফল: প্রতি সারিতে TTL নম্বর, hop-এর ঠিকানা (নীরব হলে `* * *  (timeout)` ধূসর), ডানদিকে RTT ms; গন্তব্যে পৌঁছানো hop সবুজ।
- নোট: `Requires the toybox ping binary (present on stock Android). Some carriers rate-limit or filter ICMP; missing hops are reported honestly.`

**৪.৬.৯ Network Information (`netinfo`)** — কাজ: Android যেভাবে দেখে বর্তমান network-এর ছবি (কোনো বোতাম লাগে না, পর্দা খুললেই আসে)।
- সারি: `Transport` (Wi-Fi/Cellular/Ethernet…), `Metered` Yes/No, `Link downstream`/`Link upstream` (Mbps বা `Unknown`), `IPv4 addresses`।
- ডানে **refresh (⟳)** আইকন — চাপলে নতুন snapshot। নিচে DNS servers সম্পর্কিত নোট (Android API সীমাবদ্ধতার ব্যাখ্যা)।

**৪.৬.১০ Connection Diagnostics (`diagnostics`)** — কাজ: প্রান্ত-থেকে-প্রান্ত স্বাস্থ্য পরীক্ষা এক ক্লিকে।
- বোতাম **"Run diagnostics"**; চলার সময় `Probing…`। প্রতিটা পরীক্ষা আলাদা কার্ডে ✓ (সবুজ) / ✗ (লাল) + শিরোনাম + বিবরণ:
  1. `Network connectivity` — সক্রিয় network ইন্টারনেট দেয় কিনা।
  2. `DNS resolution` — platform resolver উত্তর দেয় কিনা।
  3. `VPN permission` — Android VPN permission দেওয়া আছে কিনা (`VPN permission not granted — connect once from Home to approve it`)।
  4. `Selected configuration` — config বাছাই করা আছে কিনা (না থাকলে ✗ `No configuration selected on Home`)।
  5. `Tunnel engine (DNSTT + SSH)` — engine তৈরি হয় কিনা / `Configuration validity` — সব field validation পাস করে কিনা।
  6. `Endpoint latency (<host>)` — endpoint-এ TCP connect গড় সময় (avg ms) বা ব্যর্থতার কারণ।

**৪.৬.১১ Config Tester (`tester`)** — কাজ: সেভ করা config ধাপে ধাপে আসল পরীক্ষা করা।
- উপরে ব্যাখ্যা (সারসংক্ষেপ): এগারোটা আসল ধাপ চালায়; যে ধাপ সত্যি চলেনি তা PASS হয় না; VPN session চালু থাকলে network ধাপ BLOCKED — tester কখনো চলমান connection থামায় না।
- config না থাকলে: `No saved configurations yet — import or create one in the Configs tab first.`
- config তালিকা থেকে একটা বাছাই (বাছাই করা সারি হালকা বেগুনি, ডানে ✓)। বোতাম **"Run full test"** (চলার সময় `Testing…`)।
- ফলাফল কার্ডে উপরে **verdict লাইন**, তারপর ১১টা ধাপ সারি সারি: বামে রঙিন chip — `PASS` (সবুজ) / `FAIL` (লাল) / `WARN` (হলুদ) / `NOT TESTED` (ধূসর) / `BLOCKED` (বেগুনি), ধাপের নাম, বিবরণ, সমস্যা থাকলে `Fix: <পরামর্শ>` (বেগুনি-গাঢ়)।
- **১১ ধাপের প্রতিটির কাজ:**
  1. **Syntax** — config-এর গঠন (JSON/field ধরন) ঠিকমতো parse হয় কিনা।
  2. **Required fields** — আবশ্যিক সব field উপস্থিত কিনা (host, nameserver, publicKey, username, credential)।
  3. **Format** — host বৈধ IP বা DNS নাম কিনা, public key 64 hex কিনা ইত্যাদি ধরন যাচাই।
  4. **Cross-field** — পুরো engine validation: field গুলো পরস্পর সামঞ্জস্যপূর্ণ কিনা (যেমন DoH বাছলে URL https কিনা)।
  5. **DNS resolution** — DNS address/hostname আসল IP-তে resolve হয় কিনা (IP literal হলে `Host is an IP literal — no resolution needed` PASS)।
  6. **Server reachability** — endpoint-এ আসল TCP connect হয় কিনা ও কত ms-এ।
  7. **Engine initialisation** — এই protocol-এর engine তৈরি হয় কিনা (DNSTT ছাড়া অন্য কিছু হলে FAIL: `No engine for ... is bundled in this build`)।
  8. **Handshake** — আসল engine দিয়ে handshake সম্পন্ন হয় কিনা (সময়সহ: `Engine handshake completed in N ms`)।
  9. **Authentication** — handshake-এর ভেতরেই প্রমাণিত; handshake fail হলে `Not reached — the handshake failed first` (NOT_TESTED)।
  10. **Tunnel establishment** — tester device-এর VPN slot দখল করে না, তাই সাধারণত NOT_TESTED (`Connect from the Home screen — a successful connect proves this stage`); তবে **ওই config দিয়েই এখন connected থাকলে PASS**।
  11. **Traffic forwarding** — connected অবস্থায় live counter-এ data গেলে PASS (`Live session counters show N bytes transferred through the tunnel`); tunnel up কিন্তু data যায়নি → WARN।
- আগের ধাপ FAIL হলে পরের নির্ভরশীল ধাপগুলো `NOT_TESTED — Not run — an earlier stage failed`।
- VPN session চালু থাকলে (অন্য config-এর হলেও) network ধাপগুলো BLOCKED: `Another VPN session is active — the tester never interrupts it` / পরামর্শ `Disconnect the current session, then run the full test`।
- **Verdict নিয়ম**: প্রথম FAIL থাকলে `FAIL — <ধাপ>: <কারণ>`; সব PASS হলে warning সংখ্যা অনুযায়ী `PASS with N warning(s)` বা `PASS — all stages executed successfully`; NOT_TESTED/BLOCKED থাকলে রায়ে তা উল্লেখ থাকে (মিথ্যা PASS নয়)।

**৪.৬.১২ JSON Validator (`json`)** — কাজ: কাঁচা JSON যাচাই ও ভুলের অবস্থান বের করা (network লাগে না)।
- বড় বহু-লাইন field `JSON document` (কমপক্ষে ৬ লাইন উঁচু); বোতাম **"Validate JSON"**।
- ঠিক থাকলে সবুজ: `Valid JSON — N chars when compact.` + নিচে সুন্দর করে সাজানো (pretty-printed) JSON।
- ভুল থাকলে লাল: `Invalid JSON (line L, column C, offset N)` + parser-এর আসল error বার্তা (offset থেকে line/column হিসাব করা)।
- Field-এ টাইপ করলেই আগের ফলাফল মুছে যায়।

### ৪.৭ Export (`export/{target}`) — .rivo ফাইল তৈরি

কোথা থেকে আসে: Config কার্ডের ⋮→Export বা detail sheet-এর Export (একটা config), multi-select-এর export আইকন (বাছাই করা গুলো), collection কার্ডের export আইকন (পুরো collection), Settings→Backup (সবগুলো)।

- Top bar: back + **"Export .rivo"**। নিচে প্রথম লাইন: `Everything is encrypted on-device (AES-256-GCM). Passwords never leave the device in plain text.`
- **"Included configurations"** কার্ড: কোন সেট export হচ্ছে তার label (`All configurations (N)` / `Selected configuration` / `Selected configurations (N)` / `Collection "<name>" (N)`) + সর্বোচ্চ ৮টা config-এর নাম ও protocol badge; বেশি হলে `…and N more`। তালিকা ফাঁকা হলে লাল লেখা `Nothing to export — the selection resolved to zero configurations.` এবং বাকি ফর্ম আসে না। লোড হওয়ার সময় `Resolving selection…` spinner।
- **"File title"** field: ডিফল্ট — একটা config হলে তার নাম, collection হলে `collection backup`, নইলে `Rivo backup`। খালি রাখলে export-এর সময় `Rivo export` ধরা হয়।
- **"Protection"** কার্ড: **Password protect** switch (`Recipient devices with the password can open the file`) — ডিফল্ট Settings-এর `Password-protect exports` অনুযায়ী। চালু করলে password field আসে: `Password (min 6 characters)`; ৬ অক্ষরের কম হলে Export চাপলে field-এর নিচে error `Password must be at least 6 characters` এবং picker খোলে না।
- **"Recipients (optional)"** কার্ড: ব্যাখ্যা `Restrict this file to specific devices. Paste a recipient's access token (RIVO1-…). No recipient selected = anyone with the file can open it.`
  - Token লেখার field (লিখলেই বড় হাতের অক্ষরে রূপ নেয়) + বেগুনি **+** বোতাম: টোকেন বৈধ (format মিললে) হলে তালিকায় যোগ; ভুল হলে error `Not a valid RIVO token (expected RIVO1-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX)`; একই token আবার দিলে `Recipient already added`।
  - যোগ করা token তালিকায় ছোট আকারে (`RIVO1-XXXX…শেষ ৪ অক্ষর`) fingerprint আইকনসহ; পাশে লাল delete দিয়ে সরানো যায়।
- **"Expiry"** chips: `Never / 7 days / 30 days / 90 days / 1 year` — ডিফল্ট Settings-এর default expiry।
- বড় বেগুনি বোতাম **"Export .rivo"** (52dp): চাপলে সিস্টেমের **"Save as" (CreateDocument) picker** খোলে; প্রস্তাবিত ফাইলের নাম title থেকে বানানো (অবৈধ অক্ষর `-` দিয়ে বদলে, ছোট হাতের) + `.rivo`। সেভ হলে encryption হয়ে ফাইলে লেখে (বোতামে spinner + `Encrypting…`), নিচে সবুজ ✓ সহ `Saved <filename> (N KB)` এবং আগের পর্দায় snackbar `Exported to <filename>`।
- Recipients থাকলে নিচে হলুদ সতর্ক বার্তা: `Only the selected devices will be able to decrypt this file. Keep a copy if you need it too — add your own token as a recipient as well.`

### ৪.৮ Import (root-level dialog ধারা) — .rivo ফাইল পড়া

প্রবেশপথ: Configs-এর খালি অবস্থার "Import .rivo" বোতাম, Settings→Restore, `.rivo` ফাইলে tap (VIEW), share (SEND), `rivo://import` — সব একই ধারায় আসে। ফাইল picker থেকে একাধিক ফাইল বাছলে একটার পর একটা প্রসেস হয়।

ধাপ ও পর্দা:
1. **Reading**: বন্ধ করা যায় না এমন dialog — `Reading file…` + spinner + `Validating container and decrypting`। ফাইল পড়াই না গেলে → Failed: `Could not read the selected file.`
2. **Password লাগলে**: dialog `Password-protected file` — `This RIVO file is encrypted with a password. Enter it to import.` + Password field; ৬ অক্ষরের কম দিলে `Password must be at least 6 characters`; বোতাম `Cancel` / **"Unlock"** (আবার decrypt চেষ্টা)।
3. **সফল**: dialog `Import complete` —
   - ফাইলের title বড় করে `"<title>"`;
   - device token দিয়ে খুললে সবুজ `Authorized via this device's access token.`; password দিয়ে খুললে `Unlocked with password.`;
   - `Imported (N)` তালিকায় সর্বোচ্চ ৬টা config-এর `• <name> — DNSTT + SSH`; বেশি হলে `…and N more`;
   - duplicate থাকলে হলুদ `N duplicate(s) skipped`;
   - ফাইলের মেয়াদ থাকলে `File expiry: <তারিখ>`;
   - বোতাম **"Done"**। Import হওয়া config গুলো সাথে সাথে Configs তালিকায় আসে।
4. **ব্যর্থ** (dialog `Import failed`, Access Denied হলে শিরোনাম `Access Denied`): আসল কারণ অনুযায়ী বার্তা —
   - ফাইল খালি: `The selected file is empty`
   - ভুল password: `Incorrect password — the file was not modified.`
   - ফাইল বদলানো/নষ্ট: `This file failed its integrity check — it may have been modified or damaged. Import rejected.`
   - RIVO ফাইল নয়: `This is not a valid RIVO file (bad magic, structure or payload).`
   - নতুন format: `This .rivo file uses a newer format version than this build supports.`
   - মেয়াদ শেষ: `This .rivo file has expired and can no longer be imported.`
   - config নেই: `This RIVO file contains no configurations`
   - **অন্য ডিভাইসের জন্য restricted**: লাল বড় বার্তা `Access Denied — This RIVO file is not authorized for this device.` + নিচে পরামর্শ: `The exporter restricted this file to specific device access tokens. Ask them to re-export including this device's token (Settings → Device Access).`

**Import-এর ভেতরের ক্রম (হুবহু)**: header পড়া → format যাচাই (32 MiB-এর বড় ফাইল বাতিল) → নিজের device token বের করা → recipient authorization → মেয়াদ যাচাই → integrity (GCM tag) → decrypt → payload schema যাচাই → **duplicate detection** → সেভ। Duplicate মানে: protocol+host+port+username+password+সব extras হুবহু মিলে যাওয়া config; duplicate গুলো বাদ, বাকিগুলো নতুন id না বদলে (ফাইলের id সহই) ঢোকে; একই ফাইলের ভেতরের পুনরাবৃত্তিও বাদ।

### ৪.৯ Device Access (`device-access`) — এই ডিভাইসের টোকেন

Settings → Access Token Manager → Access token থেকে আসে। Top bar: back + **"Device Access"**।

- পরিচিতি লাইন: `Authorize which devices can open a recipient-restricted .rivo file.`
- **"This device's token"** কার্ড: fingerprint আইকনসহ `App-specific token` ও `Fingerprint XX XX XX …` (টোকেনের SHA-256-এর প্রথম ৮ byte, ছোট পরিচয়-চিহ্ন); নিচে হালকা বেগুনি বাক্সে পুরো টোকেন বড় mono-ধাঁচের লেখায়: `RIVO1-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX` (৮ গ্রুপ)।
- বেগুনি বোতাম **"Copy token"** → clipboard-এ copy হলে লেখা বদলে `Copied to clipboard` হয়।
- **"How recipient export works"** কার্ড (নম্বরওয়ালা ৩ ধাপ):
  1. `The sender picks this device as a recipient when exporting a .rivo file.`
  2. `RIVO wraps the file's encryption key to your token only — no server involved.`
  3. `Only a device whose token matches can decrypt the payload; expiry is checked before decryption.`
- **"Honest limits"** কার্ড (হলুদ ⚠ সারি, সারসংক্ষেপ): অফলাইন ব্যবস্থা — সার্ভার নেই, টোকেন বাতিল করা যায় না; অ্যাপ reinstall/data wipe/ডিভাইস বদলালে টোকেন **বদলে যায়**; এটি client-side নিয়ন্ত্রণ, শক্তিশালী ACL নয়; এক ডিভাইসের টোকেন ফাঁস হলে অন্য ডিভাইস ঝুঁকিতে পড়ে না।
- **"Privacy"** কার্ড (সবুজ ✓): `No identity, account, contact list or advertising ID is used. The token never leaves the device unless you copy or share it yourself.`
- টোকেন তৈরির নিয়ম: ডিভাইস-ভিত্তিক গোপন seed থেকে `HMAC-SHA-256`-এর প্রথম ১৬ byte, বড় হাতের hex-এ ৮ গ্রুপ। একই ডিভাইসে সবসময় একই টোকেন (seed না বদলালে)।

### ৪.১০ Per-app routing (`per-app`) — কোন অ্যাপ tunnel দিয়ে যাবে

Settings → Per-app routing, অথবা Split পর্দার "Choose apps" থেকে আসে।

- Top bar: back + **"Per-app routing"**; নিচে অবস্থা-সারসংক্ষেপ: বন্ধ থাকলে `Everything is tunnelled`, চালু থাকলে `N app(s) tunnelled` (include) বা `N app(s) bypassing` (exclude)।
- **"Split tunneling"** master switch (হালকা বেগুনি কার্ড) + `Applied the next time the tunnel is established` — মানে বদল কার্যকর পরের connect থেকে।
- Mode বোতাম: **`EXCLUDE SELECTED`** (বাছাই করা অ্যাপ tunnel-এর **বাইরে** যাবে) / **`ONLY SELECTED`** (শুধু বাছাই করা অ্যাপ tunnel **দিয়ে** যাবে) — বাছাই করা বেগুনি ভরা।
- ব্যাখ্যা লেখা mode অনুযায়ী:
  - include: `Only the apps ticked below will use the VPN tunnel. All other apps connect directly.`
  - exclude: `Ticked apps connect directly; all other traffic uses the VPN tunnel. Rivo VPN itself always connects directly.`
- **Search**: `Search apps…` (নাম বা package name দিয়ে খোঁজে)।
- সারি: `N of M apps` + ডানে **"Select all"** (বেগুনি; বর্তমান filter-এর সব অ্যাপ যোগ) ও **"Clear"** (লাল; search থাকলে শুধু মেলা গুলো সরায়, না থাকলে সব)।
- **অ্যাপ তালিকা**: ইনস্টল করা সব launchable অ্যাপ (নিজের অ্যাপ বাদ), বর্ণানুক্রমে; প্রতি সারিতে অ্যাপের আসল আইকন (40dp), নাম (Bold), package name (ছোট), ডানে checkbox। সারিতে বা checkbox-এ চাপলেই toggle ও সাথে সাথে সেভ।
- Master switch বন্ধ থাকলে তালিকা আবছা (45% opacity) দেখায় কিন্তু বাছাই করা যায়।
- তালিকা লোড হতে সময় লাগলে `Loading installed apps…`; কোনো অ্যাপ না মিললে `No launchable apps found on this device.` / search-এ না মিললে `Nothing matches "<query>".`

### ৪.১১ Smart Split Tunneling (`split-tunneling`) — একই সেটিংসের চিত্রিত রূপ

**এটি আলাদা কোনো routing ব্যবস্থা নয়** — §৪.১০-র ঠিক একই সেটিংসের সহজ দৃশ্য। এখানে বদলালে PerApp পর্দাতেও বদলে যায় ও উল্টোটাও।

- পরিচিতি: `Choose which apps travel through the VPN tunnel and which connect directly. This is the same routing the Per-App screen edits — one shared system, applied when the tunnel is (re)established.`
- **"Routing mode"** কার্ডে ৩ radio সারি:
  1. `All apps use the VPN` — `Split tunneling off — everything is tunnelled`
  2. `Only selected apps use the VPN` — `Everything else connects directly`
  3. `Selected apps bypass the VPN` — `Selected apps connect directly; the rest are tunnelled`
- **"Effective routing"** কার্ড: বর্তমান অবস্থা অনুযায়ী হিসাব করে দেখায় — `Through the VPN`: (যেমন `All apps (except Rivo VPN itself)` / `N selected app(s)` / `All apps except N bypassed`), `Direct / bypassing`: (যেমন `Rivo VPN itself only` / `Every app not selected` / `N selected app(s) + Rivo VPN itself`); নিচে বেগুনি-গাঢ় Bold করে সিদ্ধান্তের নোট এবং `Changes apply the next time the tunnel is established — reconnect to apply them now.`
- নিচে **"Choose apps"** কার্ড: `N app(s) selected — search, tick, Select all / Clear` + ডানে `OPEN` → PerApp পর্দা।

### ৪.১২ History (`history`)

Home-এর "View all" বা (পরোক্ষে) শেষ হওয়া প্রতিটা session এখানে জমে। Top bar: back + **"History"** + `N sessions`; ডানে লাল **Clear** (🗑) আইকন।

- উপরে ৩টা সারসংক্ষেপ pill (হালকা বেগুনি): **Sessions** (সংখ্যা) | **Total time** (সব session-এর মোট সময়কাল) | **Data** (মোট bytes)।
- প্রতি সারি: বামে ▶ আইকনের টাইল (সবুজ পটভূমি হলে SUCCESS, লালচে হলে FAILED), config নাম (Bold), `তারিখ+সময় · duration`, `⇅ মোট · ↓down ↑up`; ডানে protocol badge।
- ফলাফলের মান: `SUCCESS` (নিজে disconnect করলে service তা SUCCESS/STOPPED হিসেবে লেখে — Home-এর recent তালিকায় STOPPED-ও সবুজ ✓), `FAILED`, `STOPPED`।
- খালি থাকলে: `No sessions yet` / `Every finished tunnel session — duration, bytes transferred, result — is recorded here locally.`
- **Clear**: confirm dialog `Clear connection history?` / `All recorded sessions will be deleted from this device.` / `Cancel` / লাল `Clear`।
- সর্বোচ্চ ২০০টা সাম্প্রতিক entry দেখায় (Home-এ ৩টা)।

### ৪.১৩ Logs (`logs`)

Home-এর logs শর্টকাট/ঘণ্টা, Settings-এর Privacy/Debug সারি থেকে আসে। Top bar: back + **"Logs"** + `N entries`; ডানে দুটো আইকন: **copy** (বেগুনি, 📋) ও **Clear** (লাল 🗑)।

- **Level filter chips**: `ALL / DEBUG / INFO / WARN / ERROR` — বাছাই করা বেগুনি ভরা।
- **Search**: placeholder `Filter logs…` (message ও tag-এ খোঁজে)।
- প্রতি entry: বামে সময় (তারিখ+সময় ফরম্যাটের সংক্ষেপ), ডানে `[LEVEL] TAG` (রঙ: ERROR লাল, WARN হলুদ, বাকি ধূসর; Bold) ও নিচে বার্তা। বার্তা দেখানোর আগে **password/token জাতীয় অংশ নিজে থেকে মাস্ক (redact)** হয়।
- উপরের সংখ্যা filter-এর পরের সংখ্যা (`1 entry` / `N entries`)।
- **Copy আইকন**: বর্তমানে দৃশ্যমান (filtered) সব লগ `<সময়> [LEVEL] TAG: message` আকারে clipboard-এ copy করে (নাম `RIVO logs`)।
- খালি অবস্থা: লগই না থাকলে `No logs yet` / `Connect a tunnel and engine activity will appear here. Credentials and tokens are always redacted.`; filter-এ না মিললে `Nothing matches` / `Adjust the level filter or search text.`
- **Clear**: confirm `Clear all logs?` / `Stored logs will be deleted from this device. Live engine logs are kept in memory only.` / লাল `Clear`।
- সর্বোচ্চ ৫০০টা সাম্প্রতিক লগ দেখায়। লগের উৎস: engine ঘটনা, connect/disconnect, error, validation ব্যর্থতা ইত্যাদি (tag যেমন `dnstt`, `VpnService`, `DNSTT+SSH`)।

### ৪.১৪ Collection detail (`collection/{id}`)

- Top bar: back + collection-এর নাম + `N configuration(s)`; ডানে export আইকন (পুরো collection export)।
- সদস্য config কার্ড: `DN` টাইল, নাম, endpoint, protocol badge; ডানে **×** — চাপলে ওই config collection থেকে সরে যায় (config থাকে, শুধু uncategorized হয়)।
- খালি হলে: `Empty collection` / `Assign configurations to this collection from the Configs tab (multi-select → move).`
- (দ্রষ্টব্য: স্ক্রিন ও route তৈরি আছে; বর্তমান UI-তে Collections tab-এর কার্ড থেকে এখানে আসার tap বাঁধা নেই — §৪.২ দ্রষ্টব্য।)

### ৪.১৫ About (`about`)

Settings → About থেকে আসে। Top bar: back + **"About"**। উপর থেকে নিচে:

- **Brand block**: 84dp বেগুনি গোল-কোণ বাক্সে সাদা **"R"**, **"Rivo VPN"**, tagline `Real VPN engines with honest status — nothing simulated, nothing faked`, নিচে `v<version> (<versionCode>)` — **installed package থেকেই পড়া, hardcode নয়**।
- বর্ণনা কার্ড: `Rivo VPN is an open-source VPN client for Android. It runs genuine protocol engines on your device, encrypts your configurations at rest, and always tells you the truth about what is connected, what failed, and what could not be verified.`
- **"Developer & community"** কার্ড (প্রতিটা সারিতে আইকন + শিরোনাম + বিবরণ + ডানে `Open`):
  - **Telegram Channel** (✈ Send আইকন) — `Announcements and release news` → https://t.me/ItsRivo
  - **Contact Developer** (Forum আইকন) — `Chat with the developer on Telegram` → https://t.me/RivoDev
  - **GitHub repository** — নিচে ছোট করে `github.com/sujonahmeddev/Rivo-VPN`; সারিতে **copy আইকন** (clipboard copy, হলে সবুজ হয়ে যায়) ও `Open` (browser)।
  - **Report an issue** — GitHub issues পেজ (একই copy/Open ধাঁচ)।
  - Telegram খোলার আচরণ: আগে Telegram অ্যাপে খোলার চেষ্টা; না পারলে browser; তাও না পারলে **link clipboard-এ copy করে toast** `No app could open <label> — link copied instead` — কখনো crash বা মৃত বোতাম নয়।
  - নিচে আলাদা কার্ড: **sujonahmeddev** (Bold) + `Independent developer. Contributions and issue reports are welcome on GitHub; support requests are best sent via Contact Developer above.`
- **"Supported protocols"** কার্ড: `The one protocol this app runs` + `DNSTT + SSH — a source-built dnstt client carrying a real SSH session through DNS tunnels. Every other protocol was permanently removed from this app.`
- **"Privacy & terms"** কার্ড:
  - **Privacy Policy** — `How this build handles your data` → dialog-এ স্থানীয় সারসংক্ষেপ (কোনো hosted URL নেই; মিথ্যা link দেখায় না): analytics/accounts নেই, ডেটা ডিভাইসে encrypted, history/logs স্থানীয়, network শুধু ব্যবহারকারীর চালানো ফিচারে। শেষে: `When an official policy is published, this entry will link to it — no URL is shown until one exists.`
  - **Terms of Service** — একইভাবে dialog: hosted terms নেই; Apache-2.0-র শর্তে "as is", নিজের সার্ভার ও আইন মেনে চলার দায়িত্ব ব্যবহারকারীর।
  - **Apache License 2.0** — copy/Open সারি (https://www.apache.org/licenses/LICENSE-2.0)।
- **"Open source licenses"** কার্ড (নাম — লাইসেন্স): Kotlin & Jetpack Compose — Apache-2.0; dnstt — CC0-1.0 / public domain; JSch 0.1.55 — BSD-style; kotlinx.coroutines — Apache-2.0; kotlinx.serialization — Apache-2.0; Room / DataStore — Apache-2.0। নিচে নোট: `Full dependency list: THIRD_PARTY_LICENSES.md in the repository.`
- **"Security model"** কার্ড (৪ সারি, 🛡 আইকন + Bold শিরোনাম + ব্যাখ্যা): **Encrypted at rest** (AES-256-GCM; .rivo-তে PBKDF2), **No analytics** (telemetry/accounts/ads ID নেই; network শুধু চালানো ফিচারে), **Honest engines** (শুধু তালিকাভুক্ত প্রোটোকলেই আসল engine; বাকি সব জোরে ব্যর্থ হয় — ভান করে না), **Device tokens** (client-side সুবিধা, access-control ব্যবস্থা নয়)।
- একদম নিচে হালকা বেগুনি pill: 🛡 `No tracking. No accounts. No cloud.`

## ৫. Design system ও ভাগ করা উপাদান

### ৫.১ রঙ (হুবহু hex)
| নাম | Hex | কোথায় |
|---|---|---|
| Background | `#F8F7FC` | সব পর্দার পটভূমি |
| Card | `#FFFFFF` | কার্ড |
| PrimaryPurple | `#7950E8` | প্রধান বোতাম, আইকন, বাছাই অবস্থা |
| SecondaryPurple | `#A78BFA` | gradient-এর দ্বিতীয় রঙ |
| SoftPurple | `#EEE8FF` | হালকা পটভূমি, chip, টাইল |
| Border | `#E9E2F7` | কার্ডের কিনারা |
| PrimaryText | `#211A31` | প্রধান লেখা |
| SecondaryText | `#817A91` | ছোট/বিবরণ লেখা |
| Success | `#16A36A` | connected, PASS, ✓ |
| Error | `#E5485D` | error, FAILED, delete |
| Warning | `#E8A33A` | reconnecting, মেয়াদ, সতর্কতা |
| PrimaryPurpleDark | `#5B32C9` | গাঢ় বেগুনি লেখা/মান |
| PrimaryPurpleLight | `#B9A3FF` | হালকা বেগুনি |
| GlassWhite | `#CCFFFFFF` | আধা-স্বচ্ছ কার্ড রঙ |
| GlassBorder | `#80FFFFFF` | glass কার্ডের border |

- একটাই **light theme** (dark mode ইচ্ছা করে নেই — Material 3 light scheme, বেগুনি primary)।
- **প্রধান gradient**: `#7950E8 → #A78BFA` (linear) — logo বাক্স, কেন্দ্রীয় + বোতাম, ring।
- অতিরিক্ত অবস্থা-রঙ: success হালকা পট `#E9FBF1`, error হালকা পট `#FDE8EA`, protocol badge পট `#FFF4E0` লেখা `#B06C00`।

### ৫.২ আকার ও ধাঁচ
- **GlassCard**: সাদা আধা-স্বচ্ছ, **24dp** গোল কোণ (অনেক জায়গায় 16–20dp variant), হালকা বেগুনি ছায়া, 1dp সাদা-মিশেল border। চাপ যাওয়া যায় এমন কার্ডে ripple নেই (নীরব press)।
- **Bottom sheet**: সাদা, উপরে 26–30dp গোল কোণ।
- **বোতাম**: প্রধান বোতাম বেগুনি ভরা বা gradient, গোল কোণ 14–16dp; গৌণ বোতাম outline।
- **Bottom bar**: সাদা বার 66dp উঁচু (মোট 78dp এলাকা), উপরে হালকা border; প্রতিটা item আইকন (23dp) + 10sp label; বাছাই করা item বেগুনি ও Bold, বাকি ধূসর। মাঝখানে বার থেকে 18dp উপরে ভাসমান 64dp gradient গোল **+** বোতাম (সাদা 2dp border, বেগুনি ছায়া)।
- **Typography**: Material 3 ডিফল্ট ফন্ট; শিরোনাম ExtraBold/Black, section label ছোট হরফে বেগুনি-ধূসর (`RivoSectionLabel`), কার্ডের label-মান সারি (`DetailRow`: label ধূসর, মান SemiBold)।
- **Icon**: সব Material Icons (Filled)।
- পর্দার ধার: সাধারণত পাশে 18–20dp ফাঁক।

### ৫.৩ ভাগ করা উপাদান (সব পর্দায় একই আচরণ)
- **ProtocolBadge**: ছোট pill — `DNSTT + SSH` (পট `#FFF4E0`, লেখা `#B06C00`, Bold)।
- **StatusDot**: 10dp রঙিন বৃত্ত (status রঙ)।
- **EmptyState**: 88dp হালকা-বেগুনি বৃত্তে 38dp আইকন, Bold শিরোনাম, মাঝখানে ধূসর বিবরণ, ঐচ্ছিক বেগুনি action বোতাম।
- **SpeedGraph**: §৪.১ছ অনুযায়ী; <২ নমুনায় ফাঁকা জায়গা ধরে রাখে (উচ্চতা 140dp স্থির)।
- **GlowingRingButton**: §৪.১ঘ।
- **NewCollectionDialog**: শিরোনাম `New collection`; `Collection name` field (খালি নামে error `Name must not be empty`); `Color` — ৭টা রঙের বৃত্ত: `#7950E8, #A78BFA, #2F5FD0, #087E8B, #16A36A, #E8A33A, #E5485D` (বাছাই করায় গাঢ় বলয়); বোতাম `Cancel` / `Create`।

## ৬. ডেটা মডেল ও সংরক্ষণ

### ৬.১ VpnConfig (প্রতিটা config-এর গঠন)
`id` (UUID), `name` (= Remarks), `protocol` (শুধু DNSTT), `host` (= DNS address/resolver; `:port` থাকতে পারে), `port` (সবসময় 53), `username`, `password`, `createdAt`, `updatedAt`, `expiresAt` (nullable; পেরিয়ে গেলে `isExpired`), `favorite`, `comment`, `collectionId` (nullable), `extras: Map<String,String>` — DNSTT মানগুলো: `nameserver`, `publicKey`, `sshPort`, `dnsTransport` (udp/dot/doh), `dohUrl`, `hostKeyFingerprint`, `keepAlive`, `timeout`, `privateKey`।
- তালিকায় দেখানো endpoint: `host:port` + username থাকলে ` · username`। কখনো password দেখায় না।

### ৬.২ স্থানীয় ডেটাবেস (Room v3)
- `configurations`: password ও extras **AES-256-GCM-এ encrypted** (`CredentialCipher`; key ডিভাইসের গোপন seed থেকে তৈরি — ডিভাইস ছাড়া পড়া যায় না)। এছাড়া `lastConnectedAt`, `connectCount` কলাম আছে।
- `collections`: id, name, color (hex), createdAt।
- `connection_history`: configId, configName, protocol (label লেখা), host, startedAt, durationSeconds, bytesUp/Down, result (SUCCESS/FAILED/STOPPED)।
- `connection_logs`: timestamp, level (DEBUG/INFO/WARN/ERROR), tag, message (লেখার আগেই secret redact করা)।
- পুরনো build-এর অসমর্থিত protocol-এর config লোডের সময় **বাদ পড়ে** (চুপচাপ DNSTT বলে চালানো হয় না)।

### ৬.৩ নির্বাচিত (active) config
`activeConfigId` settings-এ থাকে; Home-এর connect ও Best-Config এই id ব্যবহার করে; মুছে ফেলা হলে Home পরবর্তী সাম্প্রতিক config নিজে বেছে নেয়।

### ৬.৪ ফরম্যাটিং নিয়ম (সব পর্দায় এক)
- Bytes: `0 B`, `999 B`, `1.5 KB`, `… MB/GB` (1024 ভিত্তি); speed = bytes + `/s`; ping: `<0` হলে `—`, নইলে `N ms`।
- Duration: `MM:SS`, এক ঘণ্টার বেশি হলে `H:MM:SS`-ধাঁচ।
- তারিখ+সময়: ডিভাইসের locale অনুযায়ী মাঝারি ফরম্যাট; মেয়াদ: `Expires in Nd` / `Expired <তারিখ>`-ধাঁচের আপেক্ষিক লেখা।

## ৭. ইঞ্জিন ও সংযোগ যেভাবে কাজ করে (আচরণ)

### ৭.১ Connect-এর পুরো ধারা (Home-এর ring থেকে)
1. Service `ACTION_CONNECT` পায় → foreground notification ওঠে (**"Rivo VPN"** শিরোনাম, অবস্থা-লেখা, **"Disconnect"** action বোতাম; notification-এ চাপলে অ্যাপ খোলে)।
2. Settings পড়ে **TUN interface আগে** তোলে (নিচে ৭.৩)। TUN তুলতে ব্যর্থ হলে connect থামে error দিয়ে।
3. Config পড়ে, engine বানায়, socket গুলোকে VPN-এর **বাইরে** দিয়ে পাঠানোর ব্যবস্থা (protect) করে — নইলে নিজের tunnel নিজেই গিলে ফেলত।
4. Engine handshake (§৭.২) — সফল হলে status `CONNECTED`, session timer/counter শুরু, পিং মাপা শুরু, public IP আনা হয়; ব্যর্থ হলে TUN বন্ধ, status `FAILED`, আসল error message Home-এর banner-এ, History-তে `FAILED` entry, error notification (চালু থাকলে)।
5. Disconnect (ring/notification থেকে): engine বন্ধ → TUN বন্ধ → status `DISCONNECTED` → History-তে session entry (নিজে বন্ধ করলে SUCCESS/STOPPED)।

### ৭.২ DNSTT + SSH engine-এর ধাপ
1. **Validation (সেভ ও connect — দুই জায়গাতেই)**: প্রতিটা নিয়ম ভাঙলে আলাদা error লাইন (ইংরেজি হুবহু):
   - `Remarks (name) must not be empty`
   - `DNS address must not be empty (e.g. 8.8.8.8)` / host অবৈধ হলে `DNS address must be an IPv4 literal or a hostname` / `DNS address port must be 1-65535`
   - `Nameserver must not be empty (e.g. t.example.com)` / `Nameserver must be a valid domain (e.g. t.example.com)`
   - `Public key must not be empty (64 hex digits from 'dnstt-server -gen-key')` / `Public key must be exactly 64 hex digits`
   - `Username must not be empty`
   - `Password must not be empty (or provide a private key)` (private key থাকলে লাগে না)
   - `SSH port must be 1-65535` / `SSH port must be a number`
   - `DNS transport must be one of: udp, dot, doh`
   - `DoH URL must start with https:// (e.g. https://resolver.example/dns-query)`
   - `timeout must be between 1 and 300 seconds` / `keepAlive must be >= 0 seconds`
   - Private key থাকলে তাতে `PRIVATE KEY` লেখা না থাকলে error।
2. **dnstt binary খোঁজা**: অ্যাপে প্যাক করা আসল binary (`libdnsttclient.so` নামে, install-এর সময় বের হয়ে আসে); না থাকলে/এই processor-এ না চললে connect সাথে সাথে fail: `… not available on this device (processor type: …)` ধরনের user-facing কারণ (চুপচাপ বা ভুয়া সাফল্য নয়)। সমর্থিত processor: arm64-v8a, armeabi-v7a, x86_64, x86।
3. **dnstt client চালু**: ফাঁকা একটা local port বেছে নিয়ে প্রসেস চালু হয় — transport অনুযায়ী যুক্তি বদলায়: `-udp <resolver>` / `-dot <resolver>` / `-doh <DoH URL>`, সাথে `-pubkey <64hex> <nameserver-domain> 127.0.0.1:<port>`। প্রসেসের নিজের output লগে যায় (Logs পর্দায় দেখা যায়)।
4. **Listener অপেক্ষা**: সর্বোচ্চ ১৫ সেকেন্ড local port খোলার অপেক্ষা; প্রসেস আগেই মরে গেলে বা সময় পেরিয়ে গেলে fail: `The dnstt tunnel did not open its local listener on time (see logs for the client's own error)`; প্রসেস চালুই না হলে `Could not start the dnstt client (...)`।
5. **SSH স্তর**: JSch দিয়ে `127.0.0.1:<ওই port>`-এ SSH — সেখান থেকে dnstt সার্ভারের পেছনের SSH সার্ভারে পৌঁছায়। Password বা PEM private key দিয়ে login; **host key fingerprint** দেওয়া থাকলে SHA-256 মিলিয়ে দেখে (না মিললে প্রত্যাখ্যান); keep-alive ও timeout config থেকে। SSH ব্যর্থ হলে error-কে user-facing ভাষায় বদলে দেখায় (যেমন authentication ব্যর্থ, host key মেলেনি)।
6. **সফল হলে**: লগে `dnstt + SSH tunnel established (<nameserver>) in N ms`; এই সফলতার মোট সময়টাই latency হিসেবে ফেরে (detail sheet-এর Test ও tester এটাই ব্যবহার করে)।
7. **Disconnect**: dnstt প্রসেস বন্ধ (আগে নরম সংকেত, না মানলে জোরে), SSH session বন্ধ, সব stream/channel বন্ধ।

### ৭.৩ TUN ও traffic relay
- TUN ঠিকানা `10.77.0.2/32`, route `0.0.0.0/0` (সব IPv4), MTU settings থেকে, DNS = settings-এর DNS (না পেলে `1.1.1.1`), blocking mode। Per-app সেটিংস এখানেই প্রয়োগ হয় (§৪.১০; নিজের অ্যাপ সবসময় বাইরে)।
- Relay: TUN থেকে কাঁচা **IPv4** packet পড়ে; TCP flow গুলো SSH `direct-tcpip` channel দিয়ে আসল গন্তব্যে; DNS (UDP 53) query relay হয়।
- **জানা সীমাবদ্ধতা (ইচ্ছাকৃত ও লিপিবদ্ধ)**: শুধু IPv4; DNS ছাড়া UDP-তে ICMP unreachable জবাব; IPv6 packet relay হয় না (ফেলে দেওয়া হয়, ভান করা হয় না)।
- প্রতি সেকেন্ডে byte/packet counter থেকে speed হিসাব (millisecond-নির্ভুল হারে)।

### ৭.৪ Kill switch আচরণ
- চালু থাকা অবস্থায় tunnel **অপ্রত্যাশিতভাবে** মরলে: সব route ধরে রাখা একটা **blocking TUN** বসে (কোনো traffic বাইরে যায় না), status `BLOCKED`; notification-এ blockade-এর বিবরণ ও routing mode অনুযায়ী লেখা।
- ব্যবহারকারী নিজে disconnect করলে kill switch **কাজ করে না** (ইচ্ছাকৃত বন্ধ)।
- Home-এর ring চাপলে: BLOCKED অবস্থায় ring চাপ = আবার connect চেষ্টা; disconnect বোতাম/ring-এর দ্বিতীয় চাপে blockade ছেড়ে DISCONNECTED।
- Network ফিরে এলে kill-switch অবস্থা থেকে নিজে থেকে recovery reconnect চেষ্টা হয়।
- এটি app-level সুরক্ষা; OS-level lockdown-এর জন্য Android-এর নিজস্ব "Block connections without VPN" আলাদা (Settings-এর বিবরণে বলা আছে)।

### ৭.৫ Auto-reconnect / Auto-connect নিয়ম
- Connected অবস্থায় default network বদলে/হারালে: auto-reconnect চালু থাকলে status `RECONNECTING`, সর্বোচ্চ **৩ বার** চেষ্টা (লগে `Network change detected — reconnecting (attempt N/3)`); ৩ বার ব্যর্থ হলে হাল ছেড়ে FAILED (লগে `Auto-reconnect gave up after 3 attempts`)।
- Auto-connect: অ্যাপ launch ও boot-এ; Wi-Fi/mobile/SSID নিয়ম: পরিচিত SSID-র নিয়ম এককভাবেই কার্যকর, Wi-Fi/mobile নিয়মের জন্য master Auto connect-ও লাগে। নিয়ম চলমান process ও boot-এ কাজ করে (force-stop থাকলে নয় — Settings-এ সতর্ক লেখা আছে)।

### ৭.৬ .rivo ফাইল ফরম্যাট (RIVO-1) — বানানো ও পড়ার নিয়ম
- Binary: magic `RIVO` (4 byte) + version `1` (1 byte) + flags (password আছে কিনা / recipients আছে কিনা / expiry আছে কিনা) + PBKDF2 iteration সংখ্যা (**120,000**) + প্রতি-ফাইলে আলাদা random salt (32 byte) + plaintext metadata JSON (title, তৈরির সময়, config সংখ্যা, ঐচ্ছিক expiry ও collection নাম) + wrapped key entries + encrypted payload।
- Payload: সব config-এর JSON (schema `rivo/1`)। Encryption: **AES-256-GCM**; content key random (32 byte); password থাকলে PBKDF2-HMAC-SHA256 দিয়ে বের করা key দিয়ে content key wrap করা; প্রতিটা recipient token-এর জন্যও একইভাবে আলাদা wrap (`SHA-256("RIVO-RECIPIENT:" + token)` পরিচয়ে); কেউ না থাকলে open-entry (তবু encrypted)।
- **Integrity**: পুরো header GCM-এর AAD হিসেবে বাঁধা — metadata বদলালেও decrypt fail হবে (Tampered error)।
- সীমা: ফাইল সর্বোচ্চ **32 MiB**; password কমপক্ষে **৬ অক্ষর**; expiry থাকলে import-এর সময় এখনকার সময়ের সাথে মিলিয়ে আগেই বাতিল।
- Metadata plaintext থাকে (title/তারিখ দেখা যায়), কিন্তু config গুলো সবসময় encrypted payload-তে।

### ৭.৭ Device token (টোকেনের নিয়ম)
- Format: `RIVO1-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX` (প্রতিটা গ্রুপ ৪টা বড়-হাতের hex)।
- তৈরি: ডিভাইসের গোপন seed-এর উপর HMAC-SHA-256, প্রথম ১৬ byte। একই ডিভাইসে স্থির; ফিঙ্গারপ্রিন্ট = পুরো token-এর SHA-256-এর প্রথম ৮ byte (`XX:XX:…` আকারে) — শুধু চেনার জন্য, গোপন নয়।
- যাচাই নিয়ম: `^RIVO1(-[0-9A-F]{4}){8}$` — এর বাইরে হলে Export-এ recipient হিসেবে নেওয়া হয় না।

### ৭.৮ Permission ও manifest আচরণ
- ব্যবহার: `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE` (SSID নিয়মের জন্য), `CHANGE_NETWORK_STATE`, `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_SPECIAL_USE` (VPN service), `POST_NOTIFICATIONS` (Android 13+ runtime-এ চায়), `RECEIVE_BOOT_COMPLETED` (BootReceiver), ইনস্টল করা অ্যাপের তালিকার জন্য LAUNCHER queries। Location/contacts ফোন নম্বর জাতীয় **কিছুই নেই**।
- VPN permission Android-এর সিস্টেম dialog দিয়ে (প্রথম connect-এ)।

## ৮. Build ও dnstt binary (AI Studio-কে জানাতে হবে)

- dnstt client অ্যাপের ভেতরে আগে থেকে তৈরি binary হিসেবে থাকে না — **build-এর সময়** upstream dnstt-এর নির্দিষ্ট (pinned) source commit নামিয়ে, তার checksum মিলিয়ে, Go দিয়ে ৪টা processor-এর জন্য compile হয়; ফল `libdnsttclient.so` নামে অ্যাপে ঢোকে এবং Android install-এর সময় তা extract হয়ে চালানোর যোগ্য হয় (`useLegacyPackaging = true` — এটি না থাকলে binary ফোনে বের হয় না, connect সবসময় fail করে)।
- Release বিল্ডে R8 minify চালু; signing বাইরে থেকে (keystore) দেওয়া হয় — কোডে কোনো password থাকে না।
- Unit test রয়েছে: format, token, duplicate, validation, speed হিসাব ইত্যাদির (rebuild-এ আচরণ মেলাতে এই নিয়মগুলোই ভিত্তি)।

## ৯. সততা নীতি (পুরো অ্যাপের দর্শন — rebuild-এও রাখতে হবে)

1. কিছু সত্যিকারে না চললে **ভুয়া সাফল্য দেখানো হয় না** — আসল error দেখানো হয়।
2. লগ/ইতিহাসে যা লেখা হয় তা আসল ঘটনা; লগে password/token গোপন অংশ দেখানোর আগেই মাস্ক হয়।
3. যেসব নথি/সুবিধা নেই (hosted Privacy Policy, অন্য প্রোটোকল) — মিথ্যা link বা নাম দেখানো হয় না; সত্যি কথাটা লিখে দেওয়া হয়।
4. Version সবসময় installed package থেকে; কোনো সংখ্যা hardcode নয়।

## ১০. পরিবর্তনের খাতা (মালিকের নির্দেশে যোগ করা — উপরের বর্ণনায় ইতিমধ্যে মেলানো)

1. **+ বোতামে নতুন ধারা (Select Protocol):** নিচের বারের + এবং Configs-এর ভাসমান + এখন সরাসরি config editor খোলে না। প্রথমে **Add VPN — Select Protocol** পর্দা আসে (§৪.২ক; shield ছবি, "Available" ব্যাজসহ একমাত্র DNSTT + SSH কার্ড, "More protocols will be available in future updates." নোট, পুরো চওড়া "Next >" বোতাম), Next চাপলে DNSTT + SSH Configuration ফর্ম। আগের Quick Actions bottom sheet (Import/Export/New Collection/DNSTT + SSH) **বাদ** — ওই কাজগুলো Configs পর্দা, Collections tab, Settings ও ফাইল খোলা থেকে আগের মতোই হয়। route যোগ হয়েছে: `add-vpn`।
2. **Editor-এর নতুন সাজ (মালিকের দেওয়া ছবি অনুযায়ী):** উপরে back arrow + দুই লাইনের "DNSTT + SSH Configuration" শিরোনাম + বেগুনি গোল "?" আইকন; বেগুনি wave হেডারে protocol কার্ড ("Configure your server details"); আইকনসহ সাদা field কার্ড; collapsible "Advanced Settings (Optional)"; নিচে বড় gradient **"Save Configuration"** বোতাম (উপরের Cancel/Save টেক্সট-বোতাম বাদ)।
3. **[বাতিল — এন্ট্রি ৪ দেখুন]** মাঝামাঝি সিদ্ধান্ত ছিল Address = DNS Address, Port = SSH Port এবং Nameserver + Public Key Advanced-এর ভেতরে। মালিকের আসল reference ছবি দেখে এটি বাতিল হয়েছে।
4. **আসল ছয়টা field-ই প্রধান (চূড়ান্ত):** ফর্মের প্রধান field ছয়টাই — **Remarks, DNS address (ডিফল্ট `8.8.8.8`, "?" help সহ), Nameserver (`ns.example.com`), Public key, Username, Password** — এই ক্রমে (§৪.৩)। SSH Port ও বাকি ঐচ্ছিক মান Advanced Settings-এর ভেতরেই থাকে। ডেটা মডেল (VpnConfig) অপরিবর্তিত — শুধু পর্দার সাজ বদলেছে।
