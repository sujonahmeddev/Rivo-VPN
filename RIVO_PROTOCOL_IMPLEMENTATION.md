# RIVO VPN — Protocol Implementation Specifications (Part 4)

Last updated: 2026-11-20. Compact per-protocol spec; field lists are exactly
what the forms show and the engines read (`VpnConfig` + `extras`). Anything
not listed does not exist in the form or the engine.

## 1. VMess — Xray-core
Required: host, port, `uuid`. Optional: `network`(tcp/ws/grpc/kcp/httpupgrade/xhttp), `wsPath`, `wsHost`, `serviceName`, `sni`, `security`(none/tls/reality), `fingerprint`, `publicKey`, `shortId`, `flow`(VLESS only in practice; VMess rejects vision flow per core). Validation: UUID format, host/port. Auth: UUID. Lifecycle: core startLoop → local SOCKS probe → per-flow CONNECT. Errors: core's own text surfaced. Test: config-builder unit tests. Limits: engine never run in CI (native).

## 2. VLESS — Xray-core
Required: host, port, `uuid`. Optional: as VMess + `flow`(xtls-rprx-vision), `encryption` must be none/mlkem768x25519plus.* (core rule, validated). REALITY fields validated as a group. Test/limits: as VMess.

## 3. SOCKS5 — in-tree `SocksProxyEngine` (`socksVersion=5`, default)
Required: host, port. Optional: username+password (RFC 1929), `timeout`, upstream chain (`upstreamHost/Port/Username/Password`, SOCKS5). Validation: host/port; password without username is sent only if username set (greeting offers auth only with username). Auth: none or user/pass, verified at connect(). Lifecycle: greeting probe → per-flow CONNECT (domain or IPv4 ATYP). Errors: reply-code mapping (0x01–0x08 named). Test: **loopback wire tests pass** (no-auth, auth, wrong pass, auth-required). Limits: no UDP Associate.

## 4. SOCKS4/4a — in-tree (`socksVersion=4`)
Required: host, port. Optional: username = SOCKS4 user ID. **Password: not part of the protocol — validation rejects SOCKS4+password.** Domain targets use SOCKS4a (0.0.0.1 marker + domain). Test: loopback SOCKS4a CONNECT + traffic. Limits: no auth, no UDP.

## 5. Trojan — Xray-core
Required: host, port, password. Optional: network, sni, security(tls/reality), wsPath, fingerprint. Rule: `flow` must be empty (core). Test: builder unit tests.

## 6. Shadowsocks — Xray-core
Required: host, port, password, `method` (legacy AEAD list). Optional: network, sni, security. Test: builder unit tests.

## 7. Shadowsocks2022 — Xray-core
Required: host, port, base64 PSK as password, `method` (2022-blake3-*). Rule: PSK length must match cipher (16 B aes-128-gcm; 32 B others) — enforced at validation. Test: key-length unit tests.

## 8. RAW JSON — Xray-core (format, not a protocol)
Required: `rawJson` with non-empty `outbounds` array. RIVO injects only its local SOCKS inbound; user JSON preserved verbatim. Validation: JSON parse + outbounds presence. Test: validation unit tests.

## 9. ShadowsocksR — validation only (engine NOT bundled)
Fields: host, port, password, `method`, `protocol` (auth_*), `obfs`. Validation is real; connect() fails with the documented reason. No test server claim.

## 10. WireGuard — Xray-core wireguard outbound
Required: host (endpoint), port, `privateKey`, `peerPublicKey` (base64, 32 B), `addresses`. Optional: `preSharedKey`, `allowedIps`, `dns`, `keepAlive`, `mtu` (default 1380). Userspace (`noKernelTun`) — no kernel interface, stated in UI/docs. Test: key validation unit tests.

## 11. SSH — JSch
Required: host, port, username, password **or** `privateKey` (PEM; openssh-key-v1 rejected with conversion guidance). Optional: `hostKeyFingerprint` (SHA-256 pin; unpinned = first-use accept + WARN log), `keepAlive` (30), `timeout` (10, 1–300). Auth: password/publickey/keyboard-interactive. Streams: direct-tcpip per flow. Test: validation unit tests; handshake NOT TESTED (no test SSH server — planned, see plan item 2).

## 12. DNSTT + SSH — dnstt-client + JSch
Basic form (spec-exact): Remarks, DNS Address (default 8.8.8.8, help dialog), Nameserver (ns.example.com), Public Key (64 hex), Username, Password (show/hide). Advanced: SSH port, DNS transport (udp/dot/doh), DoH URL, host-key fingerprint, keep-alive, timeout, private key. Host field = resolver address (`host[:port]`). Lifecycle: subprocess → listener wait → SSH over 127.0.0.1 → direct-tcpip. Test: field validation; live BLOCKED (no dnstt-server).

## 13. Hysteria2 — validation only (engine NOT bundled)
Fields: host, port, auth password, sni, obfsPassword, up/down Mbps, allowInsecure. Honest fail-fast.

## 14. HTTP Proxy — in-tree
Required: host, port. Optional: Basic auth (username/password), `timeout`, upstream SOCKS5 chain. Lifecycle: TCP probe at connect; per-flow CONNECT with Proxy-Authorization; non-2xx aborts; 407 → "proxy authentication required". Test: **loopback wire tests pass** (CONNECT + traffic, 407 mapping).

## 15. SSH + SSL/TLS — JSch over system TLS
SSH fields + `sni` (defaults to host), `caCertPem` (private CA) or system CAs; `allowInsecure=true` disables verification (explicit, WARN-logged). TLS handshake precedes SSH; endpoint identification = HTTPS. Test: validation only.

## 16. SSH + WebSocket — JSch over RFC 6455
SSH fields + `wsPath` (default /), `wsHost`, `wsTls` (wss), `wsTlsSni`, `allowInsecure`. Upgrade handshake verifies Sec-WebSocket-Accept; binary frames carry SSH bytes. Test: frame unit tests; end-to-end NOT TESTED.
