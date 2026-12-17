package app.smartvpn.vpn

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import androidx.core.content.ContextCompat
import app.smartvpn.data.ConnectIntent

/**
 * Brings the VPN back after the phone restarts or the app is updated, but only if the user had it on and Android's
 * VPN permission is still granted. It never turns the VPN on for someone who had switched it off.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        if (!ConnectIntent.wanted(context)) return
        if (VpnService.prepare(context) != null) return
        try {
            ContextCompat.startForegroundService(
                context,
                Intent(context, SmartVpnService::class.java).setAction(SmartVpnService.ACTION_RESTORE),
            )
        } catch (e: Exception) {
            // Android refused to start it from here; the user connects from the app instead.
        }
    }
}
