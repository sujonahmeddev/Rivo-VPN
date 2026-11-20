# RIVO VPN — Release Status

Last updated: 2026-11-20

**Release state: BUILD SUCCESSFUL (candidate) — NOT a VERIFIED RELEASE.**

Per spec §19 gates, "VERIFIED RELEASE" requires verified tunnel creation,
traffic forwarding, socket protection on hardware, and APK install/launch
verification. None of those have ever been executed (no device/emulator in
this environment), so this build must not be labelled verified regardless of
CI colour.

| Gate | State |
|---|---|
| Compiles + unit tests (CI) | PASS — run 44657290536, 77/77 tests |
| APK contains native payloads (CI unzip check) | PASS on main; pending this branch |
| Release signing | BLOCKED — unsigned (no secrets configured) |
| GitHub Release published | NO — publish job only runs on `v*` tags; none cut |
| Tunnel/traffic/socket-protect on device | NOT TESTED |
| Critical bugs open | None known in code; BUG-001/002/005/006 fixed (005/006 loopback-verified; all pending device retest) |
