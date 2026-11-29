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
- `MainActivity` `AppCompatActivity`; অ্যাপ চালু হলে সাথে সাথে import intent পরীক্ষা করে

## ৩. গ্লোবাল আচরণ (পুরো অ্যাপজুড়ে)

### ৩.১ Navigation নীতি
- নিচের বার **শুধু ৪টা tab পর্দায়** (Home/Configs/Tools/Settings) দেখা যায়; push পর্দায় (editor, logs, about ইত্যাদি) বার থাকে না।
- Tab বদলানোর একটাই নিয়ম: Home-কে root ধরে pop + state save/restore। একই tab-এ আবার চাপলে কিছু হয় না (duplicate তৈরি হয় না)। প্রতিটা tab-এর scroll/search অবস্থা tab বদলালেও টিকে থাকে।
- Android Back: যেকোনো tab থেকে Back চাপলে **Home**-এ ফেরে; Home থেকে Back চাপলে অ্যাপ বন্ধ। Push পর্দা থেকে Back আগের পর্দায় ফেরে।
- Snackbar: গাঢ় (`#211A31`) পটভূমি, সাদা লেখা। দেখায়: config সেভ হলে `"DNSTT + SSH configuration saved"`, export শেষে `"Exported to <filename>"`, collection তৈরি হলে `"Collection "<name>" created"`, একাধিক ফ
...[truncated 61501 chars]