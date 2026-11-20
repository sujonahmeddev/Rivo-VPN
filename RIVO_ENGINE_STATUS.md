# RIVO VPN — Engine Status

Last updated: 2026-11-19 · Detail/provenance: `docs/ENGINES.md` (kept in repo)

| Engine | Integration | Startup/shutdown | Socket protection | Health check | Status |
|---|---|---|---|---|---|
| Xray-core (libv2ray.aar v26.11.9, SHA-256 pinned in CI) | gomobile AAR, `XrayRuntime` init once/process, per-connect `startLoop` on 127.0.0.1 SOCKS inbound | `startLoop`/`stopLoop` under lock; inbound probe before READY | Native core sockets cannot call `VpnService.protect()`; relies on own-app TUN exclusion (documented constraint) | Local inbound accept probe (2.5 s bounded) | Bundled; unit-tested config builder; **not device-verified** |
| SSH (JSch 0.1.55) | Pure-Java, `SshTunnelEngine`, direct-tcpip per flow | Session connect with timeout; disconnect closes session | All sockets via fail-closed `newProtectedSocket` (BUG-001 fix) | Real SSH handshake + optional host-key pin | Bundled; **not device-verified** |
| SSH transports (TLS / WebSocket) | Same engine, `Transport.TLS`/`WEBSOCKET` | TLS handshake before SSH; RFC 6455 upgrade verified | Same protected base socket | TLS + SSH handshake | Bundled; **not device-verified** |
| DNSTT client (pinned source build) | `ProcessBuilder` subprocess from `nativeLibraryDir`, env cleared | SIGTERM → 3 s → SIGKILL; stderr drained to engine log | Subprocess sockets (same UID) rely on own-app TUN exclusion; SSH delegate uses loopback (exempt) + inherited protector | Local listener wait (15 s, early-exit detection) | Bundled; **not device-verified** |
| HTTP/SOCKS proxy (in-tree) | `ProxyTunnelEngine` | Probe handshake at connect; per-flow CONNECT | Fail-closed protected sockets per flow | Real greeting/auth at connect | Bundled; **not device-verified** |
| SSR / Hysteria2 / OpenVPN / SlowDNS / raw TLS | `NotBundledEngine` validators | n/a | n/a | n/a | **Not bundled** — connect fails honestly |

Engine lifecycle rules now enforced: crash/failure surfaces the engine's own
error text (never a fake success); `cleanup()` is idempotent; the VPN service
owns engine teardown on disconnect, failure, revoke and network-loss reconnect
(max 3 attempts).
