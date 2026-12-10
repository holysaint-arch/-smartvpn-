package app.smartvpn.parse

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Cisco AnyConnect / Cisco Secure Client entries.
 *
 * The VPN engines inside this app (sing-box, OpenVPN) cannot speak Cisco's protocol, so these entries are
 * only saved and then handed to the official Cisco Secure Client app. Passwords and tokens in a link are
 * never stored: they are removed while parsing.
 */
object CiscoParser {
    private val schemes = listOf("anyconnect:", "ciscoanyconnect:", "cisco-secure-client:")
    private val secretKeys = setOf("password", "pass", "pwd", "token", "secret", "otp", "cookie", "auth")

    data class Result(val links: List<ParsedLink>, val errors: List<String>)

    /** Returns null when the text has nothing Cisco-related, so other importers can try it. */
    fun parseAll(text: String): Result? {
        val lower = text.lowercase()
        val hasLink = schemes.any { lower.contains(it) }
        val hasXml = lower.contains("<anyconnectprofile") || lower.contains("<hostentry")
        if (!hasLink && !hasXml) return null

        val links = mutableListOf<ParsedLink>()
        val errors = mutableListOf<String>()
        if (hasXml) {
            val entries = Regex("<HostEntry>(.*?)</HostEntry>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                .findAll(text).toList()
            if (entries.isEmpty()) errors.add("This Cisco profile has no server entries (HostEntry)")
            for (e in entries) {
                val body = e.groupValues[1]
                val address = tag(body, "HostAddress")
                val name = tag(body, "HostName") ?: address
                if (address.isNullOrBlank()) {
                    errors.add("A Cisco server entry has no HostAddress")
                    continue
                }
                links.add(entry(name ?: address, address, null))
            }
        }
        if (hasLink) {
            for (raw in text.split('\n', ' ', '\t', '\r').map { it.trim() }.filter { t -> schemes.any { t.lowercase().startsWith(it) } }) {
                try {
                    links.add(parseLink(raw))
                } catch (e: ParseException) {
                    errors.add("Cisco link: ${e.message}")
                }
            }
        }
        return Result(links, errors)
    }

    fun parseLink(raw: String): ParsedLink {
        val afterScheme = raw.substringAfter(':').removePrefix("//")
        val action = afterScheme.substringBefore('?').trim('/').lowercase()
        val query = if (afterScheme.contains('?')) afterScheme.substringAfter('?') else ""
        val params = query.split('&').filter { it.contains('=') }.associate {
            it.substringBefore('=').lowercase() to java.net.URLDecoder.decode(it.substringAfter('='), "UTF-8")
        }
        val safe = params.filterKeys { it !in secretKeys }
        if (action == "import") {
            val uri = safe["uri"] ?: throw ParseException("the import link has no profile address")
            val host = hostOf(uri) ?: throw ParseException("the profile address is not valid")
            return entry("Cisco profile from $host", host, "anyconnect://import?" + safe.entries.joinToString("&") { "${it.key}=${java.net.URLEncoder.encode(it.value, "UTF-8")}" })
        }
        val hostValue = safe["host"] ?: safe["server"] ?: safe["url"]
        val host = (hostValue?.let { hostOf(it) ?: it.takeIf { v -> v.isNotBlank() && !v.contains(' ') } })
            ?: action.takeIf { it.contains('.') }
            ?: throw ParseException("no server address (host=...) in the link")
        return entry(safe["name"] ?: host, host, null)
    }

    private fun entry(name: String, host: String, handoff: String?): ParsedLink {
        val uri = handoff ?: ("anyconnect://connect?name=" + java.net.URLEncoder.encode(name, "UTF-8") +
            "&host=" + java.net.URLEncoder.encode(host, "UTF-8"))
        val outbound = buildJsonObject {
            put("type", "anyconnect")
            put("server", host)
            put("handoff", uri)
        }
        return ParsedLink(name, "anyconnect", outbound, engine = "cisco")
    }

    private fun tag(body: String, name: String): String? =
        Regex("<$name>(.*?)</$name>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(body)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }

    private fun hostOf(value: String): String? {
        val v = value.trim()
        val noScheme = if (v.contains("://")) v.substringAfter("://") else v
        val host = noScheme.substringBefore('/').substringBefore('?').substringBefore(':')
        return host.takeIf { it.isNotBlank() && it.contains('.') && !it.contains(' ') }
    }
}
