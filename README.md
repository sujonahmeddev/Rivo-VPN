# Rivo VPN — Release APK

This repository is the **official release home of Rivo VPN**.
Signed production APKs are published here under **Releases**.

## 📥 Download — কোন ফোনে কোন APK?

Go to the **Releases** tab and download from the **latest version**:

| ফোন | ফাইল |
|---|---|
| ✅ **New phones (2019+, 64-bit)** | `RivoVPN-v1.1.8-NEW-PHONES-arm64.apk` |
| 📟 **Old phones (32-bit)** | `RivoVPN-v1.1.8-OLD-PHONES-arm32.apk` |
| ❓ **Not sure — সব ফোনে চলে** | `RivoVPN-v1.1.8-ALL-PHONES-universal.apk` |
| 💻 PC emulators | `RivoVPN-v1.1.8-PC-EMULATOR-x86_64.apk` / `-x86.apk` |

### জনপ্রিয় মডেল অনুযায়ী (সংক্ষেপে)
- **arm64:** Samsung Galaxy S8+, Note 8+, A30+ (2019+), M/F 2020+ · Redmi Note 8+, Redmi 9+, Poco X/M/F, Mi 9+ · Vivo Y20+, V20+ · Oppo A54+, Reno, Realme 8+, Narzo · Infinix Hot 10+, Note 10+ · Tecno Spark 8+, Camon 17+ · Pixel, OnePlus (সব)
- **arm32:** Samsung Galaxy J (সব), A10/A20 (2018) · Redmi 5A/6A/7A/8A · Vivo Y11/Y91/Y93/Y95 · Oppo A3s/A5s, Realme C1/C2 · Infinix Hot 8-এর আগের · 2018 বা তার আগের সব ফোন

📖 **১,২৮৮+ মডেলের নামের তালিকা → [DEVICE_MODELS.md](DEVICE_MODELS.md)** · যাচাইয়ের নিয়ম → [DEVICE_GUIDE.md](DEVICE_GUIDE.md)

## 🤖 তালিকায় আপনার ফোন নেই? AI দিয়ে জেনে নিন
1. এই repo-র লিংক কপি করুন: `https://github.com/sujonahmeddev/Rivo-VPN`
2. যেকোনো AI-কে (ChatGPT/Gemini/Claude) লিখুন: *"এই repo-টা পড়ো: https://github.com/sujonahmeddev/Rivo-VPN — আমার ফোনের মডেল: [আপনার মডেল] — আমি কোন APK ডাউনলোড করবো?"*
3. AI এই repo-র গাইড পড়ে সঠিক ফাইলের নাম বলে দেবে।

## Protocols included
DNSTT + SSH · SSH · VLESS (+Reality) · VMess · Trojan · Shadowsocks / ShadowsocksR / Shadowsocks 2022 · Hysteria2 · TUIC · WireGuard · Proxy (SOCKS/HTTP) · RAW config (JSON)

## Notes
- Minimum Android: **6.0 (API 23)** and above.
- Only APKs signed with the official Rivo signing key are published here.
  If Android refuses an update (signature mismatch), uninstall the old
  build first — needed only when switching from a debug/unsigned build.
- Each `.sha256` file lets you verify your download is genuine.

---
*App source code is maintained in a separate private project. This repo
exists purely to distribute verified release builds.*
