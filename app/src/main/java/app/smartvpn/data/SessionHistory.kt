package app.smartvpn.data

import android.content.Context
import app.smartvpn.vpn.VpnState
import app.smartvpn.vpn.VpnStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One finished (or failed) connection, as shown on the Stats > History tab. */
data class SessionRecord(
    val server: String,
    val protocol: String,
    val startedAt: Long,
    val seconds: Long,
    val downBytes: Long,
    val upBytes: Long,
    /** "Disconnected" or "Failed". */
    val result: String,
)

/**
 * Keeps the last 20 sessions on this phone only. It watches the real tunnel state, so the entries are what really
 * happened: a session starts when the tunnel comes up and ends when it goes down or switches server.
 */
object SessionHistory {
    private const val PREFS = "smartvpn_history"
    private const val MAX = 20

    private val _items = MutableStateFlow<List<SessionRecord>>(emptyList())
    val items: StateFlow<List<SessionRecord>> = _items.asStateFlow()

    private var appContext: Context? = null
    private var started = false
    @Volatile private var latest = app.smartvpn.vpn.Traffic()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Synchronized
    fun start(context: Context) {
        if (started) return
        started = true
        appContext = context.applicationContext
        _items.value = load()
        scope.launch {
            VpnStatus.traffic.collect { t ->
                // The service resets the counters when a tunnel stops, so only keep growing numbers.
                if (t.downTotal >= latest.downTotal && t.upTotal >= latest.upTotal) latest = t
            }
        }
        scope.launch {
            var current: VpnState.Connected? = null
            var since = 0L
            VpnStatus.state.collect { st ->
                if (st is VpnState.Connected) {
                    if (current == null || current?.profileId != st.profileId) {
                        current?.let { end(it, since, latest, "Disconnected") }
                        current = st
                        since = System.currentTimeMillis()
                        latest = app.smartvpn.vpn.Traffic()
                    }
                } else {
                    val c = current
                    if (c != null) {
                        end(c, since, latest, "Disconnected")
                        current = null
                    } else if (st is VpnState.Failed) {
                        val prev = _items.value.firstOrNull()
                        val now = System.currentTimeMillis()
                        if (prev == null || prev.result != "Failed" || now - prev.startedAt > 60_000L) {
                            add(SessionRecord("—", "—", now, 0, 0, 0, "Failed"))
                        }
                    }
                }
            }
        }
    }

    private fun end(c: VpnState.Connected, since: Long, traffic: app.smartvpn.vpn.Traffic, result: String) {
        val secs = ((System.currentTimeMillis() - since) / 1000L).coerceAtLeast(1L)
        val protocol = ProfileStore.find(c.profileId)?.protocol?.uppercase(Locale.US) ?: "—"
        add(SessionRecord(c.profileName, protocol, since, secs, traffic.downTotal, traffic.upTotal, result))
    }

    @Synchronized
    private fun add(r: SessionRecord) {
        val next = (listOf(r) + _items.value).take(MAX)
        _items.value = next
        save(next)
    }

    @Synchronized
    fun clear() {
        _items.value = emptyList()
        prefs()?.edit()?.remove("items")?.apply()
    }

    fun dateText(ms: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(ms))

    private fun save(list: List<SessionRecord>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("s", it.server).put("p", it.protocol).put("t", it.startedAt)
                    .put("d", it.seconds).put("dn", it.downBytes).put("up", it.upBytes).put("r", it.result),
            )
        }
        prefs()?.edit()?.putString("items", arr.toString())?.apply()
    }

    private fun load(): List<SessionRecord> = runCatching {
        val arr = JSONArray(prefs()?.getString("items", "[]") ?: "[]")
        (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            SessionRecord(
                o.optString("s"), o.optString("p"), o.optLong("t"), o.optLong("d"),
                o.optLong("dn"), o.optLong("up"), o.optString("r", "Disconnected"),
            )
        }
    }.getOrDefault(emptyList())

    private fun prefs() = appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
