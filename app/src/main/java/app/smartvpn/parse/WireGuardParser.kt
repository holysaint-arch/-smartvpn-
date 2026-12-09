package app.smartvpn.parse

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.JsonArray
import java.net.URLDecoder

/**
 * WireGuard: standard `.conf` files and `wireguard://` links.
 * Produces a sing-box 1.11 "wireguard" endpoint block.
 */
object WireGuardParser {

    fun looksLikeConfig(text: String): Boolean =
        text.contains("[Interface]", ignoreCase = true) && text.contains("[Peer]", ignoreCase = true)

    /** Reads a .conf file. [fileName] (without extension) is used as the display name. */
    fun parseConfig(text: String, fileName: String? = null): ParsedLink {
        var section = ""
        val iface = LinkedHashMap<String, String>()
        val peers = mutableListOf<LinkedHashMap<String, String>>()

        for (raw in text.lines()) {
            val line = raw.substringBefore('#').trim()
            if (line.isEmpty()) continue
            if (line.startsWith("[") && line.endsWith("]")) {
                section = line.substring(1, line.length - 1).trim().lowercase()
                if (section == "peer") peers.add(LinkedHashMap())
                continue
            }
            val eq = line.indexOf('=')
            if (eq <= 0) continue
            val key = line.substring(0, eq).trim().lowercase()
            val value = line.substring(eq + 1).trim()
            when (section) {
                "interface" -> iface[key] = value
                "peer" -> peers.lastOrNull()?.set(key, value)
            }
        }

        val privateKey = iface["privatekey"] ?: throw ParseException("wireguard: missing PrivateKey")
        val addresses = splitList(iface["address"] ?: throw ParseException("wireguard: missing Address"))
        if (peers.isEmpty()) throw ParseException("wireguard: no [Peer] section")
        val peer = peers.first()
        val publicKey = peer["publickey"] ?: throw ParseException("wireguard: missing PublicKey")
        val endpoint = peer["endpoint"] ?: throw ParseException("wireguard: missing Endpoint")
        val (host, port) = hostPort(endpoint)
        val allowed = splitList(peer["allowedips"] ?: "0.0.0.0/0, ::/0")

        val outbound = buildEndpoint(
            privateKey = privateKey,
            addresses = addresses,
            mtu = iface["mtu"]?.toIntOrNull(),
            host = host,
            port = port,
            publicKey = publicKey,
            preShared = peer["presharedkey"],
            allowedIps = allowed,
            keepAlive = peer["persistentkeepalive"]?.toIntOrNull(),
            reserved = null,
        )
        val name = fileName?.takeIf { it.isNotBlank() } ?: "WireGuard $host"
        return ParsedLink(name, "wireguard", outbound)
    }

    /** wireguard://PRIVATE_KEY@host:port?publickey=..&address=..&mtu=..&reserved=1,2,3#name */
    fun parseLink(link: String): ParsedLink {
        val rest = link.substring(link.indexOf("://") + 3)
        val hash = rest.indexOf('#')
        val name = if (hash >= 0) decode(rest.substring(hash + 1)) else ""
        var body = if (hash >= 0) rest.substring(0, hash) else rest
        var queryString = ""
        val qm = body.indexOf('?')
        if (qm >= 0) {
            queryString = body.substring(qm + 1)
            body = body.substring(0, qm)
        }
        body = body.trimEnd('/')
        val at = body.lastIndexOf('@')
        if (at <= 0) throw ParseException("wireguard: missing private key")
        val privateKey = decode(body.substring(0, at))
        val (host, port) = hostPort(body.substring(at + 1))

        val q = HashMap<String, String>()
        for (pair in queryString.split('&')) {
            if (pair.isEmpty()) continue
            val eq = pair.indexOf('=')
            val k = decode(if (eq >= 0) pair.substring(0, eq) else pair).lowercase()
            q[k] = if (eq >= 0) decode(pair.substring(eq + 1)) else ""
        }
        val publicKey = q["publickey"] ?: q["public_key"] ?: q["peer"]
            ?: throw ParseException("wireguard: missing publickey")
        val address = q["address"] ?: q["ip"] ?: throw ParseException("wireguard: missing address")
        val reserved = q["reserved"]?.split(',')?.mapNotNull { it.trim().toIntOrNull() }
            ?.takeIf { it.size == 3 }

        val outbound = buildEndpoint(
            privateKey = privateKey,
            addresses = splitList(address),
            mtu = q["mtu"]?.toIntOrNull(),
            host = host,
            port = port,
            publicKey = publicKey,
            preShared = q["presharedkey"] ?: q["psk"],
            allowedIps = listOf("0.0.0.0/0", "::/0"),
            keepAlive = q["keepalive"]?.toIntOrNull(),
            reserved = reserved,
        )
        return ParsedLink(name.ifEmpty { "WireGuard $host" }, "wireguard", outbound)
    }

    private fun buildEndpoint(
        privateKey: String,
        addresses: List<String>,
        mtu: Int?,
        host: String,
        port: Int,
        publicKey: String,
        preShared: String?,
        allowedIps: List<String>,
        keepAlive: Int?,
        reserved: List<Int>?,
    ): JsonObject {
        val peer = buildJsonObject {
            put("address", host)
            put("port", port)
            put("public_key", publicKey)
            if (!preShared.isNullOrEmpty()) put("pre_shared_key", preShared)
            putJsonArray("allowed_ips") { allowedIps.forEach { add(it) } }
            if (keepAlive != null && keepAlive > 0) put("persistent_keepalive_interval", keepAlive)
            if (reserved != null) {
                putJsonArray("reserved") { reserved.forEach { add(it) } }
            }
        }
        return buildJsonObject {
            put("type", "wireguard")
            put("mtu", mtu ?: 1280)
            putJsonArray("address") { addresses.forEach { add(it) } }
            put("private_key", privateKey)
            put("peers", JsonArray(listOf(peer)))
        }
    }

    private fun splitList(value: String): List<String> =
        value.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            // a bare IP means a single host
            .map { if (it.contains('/')) it else if (it.contains(':')) "$it/128" else "$it/32" }

    private fun hostPort(value: String): Pair<String, Int> {
        val v = value.trim()
        val host: String
        val portText: String
        if (v.startsWith("[")) {
            val close = v.indexOf(']')
            if (close < 0) throw ParseException("wireguard: bad endpoint")
            host = v.substring(1, close)
            portText = v.substring(close + 1).removePrefix(":")
        } else {
            val colon = v.lastIndexOf(':')
            if (colon < 0) throw ParseException("wireguard: endpoint needs host:port")
            host = v.substring(0, colon)
            portText = v.substring(colon + 1)
        }
        val port = portText.toIntOrNull()?.takeIf { it in 1..65535 }
            ?: throw ParseException("wireguard: bad port '$portText'")
        if (host.isEmpty()) throw ParseException("wireguard: missing server address")
        return host to port
    }

    private fun decode(value: String): String = try {
        URLDecoder.decode(value.replace("+", "%2B"), "UTF-8")
    } catch (e: Exception) {
        value
    }
}
