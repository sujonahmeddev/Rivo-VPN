# RIVO VPN — Implementation Plan (from the 2026-11-20 protocol audit)

Last updated: 2026-11-20 · Branch: `arena/e0af208c-rivo-vpn`

## Done in this pass
1. SOCKS4/SOCKS5 per-config dialect (engine + parser + form + validation) — BUG-002.
2. Custom-form DNSTT credential fields + corrected hints — BUG-003/004.
3. Loopback wire-protocol integration tests for SOCKS5/SOCKS4a/HTTP (9 tests).
4. Audit/compatibility/implementation/connection-test/regression documents.

## Remaining, in priority order (each needs its own pass + CI cycle)
1. **Device verification (BLOCK-001)** — emulator or hardware: install, VPN
   permission, connect each bundled engine, forward traffic, network switch.
   Nothing else can raise any protocol past ENGINE VERIFIED.
2. **SSH server loopback test** — embed a test SSH server (e.g. Apache MINA
   sshd, test-only dependency) to verify JSch handshake/auth/channel on JVM.
3. **Xray engine execution test** — requires the native AAR on an emulator
   (instrumented test) or a desktop Xray binary harness for generated JSON.
4. **Authorized external server matrix** — maintainer-owned servers per
   protocol; record CONNECTION/TRAFFIC VERIFIED per protocol with timestamps.
5. **UDP relay or honest removal** — either implement SOCKS5 UDP Associate +
   relay UDP forwarding, or keep the current ICMP-unreachable behaviour and
   the limitation documented (current choice: documented limitation).
6. **SSR/Hysteria2 engine decision** — bundle a maintained core (sing-box is
   the realistic candidate; license/ABI review required) or keep
   validation-only. No work started; do not advertise until integrated.
7. **Per-protocol form split** — DNSTT dedicated form is the model (done);
   other families share the Custom form with per-protocol field blocks
   (audited: fields map to real engine params; keep as fields change).
8. **Upstream-chain loopback test** — two-hop SOCKS5 chain against two
   in-test servers.

## Rules for every future item
Smallest correct fix → unit/integration test → CI green → update
`RIVO_BUG_TRACKER.md`, `RIVO_TEST_REPORT.md`, this plan. Never mark a
protocol past its evidence.
