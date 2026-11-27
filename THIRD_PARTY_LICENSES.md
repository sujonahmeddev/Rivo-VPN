# Open-source licenses

RIVO VPN is built on the following open-source projects. Thank you.

| Component | Version | License |
|---|---|---|
| Kotlin / Kotlin stdlib | 1.9.24 | Apache-2.0 |
| Jetpack Compose (UI, tooling, material3, icons) | BOM 2024.09.03 | Apache-2.0 |
| AndroidX Navigation, Lifecycle, Room, DataStore, Activity | see app/build.gradle.kts | Apache-2.0 / MIT |
| kotlinx.coroutines | 1.8.1 | Apache-2.0 |
| kotlinx.serialization-json | 1.6.3 | Apache-2.0 |
| JSch (SSH engine) | 0.1.55 | BSD-style (JSch license, ~redistribution + retention) |
| dnstt (tunnel client, source-built in CI) | pinned commit b2e9bbc | CC0-1.0 / public domain |
| Android Gradle Plugin | 8.5.2 | Apache-2.0 |

No sample code, icons or brand assets from any other VPN application ship in
this repository. The Rivo logo and mark are original.

A machine-readable list can be regenerated with:

```
./gradlew app:dependencies
```
