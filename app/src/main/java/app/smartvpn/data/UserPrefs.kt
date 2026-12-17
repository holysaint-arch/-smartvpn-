package app.smartvpn.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class IpMode(val label: String, val hint: String) {
    V4("IPv4 only", "Most compatible. Websites are reached over IPv4."),
    V6("IPv6 preferred", "Uses IPv6 when a site has it. Needs a server that supports IPv6."),
    ADAPTIVE("Adaptive", "IPv4 first, IPv6 when a site only has that."),
}

/** Which look the app uses. SYSTEM follows the phone's dark or light setting; VIOLET is always dark. */
enum class ThemeMode(val label: String, val hint: String) {
    SYSTEM("System", "Follows your phone's dark or light setting"),
    LIGHT("Light", "Frosted white glass with dark ink"),
    DARK("Dark", "Smoked glass on black"),
    VIOLET("Midnight Violet", "Violet glass on deep indigo"),
}

enum class SortMode(val label: String) {
    MANUAL("Manual"),
    PING("Ping"),
    DATE("Date added"),
    TYPE("Type"),
}

/** Everything the user can choose in Profile, Plans and Settings (besides the older AppSettings). */
data class Prefs(
    val email: String = "",
    val customDns: String = "",
    val blockAds: Boolean = false,
    val blockTrackers: Boolean = false,
    val blockAdult: Boolean = false,
    val blockMalicious: Boolean = false,
    val killSwitch: Boolean = false,
    val ipMode: IpMode = IpMode.ADAPTIVE,
    val sort: SortMode = SortMode.MANUAL,
    /** "personal" or "original" (the app's own servers, not available yet). */
    val source: String = "personal",
    /** false = Neue Montreal (default, needs the font files); true = the phone's own system font. */
    val systemFont: Boolean = false,
    /** Dark, light, or follow the phone. */
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** The config the user picked. Stays until they pick another; the eye connects to it. "" = none (Smart Connect). */
    val selectedId: String = "",
    /** When the picked config fails, connect to the fastest working one (the pick is never overwritten). */
    val fallback: Boolean = true,
    /** Calms the home animation (slower, smaller movement). */
    val reducedMotion: Boolean = false,
    /** A short vibration when the main control is tapped. */
    val haptics: Boolean = true,
) {
    /** The DNS server the VPN uses. Filtering comes from DNS servers that refuse bad domains. */
    fun dnsAddress(): String {
        val custom = customDns.trim()
        if (custom.isNotEmpty()) return if (custom.contains("://")) custom else "tcp://$custom"
        return when {
            blockAdult -> "tcp://94.140.14.15" // AdGuard Family: adult + ads + malware
            blockAds || blockTrackers -> "tcp://94.140.14.14" // AdGuard Default: ads + trackers + malware
            blockMalicious -> "tcp://1.1.1.2" // Cloudflare: malware and phishing
            else -> "https://1.1.1.1/dns-query"
        }
    }

    fun dnsStrategy(): String = when (ipMode) {
        IpMode.V4 -> "ipv4_only"
        IpMode.V6 -> "prefer_ipv6"
        IpMode.ADAPTIVE -> "prefer_ipv4"
    }
}

object UserPrefs {
    private const val PREFS = "smartvpn_user"
    private val _state = MutableStateFlow(Prefs())
    val state: StateFlow<Prefs> = _state.asStateFlow()
    private var appContext: Context? = null

    @Synchronized
    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        val p = prefs()
        _state.value = Prefs(
            email = p.getString("email", "") ?: "",
            customDns = p.getString("dns", "") ?: "",
            blockAds = p.getBoolean("ads", false),
            blockTrackers = p.getBoolean("trackers", false),
            blockAdult = p.getBoolean("adult", false),
            blockMalicious = p.getBoolean("malicious", false),
            killSwitch = p.getBoolean("kill", false),
            ipMode = runCatching { IpMode.valueOf(p.getString("ip", "ADAPTIVE")!!) }.getOrDefault(IpMode.ADAPTIVE),
            sort = runCatching { SortMode.valueOf(p.getString("sort", "MANUAL")!!) }.getOrDefault(SortMode.MANUAL),
            source = p.getString("source", "personal") ?: "personal",
            systemFont = p.getBoolean("sysfont", false),
            themeMode = runCatching { ThemeMode.valueOf(p.getString("theme", "SYSTEM")!!) }.getOrDefault(ThemeMode.SYSTEM),
            selectedId = p.getString("selected", "") ?: "",
            fallback = p.getBoolean("fallback", true),
            reducedMotion = p.getBoolean("reduced", false),
            haptics = p.getBoolean("haptics", true),
        )
    }

    @Synchronized
    fun edit(change: (Prefs) -> Prefs) {
        val v = change(_state.value)
        _state.value = v
        prefs().edit()
            .putString("email", v.email)
            .putString("dns", v.customDns)
            .putBoolean("ads", v.blockAds)
            .putBoolean("trackers", v.blockTrackers)
            .putBoolean("adult", v.blockAdult)
            .putBoolean("malicious", v.blockMalicious)
            .putBoolean("kill", v.killSwitch)
            .putString("ip", v.ipMode.name)
            .putString("sort", v.sort.name)
            .putString("source", v.source)
            .putBoolean("sysfont", v.systemFont)
            .putString("theme", v.themeMode.name)
            .putString("selected", v.selectedId)
            .putBoolean("fallback", v.fallback)
            .putBoolean("reduced", v.reducedMotion)
            .putBoolean("haptics", v.haptics)
            .apply()
    }

    /** Remembers the user's pick. Only the user (or deleting the config) changes it. */
    fun select(id: String) = edit { it.copy(selectedId = id) }

    private fun prefs() =
        (appContext ?: error("UserPrefs.init() was not called"))
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/** True for an IP address or a full URL like tls://dns.example or https://host/dns-query. */
fun looksLikeDns(text: String): Boolean {
    val t = text.trim()
    if (t.isEmpty()) return true
    if (t.contains("://")) return t.substringAfter("://").isNotBlank()
    val v4 = Regex("^(\\d{1,3})(\\.\\d{1,3}){3}$")
    val v6 = Regex("^[0-9a-fA-F:]+$")
    return v4.matches(t) || (t.contains(':') && v6.matches(t))
}
