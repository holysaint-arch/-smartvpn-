package app.smartvpn.vpn

import android.content.Context
import android.content.Intent
import android.net.Uri
import app.smartvpn.data.Profile
import kotlinx.serialization.json.JsonPrimitive

/** Opens a Cisco entry in the official Cisco Secure Client. This app does not run Cisco's protocol itself. */
object CiscoHandoff {
    private const val CISCO_PACKAGE = "com.cisco.anyconnect.vpn.android.avf"

    /** Returns a short message for the user. */
    fun open(context: Context, profile: Profile): String {
        val link = (profile.outbound["handoff"] as? JsonPrimitive)?.content
            ?: return "This Cisco entry has no link to open"
        val view = Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(view)
            "Opened in Cisco Secure Client. Sign in there."
        } catch (e: Exception) {
            try {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$CISCO_PACKAGE"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                "Cisco Secure Client is not installed. Opening its store page."
            } catch (e2: Exception) {
                "Install Cisco Secure Client to use this entry."
            }
        }
    }
}
