package app.smartvpn.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** Local loopback proxy that the app uses to test a profile (password protected). */
data class LocalProxy(val port: Int, val user: String, val pass: String)

/**
 * Builds the full sing-box configuration for one profile.
 *
 * Pure Kotlin so it can be unit tested without a phone.
 * Targets sing-box 1.11.x.
 */
object ConfigBuilder {

    private val pretty = Json { prettyPrint = true }

    fun build(
        outbound: JsonObject,
        local: LocalProxy,
        withTun: Boolean = true,
        logLevel: String = "warn",
    ): String {
        val proxyOutbound = JsonObject(outbound + ("tag" to JsonPrimitive("proxy")))

        val root = buildJsonObject {
            putJsonObject("log") {
                put("level", logLevel)
                put("timestamp", true)
            }

            putJsonObject("dns") {
                putJsonArray("servers") {
                    addJsonObject {
                        put("tag", "dns-remote")
                        put("address", "https://1.1.1.1/dns-query")
                        put("detour", "proxy")
                    }
                    addJsonObject {
                        put("tag", "dns-local")
                        put("address", "local")
                    }
                }
                putJsonArray("rules") {
                    // When sing-box itself needs the proxy server's IP, use the phone's normal DNS.
                    addJsonObject {
                        put("outbound", "any")
                        put("server", "dns-local")
                    }
                }
                put("final", "dns-remote")
                put("strategy", "ipv4_only")
            }

            putJsonArray("inbounds") {
                if (withTun) {
                    addJsonObject {
                        put("type", "tun")
                        put("tag", "tun-in")
                        putJsonArray("address") {
                            add("172.19.0.1/28")
                            add("fdfe:dcba:9876::1/126")
                        }
                        put("mtu", 9000)
                        put("auto_route", true)
                        put("stack", "mixed")
                    }
                }
                addJsonObject {
                    put("type", "mixed")
                    put("tag", "mixed-in")
                    put("listen", "127.0.0.1")
                    put("listen_port", local.port)
                    putJsonArray("users") {
                        addJsonObject {
                            put("username", local.user)
                            put("password", local.pass)
                        }
                    }
                }
            }

            putJsonArray("outbounds") {
                add(proxyOutbound)
                addJsonObject {
                    put("type", "direct")
                    put("tag", "direct")
                }
            }

            putJsonObject("route") {
                putJsonArray("rules") {
                    addJsonObject { put("action", "sniff") }
                    addJsonObject {
                        put("protocol", "dns")
                        put("action", "hijack-dns")
                    }
                    addJsonObject {
                        put("ip_is_private", true)
                        put("outbound", "direct")
                    }
                }
                put("final", "proxy")
                put("auto_detect_interface", true)
            }
        }
        return pretty.encodeToString(JsonObject.serializer(), root)
    }
}
