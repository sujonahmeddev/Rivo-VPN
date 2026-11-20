package app.rivo.vpn.net.tools

import app.rivo.vpn.core.model.ConnectionStatus
import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig
import app.rivo.vpn.core.util.Redactor
import app.rivo.vpn.engine.EngineFactory
import app.rivo.vpn.service.VpnState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

/** The eleven diagnostic stages, in execution order. */
enum class TestStage(val label: String) {
    SYNTAX("Syntax"),
    REQUIRED_FIELDS("Required fields"),
    FORMAT("Format"),
    CROSS_FIELD("Cross-field validation"),
    DNS_RESOLUTION("DNS resolution"),
    SERVER_REACHABILITY("Server reachability"),
    ENGINE_INIT("Engine initialisation"),
    HANDSHAKE("Handshake"),
    AUTHENTICATION("Authentication"),
    TUNNEL_ESTABLISHMENT("Tunnel establishment"),
    TRAFFIC_FORWARDING("Traffic forwarding")
}

enum class StageStatus { PASS, FAIL, WARNING, NOT_TESTED, BLOCKED }

data class StageResult(
    val stage: TestStage,
    val status: StageStatus,
    val detail: String,
    val suggestion: String? = null
)

/**
 * Staged configuration tester (Phase 7).
 *
 * Rules enforced by construction:
 *  - a stage is only PASS when it actually executed and succeeded;
 *  - a failed stage marks dependent later stages NOT_TESTED (never PASS);
 *  - while a VPN session is active, network/engine stages are BLOCKED —
 *    the tester never interrupts or hijacks a live session;
 *  - TUNNEL_ESTABLISHMENT / TRAFFIC_FORWARDING can only PASS from evidence
 *    of the live session itself (this config currently connected), never
 *    from the standalone test run, because taking over the device VPN slot
 *    from a diagnostic would destroy the user's session;
 *  - error text passes through [Redactor]; credentials are never included.
 */
object ConfigTester {

    fun verdict(results: List<StageResult>): String {
        val firstFail = results.firstOrNull { it.status == StageStatus.FAIL }
        if (firstFail != null) return "FAIL — ${firstFail.stage.label}: ${firstFail.detail}"
        val notRun = results.filter { it.status == StageStatus.NOT_TESTED || it.status == StageStatus.BLOCKED }
        if (notRun.isNotEmpty()) return "PARTIAL — ${notRun.size} stage(s) not executed (${notRun.joinToString { it.stage.label }})"
        val warnings = results.count { it.status == StageStatus.WARNING }
        return if (warnings > 0) "PASS with $warnings warning(s)" else "PASS — all stages executed successfully"
    }

    /** Local-only stages (no network, no engine session). Safe any time. */
    suspend fun runLocalStages(config: VpnConfig): List<StageResult> {
        val out = mutableListOf<StageResult>()

        // 1 — SYNTAX: lexical structure of host/port (+ RAW JSON body).
        val syntaxProblems = mutableListOf<String>()
        if (config.host.contains("://")) syntaxProblems += "host must not include a scheme"
        if (config.host.any { it.isWhitespace() }) syntaxProblems += "host contains whitespace"
        if (config.protocol == Protocol.RAW_XRAY) {
            val raw = config.extras["rawJson"].orEmpty()
            if (raw.isBlank()) syntaxProblems += "RAW configuration has no JSON body"
            else runCatching { org.json.JSONObject(raw) }.onFailure { syntaxProblems += "JSON body does not parse: ${it.message}" }
        }
        out += if (syntaxProblems.isEmpty())
            StageResult(TestStage.SYNTAX, StageStatus.PASS, "Configuration structure parses")
        else
            StageResult(TestStage.SYNTAX, StageStatus.FAIL, syntaxProblems.joinToString("; "), "Fix the configuration text and re-import")

        // 2 — REQUIRED_FIELDS: the fields every protocol needs.
        val missing = mutableListOf<String>()
        if (config.name.isBlank()) missing += "name"
        if (config.host.isBlank()) missing += "host"
        if (config.port !in 1..65535) missing += "port (1–65535)"
        out += if (missing.isEmpty())
            StageResult(TestStage.REQUIRED_FIELDS, StageStatus.PASS, "All universally required fields are present")
        else
            StageResult(TestStage.REQUIRED_FIELDS, StageStatus.FAIL, "Missing/invalid: ${missing.joinToString()}", "Edit the configuration and fill in the missing fields")
        if (missing.isNotEmpty() || syntaxProblems.isNotEmpty()) return finishEarly(out)

        // 3 — FORMAT: host must be a valid IP literal or DNS name.
        val hostOk = isIpLiteral(config.host) || HOSTNAME_REGEX.matches(config.host)
        out += if (hostOk)
            StageResult(TestStage.FORMAT, StageStatus.PASS, "Host format is valid")
        else
            StageResult(TestStage.FORMAT, StageStatus.FAIL, "Host '${config.host}' is neither an IP address nor a valid DNS name", "Check the server address for typos")

        // 4 — CROSS_FIELD: the protocol engine's own full validation.
        val engine = EngineFactory.create(config.protocol)
        val validation = runCatching { engine.validateConfiguration(config) }.getOrNull()
        out += when {
            validation == null ->
                StageResult(TestStage.CROSS_FIELD, StageStatus.FAIL, "Validation could not run", "Re-import the configuration")
            validation.valid ->
                StageResult(TestStage.CROSS_FIELD, StageStatus.PASS, "Engine validation passed (fields are mutually consistent)")
            else ->
                StageResult(TestStage.CROSS_FIELD, StageStatus.FAIL, Redactor.redact(validation.errors.joinToString("; ")), "Correct the highlighted fields in the configuration")
        }
        return out
    }

