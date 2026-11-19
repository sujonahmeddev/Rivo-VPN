# RIVO VPN — Release Report (spec §§18–20)

Last updated: 2026-11-19 · Branch: `arena/3332ff3f-rivo-vpn` · App 1.1.0 (110)

## Project completion status
Feature-complete to the extent honestly claimable without hardware: all
screens implemented and wired, 13 of 18 protocol categories carry real
engines (5 validation-only, honestly badged), `.rivo` AES-256-GCM container
implemented + unit-tested, automatic local validation on create/edit/import/
connect, background subscription refresh, per-app split tunneling, 6-state
connection lifecycle. The critical socket-protection defect (BUG-001) is
fixed with regression tests. **Runtime verification: none. Release state:
BUILD SUCCESSFUL candidate — not VERIFIED RELEASE** (see
`RIVO_RELEASE_STATUS.md`).

## Test summary (exact)
- Performed: 67 JVM unit tests + full CI assemble (debug & release) +
  native-payload APK inspection + checksum publication — evidence: GitHub
  Actions run for this branch (ID/conclusion recorded in
  `RIVO_TEST_REPORT.md`).
- PASS: see `RIVO_TEST_REPORT.md` (CI conclusion). FAIL: 0 known.
- BLOCKED: 3 (no test servers ×2 protocol groups, no SOCKS5 credentials).
- NOT TESTED: install, launch, permissions, navigation at runtime, tunnel
  establishment, traffic forwarding, DNS-leak behaviour, reconnect on
  network switch, per-app routing behaviour, Doze/WorkManager firing.

## APK
- Artifacts are produced by CI as `rivo-vpn-debug-<sha>` /
  `rivo-vpn-release-<sha>` (Actions artifacts, 14/30-day retention).
  Download: GitHub → repo → Actions → this branch's run → Artifacts.
  No direct download link is claimed here because the artifact for the
  final HEAD must be confirmed from the completed run first.
- Release APK is **unsigned** (no signing secrets configured) — it will not
  install as an update over a signed build and is not store-ready.

## Known limitations
IPv4/TCP + DNS-UDP relay only (no IPv6/non-DNS UDP); native-engine sockets
rely on own-app TUN exclusion; SSR/Hysteria2/OpenVPN/SlowDNS/raw-TLS engines
not bundled; JSch is unmaintained upstream; zero device verification.

## Critical bugs remaining
None known in code. BUG-001 (socket protection) fixed in `9a92a34`, pending
device retest.
