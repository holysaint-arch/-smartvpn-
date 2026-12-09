package app.smartvpn.vpn

import app.smartvpn.core.ClashApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/** Talks to sing-box's local control API (127.0.0.1). Blocking calls: run them off the main thread. */
class ClashClient(private val api: ClashApi) {

    private val http = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private fun builder(path: String, query: Map<String, String> = emptyMap()): Request.Builder {
        val url = "http://127.0.0.1:${api.port}$path".toHttpUrl().newBuilder().apply {
            query.forEach { (k, v) -> addQueryParameter(k, v) }
        }.build()
        return Request.Builder().url(url).header("Authorization", "Bearer ${api.secret}")
    }

    /** Pings every server through itself. Returns tag -> milliseconds; servers that failed are missing. */
    fun testAll(timeoutMs: Int = 5000): Map<String, Int> {
        val request = builder(
            "/group/proxy/delay",
            mapOf("url" to "https://www.gstatic.com/generate_204", "timeout" to timeoutMs.toString()),
        ).get().build()
        val client = http.newBuilder().readTimeout(timeoutMs + 5000L, TimeUnit.MILLISECONDS).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw java.io.IOException("ping test: HTTP ${response.code}")
            val body = response.body?.string().orEmpty()
            val obj = Json.parseToJsonElement(body).jsonObject
            return obj.mapNotNull { (tag, value) ->
                val ms = (value as? JsonPrimitive)?.content?.toIntOrNull() ?: return@mapNotNull null
                if (ms > 0) tag to ms else null
            }.toMap()
        }
    }

    /** Makes the selector "proxy" use this server. */
    fun select(tag: String) {
        val body = """{"name":${JsonPrimitive(tag)}}""".toRequestBody("application/json".toMediaType())
        val request = builder("/proxies/proxy").put(body).build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw java.io.IOException("select: HTTP ${response.code}")
        }
    }

    /** Total bytes (upload, download) since the engine started. */
    fun totals(): Pair<Long, Long>? = try {
        http.newCall(builder("/connections").get().build()).execute().use { response ->
            if (!response.isSuccessful) return null
            val obj: JsonObject = Json.parseToJsonElement(response.body?.string().orEmpty()).jsonObject
            val up = obj["uploadTotal"]?.jsonPrimitive?.long ?: return null
            val down = obj["downloadTotal"]?.jsonPrimitive?.long ?: return null
            up to down
        }
    } catch (e: Exception) {
        null
    }
}
