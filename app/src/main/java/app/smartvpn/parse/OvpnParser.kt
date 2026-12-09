package app.smartvpn.parse

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * OpenVPN `.ovpn` files. The file is kept as text (the OpenVPN engine reads it itself);
 * only options that would fight with the app are removed.
 */
object OvpnParser {

    /** Lines starting with these words are dropped: the app controls them. */
    private val dropped = setOf(
        "dev", "dev-type", "dev-node", "management", "management-client", "management-hold",
        "management-query-passwords", "management-query-proxy", "management-forget-disconnect",
        "management-signal", "management-log-cache", "management-external-key",
        "daemon", "log", "log-append", "writepid", "up", "down", "route-up", "route-pre-down",
        "ipchange", "tls-verify", "client-connect", "client-disconnect", "learn-address",
        "auth-user-pass-verify", "script-security", "route-noexec", "ifconfig-noexec",
        "user", "group", "chroot", "cd", "status", "status-version", "syslog", "inetd",
        "resolv-retry", "machine-readable-output", "connect-retry", "verb",
    )

    fun looksLikeOvpn(text: String): Boolean {
        val lines = text.lines().map { it.trim() }
        return lines.any { it.startsWith("remote ") } &&
            (lines.any { it == "client" || it == "pull" || it.startsWith("<ca>") || it.startsWith("ca ") })
    }

    fun parse(text: String, fileName: String?): ParsedLink {
        val kept = StringBuilder()
        var proto = "udp"
        var host: String? = null
        var port = 1194
        var needsAuth = false
        var inBlock: String? = null

        for (raw in text.replace("\r", "").lines()) {
            val line = raw.trim()
            // inline <ca> ... </ca> blocks are copied untouched
            if (inBlock != null) {
                kept.append(raw).append('\n')
                if (line == "</$inBlock>") inBlock = null
                continue
            }
            if (line.startsWith("<") && line.endsWith(">") && !line.startsWith("</")) {
                inBlock = line.substring(1, line.length - 1)
                kept.append(raw).append('\n')
                continue
            }
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(";")) continue

            val parts = line.split(Regex("\\s+"))
            val word = parts[0].lowercase()
            when (word) {
                "proto" -> if (parts.size > 1) proto = parts[1].lowercase()
                "remote" -> if (host == null && parts.size > 1) {
                    host = parts[1]
                    port = parts.getOrNull(2)?.toIntOrNull() ?: 1194
                    parts.getOrNull(3)?.let { p -> if (p.startsWith("tcp")) proto = "tcp" else if (p.startsWith("udp")) proto = "udp" }
                }
                "auth-user-pass" -> if (parts.size == 1) needsAuth = true
            }
            if (word in dropped) continue
            kept.append(line).append('\n')
        }
        if (host == null) throw ParseException("openvpn: no 'remote' line in the file")

        val name = fileName?.takeIf { it.isNotBlank() } ?: "OpenVPN $host"
        val outbound = buildJsonObject {
            put("type", "openvpn")
            put("server", host)
            put("server_port", port)
            put("proto", proto)
            put("config", kept.toString())
            put("needs_auth", needsAuth)
            put("username", "")
            put("password", "")
        }
        return ParsedLink(name, "openvpn", outbound, engine = "openvpn")
    }
}