    /** Full run: local stages, then network/engine stages when safe. */
    suspend fun run(config: VpnConfig): List<StageResult> = withContext(Dispatchers.IO) {
        val results = runLocalStages(config).toMutableList()
        if (results.any { it.status == StageStatus.FAIL }) return@withContext finishEarly(results)

        val activeStatus = VpnState.status.value
        val connectedWithThis = activeStatus == ConnectionStatus.CONNECTED && VpnState.activeConfigId.value == config.id
        val sessionActive = activeStatus == ConnectionStatus.CONNECTED || activeStatus == ConnectionStatus.CONNECTING ||
            activeStatus == ConnectionStatus.RECONNECTING || activeStatus == ConnectionStatus.BLOCKED

        if (sessionActive && !connectedWithThis) {
            TestStage.entries.drop(4).forEach { stage ->
                results += StageResult(stage, StageStatus.BLOCKED, "Another VPN session is active — the tester never interrupts it", "Disconnect the current session, then run the full test")
            }
            return@withContext results
        }

        if (connectedWithThis) {
            // Live stages are evidenced by the running session itself.
            results += StageResult(TestStage.DNS_RESOLUTION, StageStatus.BLOCKED, "Already connected — resolution happened when the session was established")
            results += StageResult(TestStage.SERVER_REACHABILITY, StageStatus.BLOCKED, "Already connected to this server")
            results += StageResult(TestStage.ENGINE_INIT, StageStatus.BLOCKED, "Engine already running for this session")
            results += StageResult(TestStage.HANDSHAKE, StageStatus.BLOCKED, "Handshake completed when the session was established")
            results += StageResult(TestStage.AUTHENTICATION, StageStatus.BLOCKED, "Authentication completed when the session was established")
            results += StageResult(TestStage.TUNNEL_ESTABLISHMENT, StageStatus.PASS, "This configuration is connected right now")
            val moved = VpnState.bytesDownloaded.value + VpnState.bytesUploaded.value
            results += if (moved > 0)
                StageResult(TestStage.TRAFFIC_FORWARDING, StageStatus.PASS, "Live session counters show $moved bytes transferred through the tunnel")
            else
                StageResult(TestStage.TRAFFIC_FORWARDING, StageStatus.WARNING, "Tunnel is up but no traffic has been counted yet", "Open an app or web page, then re-run")
            return@withContext results
        }

        // 5 — DNS_RESOLUTION
        val resolved = resolveHost(config.host)
        results += resolved.first
        if (resolved.first.status == StageStatus.FAIL) return@withContext finishEarly(results)
        val targetHost = resolved.second ?: config.host

        // 6 — SERVER_REACHABILITY (plain TCP connect; no VPN is active here)
        val reach = tcpReachability(targetHost, config.port)
        results += reach
        if (reach.status == StageStatus.FAIL) return@withContext finishEarly(results)

        // 7 — ENGINE_INIT
        if (!config.protocol.engineBundled) {
            results += StageResult(TestStage.ENGINE_INIT, StageStatus.FAIL, "No engine for ${config.protocol.label} is bundled in this build", "Use a protocol with a bundled engine (see About → Supported protocols)")
            return@withContext finishEarly(results)
        }
        val engine = EngineFactory.create(config.protocol)
        results += StageResult(TestStage.ENGINE_INIT, StageStatus.PASS, "Engine created for ${config.protocol.label}")

        // 8+9 — HANDSHAKE / AUTHENTICATION via one real engine session.
        val connectResult = withTimeoutOrNull(20_000) {
            runCatching { engine.connect(config) }.getOrNull()
        }
        try {
            if (connectResult?.success == true) {
                results += StageResult(TestStage.HANDSHAKE, StageStatus.PASS, "Engine handshake completed" + (connectResult.latencyMs?.let { " in ${it} ms" } ?: ""))
                results += if (config.username.isBlank() && (config.protocol == Protocol.SOCKS_PROXY || config.protocol == Protocol.HTTP_PROXY))
                    StageResult(TestStage.AUTHENTICATION, StageStatus.WARNING, "Connected without credentials — this server accepts unauthenticated access", "Confirm the server is meant to be public; anyone can use it")
                else
                    StageResult(TestStage.AUTHENTICATION, StageStatus.PASS, "Engine authenticated successfully")
            } else {
                val error = Redactor.redact(connectResult?.error ?: "engine did not respond within 20 s")
                results += StageResult(TestStage.HANDSHAKE, StageStatus.FAIL, error, "Check server address/port, credentials and that the server speaks ${config.protocol.label}")
                results += StageResult(TestStage.AUTHENTICATION, StageStatus.NOT_TESTED, "Not reached — the handshake failed first")
            }
        } finally {
            runCatching { engine.disconnect() }
            runCatching { engine.cleanup() }
        }

        // 10+11 — can only be evidenced by a real VPN session (see class doc).
        results += StageResult(TestStage.TUNNEL_ESTABLISHMENT, StageStatus.NOT_TESTED, "The tester does not take over the device VPN slot", "Connect from the Home screen — a successful connect proves this stage")
        results += StageResult(TestStage.TRAFFIC_FORWARDING, StageStatus.NOT_TESTED, "Requires an active tunnel with live counters", "Connect, generate some traffic, then re-run while connected")
        results
    }

