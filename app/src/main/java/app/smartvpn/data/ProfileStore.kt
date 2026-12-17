package app.smartvpn.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Saves the profile list on the phone (private app storage), encrypted with a key from the Android Keystore.
 * Older versions stored the list as plain text; it is read once, saved again encrypted, and the plain copy removed.
 * If encryption is not possible, the plain copy is kept, so servers are never lost.
 */
object ProfileStore {
    private const val PREFS = "smartvpn_profiles"
    private const val KEY = "list"
    private const val ENC_KEY = "list_enc"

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
        val encrypted = prefs().getString(ENC_KEY, null)
        val legacy = prefs().getString(KEY, null)
        val decrypted = if (encrypted != null) SecureStore.decrypt(encrypted) else null
        if (encrypted != null && decrypted == null && legacy == null) {
            // The key could not open the saved list (rare Keystore trouble). Keep the blob so it is never overwritten.
            prefs().edit().putString("list_enc_unreadable", encrypted).apply()
        }
        val raw = decrypted ?: legacy ?: return
        val list = try {
            json.decodeFromString(serializer, raw)
        } catch (e: Exception) {
            emptyList()
        }
        _profiles.value = list
        // Move an old plain-text list to the encrypted form.
        if (list.isNotEmpty() && (encrypted == null || legacy != null)) save(list)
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
        val text = json.encodeToString(serializer, list)
        val encrypted = SecureStore.encrypt(text)
        val edit = prefs().edit()
        // The encrypted copy is used only if it reads back to exactly the same text.
        if (encrypted != null && SecureStore.decrypt(encrypted) == text) {
            edit.putString(ENC_KEY, encrypted).remove(KEY)
        } else {
            edit.putString(KEY, text).remove(ENC_KEY)
        }
        edit.apply()
    }

    private fun prefs() =
        (appContext ?: error("ProfileStore.init() was not called"))
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
