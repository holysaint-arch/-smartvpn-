package app.smartvpn.vpn

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.telephony.TelephonyManager

/**
 * A short label for the network the phone is on right now, ignoring the VPN itself:
 * "wifi:<router address>", "cell:<operator code>", "eth" or "other".
 * Needs no location or phone permission.
 */
object NetworkKey {

    @Suppress("DEPRECATION")
    fun current(context: Context): String {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return "unknown"

        val candidates = cm.allNetworks.mapNotNull { network ->
            val caps = cm.getNetworkCapabilities(network) ?: return@mapNotNull null
            val usable = !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            if (usable) Pair(caps, cm.getLinkProperties(network)) else null
        }
        val best = candidates.firstOrNull {
            it.first.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } ?: candidates.firstOrNull() ?: return "offline"

        val caps = best.first
        val linkProperties = best.second
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
                val gateway = linkProperties?.routes
                    ?.firstOrNull { it.isDefaultRoute && it.gateway != null }
                    ?.gateway?.hostAddress
                "wifi:" + (gateway ?: "unknown")
            }
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                val operator = try {
                    context.getSystemService(TelephonyManager::class.java)?.networkOperator
                } catch (e: SecurityException) {
                    null
                }
                "cell:" + (operator?.takeIf { it.isNotEmpty() } ?: "unknown")
            }
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "eth"
            else -> "other"
        }
    }
}
