# Rivo VPN — Master Bug Fix & Source Management Report

Branch: `arena/8f93d218-rivo-vpn` (from `main` @ `c89512a`). 9 commits, 17 files
changed (+205/−17). Final CI: run **44673160893 — SUCCESS** (unit tests, lint,
debug APK, R8 release APK, native-payload verification).

## A. Bug Fix Report — Profile → Settings breaks bottom navigation

- **Reported issue:** Home → Profile icon → Settings opens; afterwards the
  bottom navigation (Home/Configs/Tools) no longer navigates away.
- **Root cause:** two inconsistent policies for entering bottom-tab
  destinations. The bottom bar used the state-saving tab pattern
  (`navigateBottom`: `popUpTo(HOME){saveState=true} + launchSingleTop +
  restoreState`), but the Home Profile icon and Home's Configs shortcut used
  a plain `navController.navigate(Routes.SETTINGS / CONFIGS)` push. Tab
  destinations pushed outside the save/restore tab bookkeeping corrupt the
  tab back-stack invariant in Navigation Compose (2.8.2): the pushed tab
  entry is stacked as a detail destination, subsequent tab switches restore
  conflicting saved state, and the UI stays on Settings with a mismatched
  selected state. Not a click-listener problem — an architecture problem.
- **Fix (files):** `ui/RivoApp.kt` — every tab entry (bottom bar, Profile
  icon, Home→Configs shortcut) now goes through the single `navigateBottom`
  policy, which also refuses non-tab routes and no-ops when already on the
  tapped tab; `ui/navigation/Routes.kt` — added `Routes.isTabRoute()` as the
  one classification used by the bottom bar and enforced by the policy.
  All remaining plain `navigate()` calls target detail destinations
  (Logs/About/Per-App/tool details…), which is correct push/pop behaviour.
  Back behaviour: Back from any tab lands on HOME (start destination) and
  exits from HOME; per-tab state is saved/restored via the standard pattern,
  which also survives activity recreation through the saved-state registry.
- **Reproduction test result:** runtime reproduction requires a device —
  **BLOCKED** (no device/emulator in this environment; see D). The violated
  invariant is pinned by 5 new JVM tests (`RoutesNavigationTest`): exactly
  four tab routes, all classify as tabs, no detail/parameterised/null route
  classifies as a tab, start destination is a tab. PASS in CI.

## B. GitHub Report

- **Visibility:** repository `sujonahmeddev/Rivo-VPN` verified **PRIVATE**
  (`isPrivate=true`, my permission ADMIN) — already private before this
  session, so no visibility change was needed or made. Public access is off;
  only authorized collaborators can read the source. (Reminder: private
  source does not make a compiled APK immune to reverse engineering — R8
  below is defence in depth, not a guarantee.)
- **Old reference removal (Phase 4):** full-tree search found NO obsolete
  GitHub references: no old owner/repo names, no download links, no update
  checker, no GitHub API usage. The only URLs are the About page's links to
  this (current) repository and a build-provenance comment naming the
  pinned public-domain dnstt source. WARNING: because the repo is private,
  the About "GitHub repository / Report an issue" links return 404 for
  anyone who is not a collaborator — owner's decision whether to keep them.
- **Actions/secrets:** no credentials, tokens, keystores, or passwords are
  tracked (verified: `git ls-files` clean; `.gitignore` covers `*.jks`,
  `*.keystore`, `keystore.properties`, `local.properties`). Release signing
  remains via optional GitHub Secrets in CI, as before; APK stays unsigned
  when secrets are absent (current state).
- **Commits:** 661bb0a (nav fix + R8 + lint step), 405b47f, e814921, 25593f6,
  6befb1f, 4fe4a5f, 6af855a, f5720ad, c380c66. Push verified after every
  commit (remote ref advanced; final HEAD `c380c66` built by CI run
  44673160893). No force pushes, no history rewrites, no branch deletions.

## C. Build Report

| Item | Result |
|---|---|
| Gradle config / resource / manifest processing | PASS (CI) |
| Kotlin + Compose compilation | PASS (CI) |
| Unit tests | PASS — 113 tests (was 108; +5 navigation), 0 disabled |
| Android lint (debug, new CI step) | PASS — 0 errors (report artifact uploaded per run) |
| Debug APK | PASS — 80,854,444 B |
| Release APK (R8 minified, new) | PASS — 63,685,995 B (was 73,768,677 B unminified), unsigned |
| Native payload check (dnstt + libv2ray) | PASS (CI) |

Lint additionally found and we fixed FIVE real API-level crash bugs on
API 24–25 devices (minSdk 24) that predated this session: `startForegroundService`
(API 26+) at 4 call sites → `ContextCompat`; `Process.destroyForcibly` →
SDK-guarded fallback (DnsSshEngine); unguarded notification-channel APIs →
API-26 guard (RivoNotifications); `Process.waitFor(timeout)` → thread-join
wait (Traceroute); `java.util.Base64` → `kotlin.io.encoding.Base64`
(WebSocketTransport, keeps JVM unit tests working). Plus: `windowLightNavigationBar`
moved to `values-v27`, and the `.rivo` intent-filter gained explicit
file/content schemes (lint AppLinkUrlError; matching behaviour unchanged).

R8 enablement (Phase 3): `isMinifyEnabled = true` for release with hardened
keeps (gomobile/JNI `go.**`/`libv2ray.**`, Room, kotlinx.serialization,
JSch, ZXing, engines) in `app/proguard-rules.pro`. Debug builds unchanged.
`shrinkResources` deliberately stays off — it cannot be verified without a
device; documented in `app/build.gradle.kts`.

## D. Testing Report

| Test | Status |
|---|---|
| Unit suite (113 tests incl. 5 new navigation invariants) | PASS |
| Android lint (0 errors) | PASS |
| Gradle build: debug + release (R8) APKs | PASS |
| Nav sequence: Home → Profile → Settings → Home/Configs/Tools/Back | BLOCKED — no device/emulator |
| Nav: repeated Profile/bottom-bar interaction | BLOCKED — no device/emulator |
| Nav: background → foreground, activity recreation restoration | BLOCKED — no device/emulator |
| APK installation + launch | BLOCKED — no device/emulator |
| R8 release runtime behaviour (serialization/JNI on device) | NOT TESTED — no device |
| Lint warnings (non-error) in report | WARNING — zero errors; warning list not triaged this session |

No test was disabled, no lint check was suppressed, no result fabricated.
`tools:ignore`/baseline files were NOT used; every lint error was fixed at
its root.

## E. Remaining Issues

1. All on-device verification remains outstanding (navigation tap sequences,
   install/launch, VPN behaviour, R8 runtime) — external blocker: no
   Android device or emulator exists in this environment.
2. About-page GitHub links point at the now-private repository (404 for
   non-collaborators) — owner decision pending.
3. Release APK remains unsigned until signing secrets are configured in
   GitHub Actions (unchanged from previous sessions).
4. Protocol verification ceilings unchanged: nothing is FULLY VERIFIED;
   SOCKS5 remote test still BLOCKED (no credentials).

## F. Final Project Status

The reported navigation bug is fixed at its architectural root and the fix
is guarded by unit-tested invariants; the repository is verified private;
all required source is committed and pushed to `arena/8f93d218-rivo-vpn`
with CI fully green (tests + lint + both APKs). Completion is **not**
claimed at 100%: every device-dependent verification is honestly BLOCKED
above, and the PR awaits a device pass before those can move to PASS.