    private fun finishEarly(results: MutableList<StageResult>): List<StageResult> {
        val done = results.map { it.stage }.toSet()
        TestStage.entries.filter { it !in done }.forEach { stage ->
            results += StageResult(stage, StageStatus.NOT_TESTED, "Not run — an earlier stage failed")
        }
        return results
    }

    private suspend fun resolveHost(host: String): Pair<StageResult, String?> = withContext(Dispatchers.IO) {
        if (isIpLiteral(host)) {
            return@withContext StageResult(TestStage.DNS_RESOLUTION, StageStatus.PASS, "Host is an IP literal — no resolution needed") to host
        }
        val addresses = withTimeoutOrNull(6_000) {
            runCatching { InetAddress.getAllByName(host).toList() }.getOrNull()
        }
        if (addresses.isNullOrEmpty()) {
            StageResult(TestStage.DNS_RESOLUTION, StageStatus.FAIL, "Could not resolve '$host'", "Check the hostname, or use the server's IP address") to null
        } else {
            StageResult(TestStage.DNS_RESOLUTION, StageStatus.PASS, "Resolved to ${addresses.joinToString { it.hostAddress }}") to (addresses.first().hostAddress ?: host)
        }
    }

    private suspend fun tcpReachability(host: String, port: Int): StageResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        runCatching {
            Socket().use { socket -> socket.connect(InetSocketAddress(host, port), 5_000) }
        }.fold(
            onSuccess = { StageResult(TestStage.SERVER_REACHABILITY, StageStatus.PASS, "TCP connect succeeded in ${System.currentTimeMillis() - start} ms") },
            onFailure = { StageResult(TestStage.SERVER_REACHABILITY, StageStatus.FAIL, "TCP connect failed: ${Redactor.redact(it.message ?: it.javaClass.simpleName)}", "Confirm the server is online and the port is open (firewall/NAT)") }
        )
    }

    private fun isIpLiteral(host: String): Boolean {
        val v4 = host.split('.')
        if (v4.size == 4 && v4.all { part -> part.toIntOrNull() in 0..255 }) return true
        return host.contains(':') && runCatching { InetAddress.getByName(host) }.isSuccess
    }

    private val HOSTNAME_REGEX = Regex("^(?=.{1,253}$)([A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?)(\\.[A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?)*\\.?$")
}
