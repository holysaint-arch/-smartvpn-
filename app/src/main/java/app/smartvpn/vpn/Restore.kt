package app.smartvpn.vpn

/** What to do when the system brings the VPN service back (after the app was closed, a reboot, or Android's always-on VPN). */
internal data class RestorePlan(val connect: Boolean, val profileId: String?, val reason: String)

/**
 * Pure decision, so it can be tested without a phone.
 * - Nothing happens unless the user had the VPN on ([wanted]) or the system's always-on VPN asked for it.
 * - Without Android's VPN permission nothing can start; the user has to open the app once.
 * - The config used is the one the last session started with; if that was deleted, the user's saved pick; if neither
 *   exists, Smart Connect (null).
 */
internal fun planRestore(
    wanted: Boolean,
    permissionGranted: Boolean,
    storedId: String,
    storedExists: Boolean,
    pickId: String,
    pickExists: Boolean,
): RestorePlan {
    if (!wanted) return RestorePlan(false, null, "the VPN was not on")
    if (!permissionGranted) return RestorePlan(false, null, "VPN permission is missing; open ETERNAL and connect once")
    val id = when {
        storedId.isNotEmpty() && storedExists -> storedId
        pickId.isNotEmpty() && pickExists -> pickId
        else -> null
    }
    return RestorePlan(true, id, "reconnecting")
}
