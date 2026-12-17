package app.smartvpn.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.smartvpn.data.AppSettings
import app.smartvpn.data.SessionHistory
import app.smartvpn.data.UserPrefs
import app.smartvpn.vpn.Format
import app.smartvpn.vpn.VpnState
import app.smartvpn.vpn.VpnStatus
import kotlinx.coroutines.delay
import java.util.Locale

/** Live numbers, recorded sessions and a plain list of what the app can see. Nothing here is estimated. */
@Composable
fun StatsScreen() {
    val state by VpnStatus.state.collectAsStateWithLifecycle()
    val connected = state as? VpnState.Connected
    var tab by rememberSaveable { mutableStateOf(0) }

    Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
        SubpageHeader("STATS", badge = if (connected != null) "ACTIVE TUNNEL" else "IDLE")
        SegmentedBar(
            listOf("OVERVIEW", "HISTORY", "DIAGNOSTICS"), tab, { tab = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
        when (tab) {
            0 -> Overview()
            1 -> History()
            else -> Diagnostics()
        }
    }
}

@Composable
private fun Overview() {
    val palette = LocalPalette.current
    val state by VpnStatus.state.collectAsStateWithLifecycle()
    val traffic by VpnStatus.traffic.collectAsStateWithLifecycle()
    val history by VpnStatus.history.collectAsStateWithLifecycle()
    val since by VpnStatus.connectedSince.collectAsStateWithLifecycle()
    val ip by VpnStatus.ip.collectAsStateWithLifecycle()
    val connected = state as? VpnState.Connected

    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(connected != null) {
        while (connected != null) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }

    if (connected == null) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            MatteCard {
                Text(
                    when (state) {
                        is VpnState.Connecting -> "Connecting"
                        VpnState.Paused -> "Paused"
                        else -> "Not connected"
                    },
                    color = palette.text, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(4.dp))
                Text("Connect to see live speed, session totals and latency.", color = palette.muted, fontSize = 12.sp)
            }
        }
        return
    }

    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max)) {
            StatTile("DOWNLOAD SPEED", Format.speed(traffic.downSpeed), Modifier.weight(1f).fillMaxHeight())
            StatTile("UPLOAD SPEED", Format.speed(traffic.upSpeed), Modifier.weight(1f).fillMaxHeight())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max)) {
            StatTile("TOTAL DOWNLOADED", Format.bytes(traffic.downTotal), Modifier.weight(1f).fillMaxHeight())
            StatTile("TOTAL UPLOADED", Format.bytes(traffic.upTotal), Modifier.weight(1f).fillMaxHeight())
        }
        MatteCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                LegendText("Download", palette.text)
                LegendText("Upload", palette.muted)
            }
            Spacer(Modifier.height(10.dp))
            TrafficChart(history, palette.text, palette.muted, modifier = Modifier.fillMaxWidth().height(100.dp))
            Spacer(Modifier.height(6.dp))
            Text("Last 60 seconds", color = palette.muted, fontSize = 11.sp)
        }
        MatteCard {
            Label("THIS SESSION")
            Spacer(Modifier.height(8.dp))
            DetailLine("Duration", uptimeText(since, now))
            DetailLine("Server", connected.profileName)
            DetailLine("Latency", if (connected.latencyMs > 0) "${connected.latencyMs} ms" else "Not measured")
            ip?.let { d ->
                val place = listOf(d.city, d.country).filter { it.isNotEmpty() }.joinToString(", ")
                if (place.isNotEmpty()) DetailLine("Location", place)
                DetailLine("IP address", d.ip)
                if (d.isp.isNotEmpty()) DetailLine("Provider", d.isp)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun History() {
    val palette = LocalPalette.current
    val items by SessionHistory.items.collectAsStateWithLifecycle()
    if (items.isEmpty()) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            MatteCard {
                Text("No recorded sessions yet.", color = palette.text, fontSize = 14.sp)
                Text("Each time you connect, the session is recorded on this phone only.", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        return
    }
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.asReversed().forEach { r ->
            MatteCard {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text(r.server, color = palette.text, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Tag(r.result.uppercase())
                }
                Spacer(Modifier.height(4.dp))
                val duration = String.format(Locale.US, "%02d:%02d:%02d", r.seconds / 3600, (r.seconds % 3600) / 60, r.seconds % 60)
                Text("${SessionHistory.dateText(r.startedAt)}  ·  $duration", color = palette.muted, fontSize = 11.sp)
                Text(
                    "${r.protocol.ifEmpty { "—" }}  ·  ↓ ${Format.bytes(r.downBytes)}  ↑ ${Format.bytes(r.upBytes)}",
                    color = palette.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        MonoButton("CLEAR HISTORY", onClick = { SessionHistory.clear() }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun Diagnostics() {
    val palette = LocalPalette.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val state by VpnStatus.state.collectAsStateWithLifecycle()
    val ip by VpnStatus.ip.collectAsStateWithLifecycle()
    val prefs by UserPrefs.state.collectAsStateWithLifecycle()
    val settings by AppSettings.state.collectAsStateWithLifecycle()
    val connected = state as? VpnState.Connected

    val network = networkType(context)
    val dns = when {
        prefs.customDns.isNotBlank() -> "Custom"
        prefs.blockAds || prefs.blockTrackers || prefs.blockAdult || prefs.blockMalicious -> "Filtering"
        else -> "Automatic"
    }
    val rows = listOf(
        "Tunnel" to when (state) {
            is VpnState.Connected -> "Connected"
            is VpnState.Connecting -> "Connecting"
            is VpnState.Failed -> "Failed"
            VpnState.Paused -> "Paused"
            VpnState.Disconnected -> "Disconnected"
        },
        "Active server" to (connected?.profileName ?: "—"),
        "Measured latency" to (connected?.latencyMs?.takeIf { it > 0 }?.let { "$it ms" } ?: "Not measured"),
        "Tunnel IP address" to (if (connected != null) ip?.ip ?: "Looking up" else "—"),
        "Provider" to (ip?.isp?.takeIf { connected != null && it.isNotEmpty() } ?: "—"),
        "Network" to network,
        "DNS" to dns,
        "IP version" to prefs.ipMode.label,
        "Connection type" to settings.transport.label,
        "Kill switch" to if (prefs.killSwitch) "On" else "Off",
    )

    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MatteCard {
            Label("WHAT THE APP CAN SEE")
            Spacer(Modifier.height(8.dp))
            rows.forEachIndexed { i, (k, v) ->
                if (i > 0) RowDivider()
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(k, color = palette.muted, fontSize = 12.sp)
                    Text(v, color = palette.text, fontSize = 12.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 16.dp))
                }
            }
        }
        Text(
            "There is no packet-loss or DNS-leak test in the app, so those are not shown.",
            color = LocalPalette.current.faint, fontSize = 10.5.sp, modifier = Modifier.padding(horizontal = 4.dp),
        )
        MonoButton(
            "COPY REPORT",
            onClick = {
                val text = "ETERNAL diagnostics\n" + rows.joinToString("\n") { "${it.first}: ${it.second}" }
                clipboard.setText(AnnotatedString(text))
                Toast.makeText(context, "Report copied", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
    }
}

/** What kind of network the phone is on, as far as Android says. A VPN hides the network under it, and that is said plainly. */
private fun networkType(context: Context): String = try {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val caps = cm.getNetworkCapabilities(cm.activeNetwork)
    when {
        caps == null -> "No network"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "Through a VPN"
        else -> "Unknown"
    }
} catch (e: Exception) {
    "Unknown"
}

@Composable
private fun Label(text: String) {
    Text(text, color = LocalPalette.current.muted, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp)
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    MatteCard(modifier = modifier) {
        Label(label)
        Spacer(Modifier.height(6.dp))
        Text(
            value,
            color = LocalPalette.current.text,
            fontSize = 19.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    val palette = LocalPalette.current
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = palette.muted, fontSize = 12.sp)
        Text(
            value,
            color = palette.text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 16.dp),
        )
    }
}
