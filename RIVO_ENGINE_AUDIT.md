# RIVO VPN — Engine Audit (Part 3)

Last updated: 2026-11-20 · Provenance detail: `docs/ENGINES.md`

| Engine group | Upstream / license | Android/ABI | Startup–shutdown | Socket handling | Audit result |
|---|---|---|---|---|---|
| Xray Core (VMess, VLESS, Trojan, SS, SS2022, WireGuard-out, RAW) | AndroidLibXrayLite v26.11.9 / MPL-2.0 + MIT packaging; AAR SHA-256 pinned & verified every CI build | gomobile AAR: arm64-v8a, armeabi-v7a, x86_64 (CI payload check) | `XrayRuntime` init once/process; per-connect `startLoop` on 127.0.0.1 SOCKS inbound; inbound-accept probe before READY; `stopLoop` under lock | Native sockets can't call `VpnService.protect()` → own-app TUN exclusion (documented constraint) | Integration sound; **runtime never executed in tests** (native) |
| SSH Engine (SSH, SSH+TLS, SSH+WS) | JSch 0.1.55, BSD-style; **unmaintained upstream (2018)** — accepted, documented risk | Pure Java, all ABIs, minSdk 24 OK | Session connect w/ timeout; host-key pinning (SHA-256) or loud first-use warning; disconnect closes session | All sockets via fail-closed `newProtectedSocket` (BUG-001 fix, merged in PR #3) | Sound; no server-side test exists |
| DNSTT Engine | dnstt (CC0/public domain), pinned commit, tarball SHA-256 verified; Go source build in CI for 3 ABIs | `libdnsttclient.so` subprocess from `nativeLibraryDir`, env cleared | Listener-wait 15 s w/ early-exit detection; SIGTERM→3 s→SIGKILL; stderr drained to log | Subprocess (same UID) relies on own-app TUN exclusion; SSH delegate on loopback (exempt) + inherited protector | Sound; live test BLOCKED |
| WireGuard Engine | via Xray-core wireguard outbound (userspace, `noKernelTun`) | as Xray | as Xray | as Xray | No kernel/native WG — honestly labelled "via Xray-core" everywhere |
| Shadowsocks Engine | via Xray-core (incl. 2022-blake3) | as Xray | as Xray | as Xray | Sound at config level |
| ShadowsocksR Engine | **none** — no maintainable upstream; Xray removed SSR | — | — | — | Validation-only engine, honest fail-fast; NOT bundled |
| Built-in Proxy (SOCKS4/5, HTTP) | In-tree RFC 1928/1929, SOCKS4a, HTTP CONNECT | Pure Kotlin/Java sockets | Probe handshake at connect; per-flow CONNECT; timeouts enforced; `soTimeout` cleared post-handshake | Fail-closed protected sockets incl. optional upstream SOCKS5 chain | **Loopback-verified this branch** (9 integration tests) |
| Hysteria2 / OpenVPN / SlowDNS / raw TLS | none bundled | — | — | — | Validation-only, UI-badged, never faked |

Lifecycle rules verified in source: engine errors surface verbatim; cleanup
idempotent; service owns teardown on disconnect/failure/revoke/reconnect
(≤3 attempts); statistics are real relay counters only.
