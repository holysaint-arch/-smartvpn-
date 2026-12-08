package app.smartvpn.parse

import app.smartvpn.data.Profile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Handles whatever the user pastes: one link, many links (one per line),
 * a base64 blob, or a subscription URL (http/https).
 */
object Importer {

    data class Outcome(
        val profiles: List<Profile>,
        val errors: List<String>,
    )

    suspend fun fromInput(input: String): Outcome {
        val text = input.trim()
        if (text.isEmpty()) return Outcome(emptyList(), listOf("Nothing to import"))

        val isSubscriptionUrl = !text.contains('\n') &&
            (text.startsWith("http://", ignoreCase = true) || text.startsWith("https://", ignoreCase = true))

        val body = if (isSubscriptionUrl) {
            try {
                fetch(text)
            } catch (e: Exception) {
                return Outcome(emptyList(), listOf("Could not download subscription: ${e.message}"))
            }
        } else {
            text
        }
        return fromText(body)
    }

    /** Pure function (no network): text -> profiles. */
    fun fromText(text: String): Outcome {
        val links = extractLinks(text)
        if (links.isEmpty()) {
            return Outcome(emptyList(), listOf("No supported links found"))
        }
        val profiles = mutableListOf<Profile>()
        val errors = mutableListOf<String>()
        for (link in links) {
            try {
                val parsed = LinkParser.parse(link)
                profiles.add(
                    Profile(
                        id = UUID.randomUUID().toString(),
                        name = parsed.name,
                        protocol = parsed.protocol,
                        outbound = parsed.outbound,
                    ),
                )
            } catch (e: ParseException) {
                errors.add("${link.take(24)}...: ${e.message}")
            }
        }
        return Outcome(profiles, errors)
    }

    fun extractLinks(text: String): List<String> {
        val trimmed = text.trim()
        val plain = if (trimmed.contains("://")) {
            trimmed
        } else {
            LinkParser.decodeBase64(trimmed) ?: trimmed
        }
        return plain.lines()
            .map { it.trim() }
            .filter { it.contains("://") && !it.startsWith("http", ignoreCase = true) }
    }

    private suspend fun fetch(url: String): String = withContext(Dispatchers.IO) {
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "v2rayNG/1.8.5")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw java.io.IOException("HTTP ${response.code}")
            response.body?.string() ?: throw java.io.IOException("empty response")
        }
    }
}
