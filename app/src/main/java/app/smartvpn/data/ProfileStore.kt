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

    @Synchronized
    fun removeAll(ids: Set<String>) {
        save(_profiles.value.filterNot { it.id in ids })
    }

    /** Moves one profile up (-1) or down (+1) in the manual order. */
    @Synchronized
    fun move(id: String, delta: Int) {
        val list = _profiles.value.toMutableList()
        val i = list.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j < 0 || j >= list.size) return
        val item = list.removeAt(i)
        list.add(j, item)
        save(list)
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
