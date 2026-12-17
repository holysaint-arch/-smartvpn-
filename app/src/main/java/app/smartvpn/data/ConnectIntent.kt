package app.smartvpn.data

import android.content.Context

/**
 * What the user last asked for, kept on the phone so the VPN can come back after Android closes the app or the phone
 * restarts. [wanted] is true after Connect or Resume and false after Disconnect, Pause or when Android revokes the VPN.
 * [profileId] is the config the session was started with ("" = none picked, so Smart Connect).
 * It holds no secrets: only a yes/no and a config id.
 */
object ConnectIntent {
    private const val PREFS = "smartvpn_intent"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun wanted(context: Context): Boolean = prefs(context).getBoolean("wanted", false)

    fun profileId(context: Context): String = prefs(context).getString("profile", "") ?: ""

    fun setWanted(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("wanted", value).apply()
    }

    fun setProfile(context: Context, id: String?) {
        prefs(context).edit().putString("profile", id ?: "").apply()
    }
}
