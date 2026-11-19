# Architecture

Single Gradle module (`:app`), pragmatic clean architecture in packages:

```
app/src/main/java/app/rivo/vpn/
├── core/
│   ├── model/            Protocol, VpnConfig, ConnectionStatus (pure JVM, serializable)
│   ├── security/         DeviceTokenCodec, AndroidDeviceIdentity, CredentialCipher, Base64Codec
│   ├── fileformat/       .rivo v1 container: RivoContainer, RivoPayload, RivoResults, DuplicateDetection
│   └── util/             Formatters, Redactor
├── data/
│   ├── db/               Room entities, DAOs, RivoDatabase
│   ├── repository/       ConfigRepository, CollectionRepository, HistoryRepository, LogsRepository, AppLog
│   └── prefs/            PreferencesManager (DataStore)
├── engine/               TunnelEngine interface, BaseTunnelEngine, SshTunnelEngine (JSch),
│                         ProxyTunnelEngine (HTTP CONNECT / SOCKS4/5), NotBundledEngines, EngineFactory
├── net/
│   ├── relay/            RivoTunRelay (user-space TCP/DNS relay), DnsRelay, TcpSegment, IpUtils
│   ├── parsers/          ShareLinkParser (vmess/vless/trojan/ss/…), WireGuardConfParser
│   └── tools/            DnsPacket (RFC 1035), DnsLookupClient, NetworkTools, TlsInspector,
│                         Traceroute, NetworkInspector, Diagnostics
├── service/              VpnState, RivoVpnService (VpnService FGS), RivoNotifications, BootReceiver
├── ui/
│   ├── navigation/       Routes, RivoBottomBar (5 tabs + central FAB)
│   ├── components/       GlowingRingButton, SpeedGraph, GlassCard (Theme.kt), Common, QuickActionsSheet
│   ├── imports/          PendingImportBus, ImportProcessor, ImportSheet
│   ├── screens/          home/ configs/ tools/ settings/ custom/ deviceaccess/ logs/ history/
│                         collections/ about/ qr/ export/
│   └── theme/            Color (light-only), Theme (glassmorphism)
└── MainActivity.kt, RivoApplication.kt, AppGraph.kt
```

## Data flow: connect

```
HomeScreen → HomeViewModel.connect()
  → startForegroundService(ACTION_CONNECT, EXTRA_CONFIG_ID)
  → RivoVpnService.onStartCommand → prepare() check → VpnService.Builder (TUN 10.77.0.2, DNS, MTU)
  → EngineFactory.create(protocol) { protect(it) }
  → engine.connect() → relay attaches to TUN fd → 1 Hz stats tick (VpnState flows)
  → UI collects VpnState: ring color, speeds, duration, graph, logs
```

## Data flow: import

```
SAF / intent / QR / clipboard → PendingImportBus.post(name, uri)
  → ImportSheetHost (app root) reads bytes on Dispatchers.IO
  → ImportProcessor.importBytes: validate magic/version/expiry → recipient/password unwrap
    → GCM verify → JSON decode → duplicate detection → Room insert
  → UI shows Success/Failure; ACCESS_DENIED gets the standard message
```

## State & persistence

- **Room** — configurations (credentials encrypted), collections, history, logs.
- **DataStore** — `RivoSettings` (auto-connect, DNS, MTU, notifications, export defaults, active config id).
- **VpnState** — in-memory bridge between the service and UI (StateFlow); bytes/duration/ping/log tail.

## Threading

- Service work on its own `SupervisorJob` scope; Room/IO on `Dispatchers.IO`; UI state via `StateFlow` + `collectAsState`.
- Network tools suspend and are called from `Dispatchers.IO`/`viewModelScope` only.

## Security boundaries

- Plaintext credentials exist only in memory; at rest everything goes through `CredentialCipher`.
- `.rivo` files are AES-256-GCM with PBKDF2-HMAC-SHA256 (see docs/FORMAT.md).
- No logging of secrets — `AppLog` + engine logs pass through `Redactor`.
- `VpnService.protect()` is applied to every engine socket to prevent the relay from
  routing through its own TUN.
