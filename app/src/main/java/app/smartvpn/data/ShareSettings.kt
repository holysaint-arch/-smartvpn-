package app.smartvpn.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.SecureRandom

/** Settings for sharing the VPN with other phones over the hotspot (a password-protected proxy). */
data class Share(val enabled: Boolean, val port: Int, val user: String, val pass: String)

object ShareSettings {
    private const val PREFS = "smartvpn_share"
    private val _state = MutableStateFlow(Share(false, 8282, "vpn", "changeme"))
    val state: StateFlow<Share> = _state.asStateFlow()
    private var appContext: Context? = null

    @Synchronized
    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        val p = prefs()
        // Newer versions keep the password encrypted ("pass_enc"); older ones kept it as plain text ("pass").
        var pass = p.getString("pass_enc", null)?.let { SecureStore.decrypt(it) } ?: p.getString("pass", null)
        if (pass == null) pass = randomPass()
        savePass(pass)
        _state.value = Share(
            enabled = p.getBoolean("enabled", false),
            port = p.getInt("port", 8282),
            user = p.getString("user", "vpn") ?: "vpn",
            pass = pass,
        )
    }

    @Synchronized
    fun setEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(enabled = enabled)
        prefs().edit().putBoolean("enabled", enabled).apply()
    }

    @Synchronized
    fun newPassword() {
        val pass = randomPass()
        _state.value = _state.value.copy(pass = pass)
        savePass(pass)
    }

    /** Stores the password encrypted when the Keystore works, plain text otherwise (never lost). */
    private fun savePass(pass: String) {
        val encrypted = SecureStore.encrypt(pass)
        val edit = prefs().edit()
        if (encrypted != null && SecureStore.decrypt(encrypted) == pass) {
            edit.putString("pass_enc", encrypted).remove("pass")
        } else {
            edit.putString("pass", pass).remove("pass_enc")
        }
        edit.apply()
    }

    private fun randomPass(): String {
        val alphabet = "abcdefghjkmnpqrstuvwxyz23456789"
        val r = SecureRandom()
        return buildString { repeat(8) { append(alphabet[r.nextInt(alphabet.length)]) } }
    }

    private fun prefs() =
        (appContext ?: error("ShareSettings.init() was not called"))
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
