# Fix Prompt — চতুর্থ রাউন্ড (CI সবুজ + সব Protocol + Android 6→সর্বশেষ, সব ডিভাইস)

> ব্যবহার: নিচের prompt-টি copy করে AI Studio-র আগের চ্যাটে paste করুন।

---

```
This is the biggest update so far for the Rivo VPN project. Follow the
parts in order. Work carefully: nothing existing may break.

====================================================================
0. PRESERVATION (overrides everything)
====================================================================
- Do not remove/alter ANY existing feature, screen, or behaviour:
  DNSTT+SSH engine as it is now, Device Access Token (RIVO1) + recipient
  export, optional-password export/import + expiry + Access Denied,
  File Lock (+log/tester redaction), export message+link, QR share/scan,
  PlusMenu, Collections, Favorites, Config Tester, Tools, History, Logs,
  Per-app routing, Split tunneling, Kill switch, Auto-connect/SSID rules,
  Settings as currently organised, minimal-text style, and the .rivo
  format (extend compatibly only; every file the app reads today must
  still read after this update).
- Existing DNSTT+SSH configs in users' storage must keep working
  untouched (DB changes must be migrations, never resets).

====================================================================
PART 1 — Make CI fully green FIRST
====================================================================
CI currently fails at the combined "Run unit tests and Android Lint"
step (a KSP error is annotated:
"ApplicationManager.getApplication() is null"). Split it into two
separate steps — "Run unit tests" (gradle :app:testDebugUnitTest) and
"Run Android Lint" (gradle :app:lintDebug) — read the FIRST real error
from the failing step's log, and fix the ROOT CAUSE (likely the KSP /
Kotlin version pairing in gradle/libs.versions.toml: align the KSP
version with the Kotlin version, or apply the documented workaround;
do not just delete tests or disable lint). Done = the whole workflow
passes: tests, lint, APK, 4-ABI dnstt verification.

====================================================================
PART 2 — New protocols (the core of this update)
====================================================================
2.1 CORE RULE (size control): use ONE additional core only — sing-box
    (libbox) — for every new protocol below. It natively supports
    VLESS+Reality, VMess, Trojan, Shadowsocks incl. 2022, Hysteria2,
    TUIC, WireGuard, SOCKS, HTTP. Build it in CI from a pinned official
    release (pin the exact version + verify its checksum the same way
    dnstt is verified), for all 4 ABIs, and keep APK size sane: also
    emit per-ABI split APKs in CI. ShadowsocksR is the ONLY exception:
    if the core cannot do it, add the smallest possible component for
    SSR alone or report it as a blocker with evidence — do not add a
    second full core.
2.2 DATA MODEL: extend VpnConfig so a config has a protocol type:
    DNSTT_SSH (existing, untouched), SSH, VLESS, VMESS, TROJAN,
    SHADOWSOCKS (subtype SS / SSR / SS2022), HYSTERIA2, TUIC,
    WIREGUARD, PROXY (subtype SOCKS / HTTP), RAW_JSON. Store
    protocol-specific values in typed fields plus a protocolData JSON
    for the rest; DB migration required; .rivo payload carries the new
    fields compatibly (old readers ignore unknown keys). Duplicate
    detection must include the protocol type.
2.3 SELECT PROTOCOL SCREEN: keep the existing screen/design and add one
    card per type (11 cards total): DNSTT + SSH (existing), SSH, VLESS,
    VMess, Trojan, Shadowsocks, Hysteria2, TUIC, WireGuard, Proxy,
    RAW config (JSON). Same one-line style, same "Available" treatment.
2.4 EDITORS (new screens in the existing editor design; every editor
    also has a "Paste link" action that fills the fields from the
    standard share link — vless://, vmess://, trojan://, ss://, ssr://,
    hysteria2://, tuic://, wg:// — and invalid links give a clear error):
    - SSH: Remarks, Host, Port, Username, Password (reuse the DNSTT+SSH
      engine's SSH half; no DNSTT fields).
    - VLESS: Remarks, Address, Port, UUID, Flow, Transport
      (tcp/ws/grpc/httpupgrade), Security (none/TLS/Reality), SNI,
      Fingerprint, Reality public key + short ID (shown when Reality).
    - VMess: Remarks, Address, Port, User ID, Alter ID, Encrypt method
      (auto/aes-128-gcm/chacha20-poly1305/none), Transport, TLS type.
    - Trojan: Remarks, Address, Port, Password, Transfer protocol,
      Header type, TLS type, SNI.
    - Shadowsocks: Remarks, Address, Port, Type switch
      (Shadowsocks/ShadowsocksR/Shadowsocks2022), Method (per type),
      Password; SSR adds Protocol + Obfs (+ params); 2022 uses the
      2022-blake3 methods.
    - Hysteria2: Remarks, Address, Port, Password, Obfs (none/salamander)
      + Obfs password, SNI.
    - TUIC: Remarks, Address, Port, UUID, Password, Congestion (bbr),
      ALPN, SNI.
    - WireGuard: Remarks, Endpoint (host:port), Private key, Peer
      public key, Pre-shared key (optional), Local address, MTU.
    - Proxy: Remarks, Address, Port, Type switch (SOCKS/HTTP),
      Username + Password (optional).
    - RAW config (JSON): Remarks + one large JSON field, validated as
      a sing-box config; runs as-is.
    Validation everywhere: address/host required, port 1-65535, UUID
    format where relevant, keys non-empty; errors inline like existing
    screens. All editors save into the same Configs list; protocol
    badge shows the type (Shadowsocks badge shows its subtype, Proxy
    badge shows SOCKS/HTTP).
2.5 CONNECT: for new protocols, generate the sing-box config from the
    stored fields at connect time and run libbox inside the EXISTING
    VpnService (pass the TUN fd the same way the app already manages
    TUN; kill switch, per-app routing, split tunneling, logging stages
    and the connection-state UI must work for new protocols too —
    "Connected" only when the core reports the outbound ready and
    traffic can flow). DNSTT+SSH and SSH keep their existing engine.
    Config Tester must support every new protocol (reachability +
    handshake stages; locked configs still leak nothing).
2.6 EVERYTHING ELSE APPLIES EQUALLY: new-protocol configs can be
    exported/imported (.rivo + QR), locked, carry the message/link,
    be favourited/collected/tested — with the same rules as DNSTT+SSH
    configs. Share links can also be imported from the Import flow
    (paste a link -> create the config directly).

====================================================================
PART 3 — Works on EVERY device: Android 6 to the latest
====================================================================
- Lower minSdk from 24 to 23 (Android 6.0) and verify every dependency
  used (Compose, CameraX, libbox, ZXing, Room) still supports API 23;
  replace/pin any that does not. The app must install and run from
  Android 6 up to the latest Android version without crashing.
- Keep ALL FOUR ABIs (arm64-v8a, armeabi-v7a, x86_64, x86) for both
  native cores — old Android 6 devices are mostly 32-bit; dropping
  armeabi-v7a is forbidden. Keep useLegacyPackaging=true.
- No device-specific hacks that exclude brands; handle low-RAM/old
  devices gracefully (no heavy work on the main thread; core startup
  timeout with an honest error instead of a hang).
- Do not raise targetSdk/compileSdk in this update unless a dependency
  forces it; existing behaviour on new Android versions must not regress.

====================================================================
ACCEPTANCE — verify and report PASS/FAIL per item
====================================================================
1. CI fully green end-to-end (split test/lint steps; root cause stated).
2. All 11 cards on Select Protocol; each editor saves a config that
   appears in Configs with the right badge; Paste link fills each editor
   (one valid + one invalid link per protocol tested in unit tests).
3. Unit tests: model/migration round-trip for every new protocol type;
   share-link parsers; Shadowsocks/Proxy subtype switching keeps data;
   sing-box config generation produces valid JSON for each protocol
   (parse it back with a JSON parser and assert key fields).
4. A DNSTT+SSH config created before this update still connects-ready
   (data untouched by migration) and still exports/imports; locked and
   message-carrying configs of NEW protocols import with lock+message.
5. minSdk is 23; CI builds all 4 ABIs for dnstt AND libbox; per-ABI
   split APKs are produced; report the resulting APK sizes.
6. Every previously passing test still passes. End-to-end server/device
   connection tests are reported as BLOCKED (owner tests on real
   devices) — never claim a protocol "works" without a real server.
Final reply: files changed per part, the CI root cause found in Part 1,
pinned sing-box version + size numbers from item 5, PASS/FAIL list, and
explicit confirmation that no existing feature was removed or altered.
```

---

## নোট (মালিকের জন্য)
1. বড় কাজ — AI ধাপে ধাপে করবে: আগে CI সবুজ, তারপর protocol, শেষে Android 6 সমর্থন।
2. আসল প্রমাণ আগের মতোই: CI সবুজ + ফোনে আসল সার্ভার দিয়ে প্রতিটা protocol টেস্ট।
3. ShadowsocksR-এ core-জটিলতা আছে — AI আটকালে BLOCKED বলতে বলা আছে, জোর করে ভুয়া বানাবে না।
