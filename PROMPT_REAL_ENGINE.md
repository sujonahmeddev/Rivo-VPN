# Prompt — শুধু DNSTT+SSH engine 100% আসল করা (কোনো ফিচার ছোঁবে না)

> ব্যবহার: নিচের prompt-টি copy করে AI Studio-র আগের চ্যাটে paste করুন।
> এটি ChatGPT-র prompt-এর নিরাপত্তা-সংশোধিত সংস্করণ — Access Token/Expiry
> মোছার মতো বিপজ্জনক নির্দেশ বাদ, শুধু engine-এ সীমাবদ্ধ।

---

```
Your ONLY job in this task: make the DNSTT + SSH connection in this Rivo
VPN project genuinely real and reliable on all supported devices. The app,
its UI, and every feature already work as designed — the connection engine
is the only part in scope. Read the preservation rules first; they
override everything else.

====================================================================
0. ABSOLUTE PRESERVATION — DO NOT TOUCH ANY OF THIS
====================================================================
Do not remove, disable, rename, or "clean up" ANY existing feature,
screen, setting, or file format behaviour, including (not exhaustive):
- Device Access Token system (RIVO1 tokens, Device Access screen,
  Settings "Access Token Manager") and recipient-restricted export.
- Export/import with OPTIONAL password (password switch may be OFF),
  recipients, expiry chips, duplicate skipping, Access Denied flow.
- File Lock, export message + channel link, and QR share/import, if
  present in the repo you receive.
- PlusMenu flow, "Select Protocol" screen, config editor exactly as it
  currently looks (fields: Remarks, DNS address, Nameserver, Public key,
  Username, Password; any advanced inputs as they currently are).
- Home, Configs (sort/search/favorites/multi-select/collections/detail
  sheet), Config Tester, all Tools, History, Logs, Per-app routing,
  Split tunneling, kill switch, auto-connect and SSID rules, About.
- The existing .rivo format: keep reading every file the app could
  already read; extend compatibly only, never break old files.
- Encrypted credential storage; never store or log passwords in plain
  text.
You may NOT change any UI layout, text, colours, navigation, or settings.
If a real-engine problem seems to require a UI/feature change, STOP and
report it as a blocker instead of changing it.

====================================================================
1. FIELD MAPPING (connect the existing fields, change nothing)
====================================================================
- Remarks = display name only.
- DNS address = DNS resolver IP for the DNSTT transport (validate IPv4,
  and IPv6 if supported). Never confuse it with the nameserver.
- Nameserver = the DNSTT server domain (validate hostname format).
- Public key = DNSTT server public key, exactly 64 hex characters;
  enforce that and use it for server verification. It is NOT an access
  token.
- Username / Password = SSH credentials; pass to the SSH client; never
  log them; keep them in the existing secure storage.
Never invent or silently default a missing credential.

====================================================================
2. REAL DNSTT CLIENT
====================================================================
- Use the genuine upstream dnstt client, built from source. Pinned,
  verified source (public domain / CC0):
    commit:  b2e9bbc2d95a91a265dc43191c673085243040ce
    tarball: https://codeload.github.com/samanajd2/dnstt/tar.gz/b2e9bbc2d95a91a265dc43191c673085243040ce
    sha256:  bfaf91995ba3b387660394c27340917dbfd5b2ca22e8fbd10250519b7a64e374
  Fail the build if the hash does not match. Do not substitute another
  tunnel, an HTTPS proxy, or any simulation.
- Build ./dnstt-client with Go for arm64-v8a (arm64), armeabi-v7a
  (arm GOARM=7), x86_64 (amd64), x86 (386), installed as
  app/src/main/jniLibs/<abi>/libdnsttclient.so (this already happens in
  CI; the binaries are executables, useLegacyPackaging must stay true).
  If CGO_ENABLED=0 fails with "requires external (cgo) linking", retry
  that ABI with CGO_ENABLED=1 and the NDK clang (API 24 triples). Build
  each ABI as its own step and assert the output exists (test -s).
- Runtime: launch the client with the configured resolver, nameserver
  domain and public key; expose a local endpoint (127.0.0.1) for SSH;
  detect process death/timeout and surface an honest error; kill the
  process cleanly on disconnect. Never claim "binary missing" silently —
  keep the existing honest error if the ABI is genuinely unsupported.

====================================================================
3. REAL SSH OVER THE DNSTT TUNNEL
====================================================================
- Run the SSH client (JSch is already integrated — keep it unless you
  can prove it broken) THROUGH the local DNSTT endpoint, with the
  configured username/password.
- Host-key verification must be secure: record the server host key on
  first successful connection (trust on first use, stored in app-private
  storage) and verify it on every later connection; reject and report
  on mismatch. NEVER disable host-key checking globally.
- Handle auth failure, timeout, and server rejection with honest,
  specific errors. Close sessions/sockets on disconnect; support
  reconnect after tunnel interruption.
- Open SSH dynamic (SOCKS) forwarding and hand it to the existing TUN
  relay. The real chain is: VpnService TUN -> TUN relay -> SSH SOCKS ->
  DNSTT tunnel -> SSH server -> internet.

====================================================================
4. VPN SERVICE + TRAFFIC (honesty rules)
====================================================================
- Keep the existing VpnService/TUN architecture; fix only what is
  broken. Establish TUN only after: DNSTT process is up and its local
  endpoint accepts connections, AND SSH is authenticated, AND the SOCKS
  forwarder is listening. Only then may the UI show Connected (use the
  existing connection-state UI and stages).
- Avoid routing loops (the tunnel's own DNS/SSH traffic must bypass the
  TUN), set a sane MTU, and clean up fd/sockets/processes on stop,
  service destroy, and network changes (Wi-Fi <-> mobile data).
- UDP: forward it only if the SSH SOCKS path genuinely supports it;
  otherwise state the limitation in your report. NEVER fake UDP support.
- Report "Connected" is forbidden until real traffic can flow; a build
  success or an SSH login alone is NOT a working VPN.

====================================================================
5. ALL-DEVICE RELIABILITY
====================================================================
- Keep minSdk 24, targetSdk/compileSdk as they are. Support the four
  ABIs above; if one genuinely cannot be built, report why instead of
  shipping a fake binary.
- Respect current Android rules already handled in the app: VPN consent,
  foreground-service notification/type, background limits. Do not add
  permissions beyond what exists (camera is already used for QR import
  if present).
- Survive screen lock, app backgrounding, temporary network loss, and
  process recreation as far as Android allows; on unrecoverable failure
  land in an honest Failed/Disconnected state, never a stuck spinner.

====================================================================
6. VALIDATION + ERRORS (no UI changes)
====================================================================
Validate before connecting and report through the existing UI: invalid
DNS address, invalid nameserver, public key not 64 hex, missing
username/password, DNS timeout, DNSTT handshake/pubkey failure, SSH
auth failure, SSH timeout, host-key mismatch, TUN failure. Each failure
must stop the connection attempt and clean up partial resources.

====================================================================
7. CI, SIGNING, AND TEST HONESTY
====================================================================
- Preserve the existing GitHub Actions workflow and the existing signing
  setup (environment-secret based). NEVER create a new keystore, never
  commit binaries or secrets, never hardcode credentials. If a signing
  secret is missing in CI, report the exact missing name.
- You cannot run a real DNSTT/SSH server or a physical phone here. Unit
  tests, lint, builds, and APK binary checks (all 4 ABIs present and
  deflated/extractable) are required and must pass; the end-to-end
  server/device test must be reported as BLOCKED (owner will test on a
  real device) — NEVER mark it passed without a real server test.

====================================================================
8. WORKFLOW + FINAL REPORT
====================================================================
First AUDIT the existing engine (dnstt launch, SSH, TUN relay, service)
and list what is actually broken versus already correct. Then make the
SMALLEST changes that fix the broken parts — do not rewrite working
components, do not restructure packages, do not reformat unrelated code.
Final report must state, with evidence: (1) what was broken and what you
changed, file by file; (2) dnstt source + hash verification; (3) per-ABI
build results; (4) SSH host-key strategy implemented; (5) exact moment
the UI may show Connected; (6) TCP/UDP truth; (7) tests run and results;
(8) what remains BLOCKED for the owner's real-device test; (9) explicit
confirmation that no feature, screen, setting, or format behaviour was
removed or changed.
```

---

## নোট (মালিকের জন্য)
1. এই prompt নিরাপদ: engine ছাড়া কিছুই বদলাতে পারবে না — Access Token,
   Expiry, optional password, PlusMenu, সব ফিচার নাম ধরে সংরক্ষিত।
2. AI Studio আসল সার্ভার/ফোন টেস্ট করতে পারবে না — সেটা BLOCKED বলতে বাধ্য
   করা হয়েছে, মিথ্যা PASS বলতে পারবে না।
3. ফলাফলের পর CI সবুজ + APK-তে ৪ ABI binary এলেই ফোনে Connect টেস্ট করবেন।
