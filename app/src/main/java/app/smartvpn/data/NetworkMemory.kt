package app.smartvpn.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

@Serializable
data class Score(val score: Int = 0, val lastSuccess: Long = 0L)

/**
 * Remembers which profile worked on which network.
 *
 * A network is identified by a short key such as "wifi:192.168.1.1" or
 * "cell:43211" (see NetworkKey). Smart Connect tries the profiles that
 * worked on the current network first.
 */
object NetworkMemory {
    private const val PREFS = "smartvpn_memory"
    private const val KEY = "scores"
    private const val MAX_SCORE = 20
    private const val MIN_SCORE = -5

    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = MapSerializer(
        String.serializer(),
        MapSerializer(String.serializer(), Score.serializer()),
    )

    private var appContext: Context? = null
    private var data: MutableMap<String, MutableMap<String, Score>> = mutableMapOf()

    @Synchronized
    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        val raw = appContext!!.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return
        data = try {
            json.decodeFromString(serializer, raw)
                .mapValues { it.value.toMutableMap() }
                .toMutableMap()
        } catch (e: Exception) {
            mutableMapOf()
        }
    }

    @Synchronized
    fun record(networkKey: String, profileId: String, success: Boolean) {
        val perNetwork = data.getOrPut(networkKey) { mutableMapOf() }
        val old = perNetwork[profileId] ?: Score()
        perNetwork[profileId] = if (success) {
            Score((old.score + 2).coerceAtMost(MAX_SCORE), System.currentTimeMillis())
        } else {
            old.copy(score = (old.score - 1).coerceAtLeast(MIN_SCORE))
        }
        save()
    }

    /** Profiles that worked here before come first; ties keep the list order. */
    @Synchronized
    fun order(networkKey: String, profiles: List<Profile>): List<Profile> {
        val perNetwork = data[networkKey] ?: emptyMap()
        return profiles.withIndex()
            .sortedWith(
                compareByDescending<IndexedValue<Profile>> {
                    perNetwork[it.value.id]?.score ?: 0
                }.thenByDescending {
                    perNetwork[it.value.id]?.lastSuccess ?: 0L
                }.thenBy { it.index },
            )
            .map { it.value }
    }

    private fun save() {
        val ctx = appContext ?: return
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, json.encodeToString(serializer, data))
            .apply()
    }
}
