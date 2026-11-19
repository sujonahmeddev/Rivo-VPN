package app.rivo.vpn.net.parsers

import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig

sealed interface WireGuardConfResult {
    data class Success(val config: VpnConfig) : WireGuardConfResult
    data class Error(val message: String) : WireGuardConfResult
}

/** Parses wg-quick style .conf files into a RIVO WireGuard configuration. */
object WireGuardConfParser {

    fun parse(confText: String, name: String = "WireGuard tunnel"): WireGuardConfResult {
        val sections = mutableMapOf<String, MutableMap<String, String>>()
        var current: MutableMap<String, String>? = null

        confText.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(";")) return@forEach
            val section = Regex("^\\[(.+)]$").find(line)
            if (section != null) {
                val sectionName = section.groupValues[1].trim().lowercase()
                current = sections.getOrPut(sectionName) { mutableMapOf() }
                return@forEach
            }
            val kv = line.substringBefore('=', "").trim()
            if (kv.isEmpty() || '=' !in line) return@forEach
            val value = line.substringAfter('=').trim()
            current?.put(kv.lowercase(), value)
        }

        val interfaceSection = sections["interface"]
            ?: return WireGuardConfResult.Error("Missing [Interface] section")
        val peerSection = sections["peer"]
            ?: return WireGuardConfResult.Error("Missing [Peer] section")

        val privateKey = interfaceSection["privatekey"]
        if (privateKey.isNullOrBlank()) return WireGuardConfResult.Error("[Interface] is missing PrivateKey")
        val peerPublicKey = peerSection["publickey"]
        if (peerPublicKey.isNullOrBlank()) return WireGuardConfResult.Error("[Peer] is missing PublicKey")

        val endpoint = peerSection["endpoint"]
        if (endpoint.isNullOrBlank()) return WireGuardConfResult.Error("[Peer] is missing Endpoint")
        val (host, port) = parseEndpoint(endpoint)
            ?: return WireGuardConfResult.Error("Endpoint '$endpoint' is not in host:port form")

        val extras = mutableMapOf(
            "privateKey" to privateKey,
            "peerPublicKey" to peerPublicKey
        )
        interfaceSection["address"]?.let { extras["address"] = it }
        interfaceSection["dns"]?.let { extras["dns"] = it }
        interfaceSection["mtu"]?.takeIf { it.isNotBlank() }?.let { extras["mtu"] = it }
        peerSection["allowedips"]?.let { extras["allowedIps"] = it }
        peerSection["persistentkeepalive"]?.let { extras["persistentKeepalive"] = it }
        peerSection["presharedkey"]?.takeIf { it.isNotBlank() }?.let { extras["presharedKey"] = it }

        return WireGuardConfResult.Success(
            VpnConfig(
                name = name,
                protocol = Protocol.WIREGUARD,
                host = host,
                port = port,
                extras = extras
            )
        )
    }

    private fun parseEndpoint(endpoint: String): Pair<String, Int>? {
        val trimmed = endpoint.trim()
        if (trimmed.startsWith("[")) { // [v6]:port
            val v6 = Regex("^\\[([0-9A-Fa-f:.%]+)]:(\\d+)$").find(trimmed) ?: return null
            return v6.groupValues[1] to (v6.groupValues[2].toIntOrNull() ?: return null)
        }
        val idx = trimmed.lastIndexOf(':')
        if (idx <= 0) return null
        val host = trimmed.substring(0, idx).trim()
        val port = trimmed.substring(idx + 1).trim().toIntOrNull() ?: return null
        if (host.isEmpty() || port !in 1..65535) return null
        return host to port
    }
}
