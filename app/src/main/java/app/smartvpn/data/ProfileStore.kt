package app.smartvpn.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Saves the profile list on the phone (private app storage). */
object ProfileStore {
    private const val PREFS = "smartvpn_profiles"
    private const val KEY = "list"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val serializer = ListSerializer(Profile.serializer())

    private val _profiles = MutableStateFlow<List<Profile>>(emptyList())
    val profiles: StateFlow<List<Profile>> = _profiles.asStateFlow()

    private var appContext: Context? = null

    @Synchronized
    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        val raw = prefs().getString(KEY, null) ?: return
        _profiles.value = try {
            json.decodeFromString(serializer, raw)
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** Adds profiles, skipping ones that already exist. Returns how many were new. */
    @Synchronized
    fun addAll(items: List<Profile>): Int {
        val current = _profiles.value.toMutableList()
        var added = 0
        for (item in items) {
            if (current.none { it.outbound == item.outbound }) {
                current.add(item)
                added++
            }
        }
        if (added > 0) save(current)
        return added
    }

    @Synchronized
    fun remove(id: String) {
        save(_profiles.value.filterNot { it.id == id })
    }

    /** Replaces a profile's settings (used to save an OpenVPN login). */
    @Synchronized
    fun update(id: String, transform: (Profile) -> Profile) {
        save(_profiles.value.map { if (it.id == id) transform(it) else it })
    }

    @Synchronized
    fun clear() {
        save(emptyList())
    }

    fun find(id: String): Profile? = _profiles.value.firstOrNull { it.id == id }

    private fun save(list: List<Profile>) {
        _profiles.value = list
        prefs().edit().putString(KEY, json.encodeToString(serializer, list)).apply()
    }

    private fun prefs() =
        (appContext ?: error("ProfileStore.init() was not called"))
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
