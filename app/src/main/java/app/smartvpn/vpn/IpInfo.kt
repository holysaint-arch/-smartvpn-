package app.smartvpn.vpn

import app.smartvpn.core.LocalProxy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import okhttp3.Request

data class IpDetails(
    val ip: String,
    val country: String,
    val countryCode: String,
    val city: String,
    val isp: String,
)

/** Asks a public "what is my IP" service THROUGH the VPN, so the answer is the VPN server's address. */
object IpInfo {

    fun lookup(local: LocalProxy?): IpDetails? {
        val client = Prober.clientThrough(local, 8000)
        // 1) ipwho.is
        try {
            val body = fetch(client, "https://ipwho.is/")
            val j = Json.parseToJsonElement(body).jsonObject
            val ip = j.text("ip")
            if (ip.isNotEmpty() && j.text("success") != "false") {
                val conn = j["connection"] as? JsonObject
                return IpDetails(ip, j.text("country"), j.text("country_code"), j.text("city"), conn?.text("isp").orEmpty())
            }
        } catch (e: Exception) {
            // try the next one
        }
        // 2) ipinfo.io
        try {
            val body = fetch(client, "https://ipinfo.io/json")
            val j = Json.parseToJsonElement(body).jsonObject
            val ip = j.text("ip")
            if (ip.isNotEmpty()) {
                val code = j.text("country")
                return IpDetails(ip, countryName(code), code, j.text("city"), j.text("org"))
            }
        } catch (e: Exception) {
            // give up
        }
        return null
    }

    private fun fetch(client: okhttp3.OkHttpClient, url: String): String {
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw java.io.IOException("HTTP ${response.code}")
            return response.body?.string().orEmpty()
        }
    }

    private fun JsonObject.text(key: String): String =
        (this[key] as? JsonPrimitive)?.content?.takeIf { it != "null" }.orEmpty()

    private fun countryName(code: String): String =
        if (code.length == 2) java.util.Locale("", code).getDisplayCountry(java.util.Locale.ENGLISH) else code

    /** "DE" -> the flag emoji. */
    fun flag(code: String): String {
        if (code.length != 2) return ""
        val base = 0x1F1E6 - 'A'.code
        return code.uppercase().map { String(Character.toChars(base + it.code)) }.joinToString("")
    }
}
