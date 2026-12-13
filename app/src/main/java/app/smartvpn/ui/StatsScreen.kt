package app.smartvpn.ui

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.smartvpn.vpn.Format
import app.smartvpn.vpn.VpnState
import app.smartvpn.vpn.VpnStatus
import kotlinx.coroutines.delay

private val CardShape = RoundedCornerShape(16.dp)

/** Live numbers for the current session. Everything here is measured by the app; nothing is estimated. */
@Composable
fun StatsScreen() {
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

    Column(modifier = Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp)) {
        Text(
            "Activity",
            color = palette.text,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 22.dp),
        )
        Text(
            "Live numbers measured on this phone",
            color = palette.muted,
            fontSize = 11.5.sp,
            modifier = Modifier.padding(top = 2.dp, bottom = 14.dp),
        )

        if (connected == null) {
            Column(modifier = Modifier.fillMaxWidth().clip(CardShape).glass(CardShape).padding(16.dp)) {
                Text(
                    when (state) {
                        is VpnState.Connecting -> "Connecting..."
                        VpnState.Paused -> "Paused"
                        else -> "Not connected"
                    },
                    color = palette.text,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Connect to see live speed, session totals and latency.",
                    color = palette.muted,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            return@Column
        }

        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max)) {
                StatTile("DOWNLINK", Format.speed(traffic.downSpeed), Modifier.weight(1f).fillMaxHeight())
                StatTile("UPLINK", Format.speed(traffic.upSpeed), Modifier.weight(1f).fillMaxHeight())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max)) {
                StatTile(
                    "LATENCY",
                    if (connected.latencyMs > 0) "${connected.latencyMs} ms" else "Not measured",
                    Modifier.weight(1f).fillMaxHeight(),
                )
                StatTile("UPTIME", uptimeText(since, now), Modifier.weight(1f).fillMaxHeight())
            }

            Column(modifier = Modifier.fillMaxWidth().clip(CardShape).glass(CardShape).padding(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    LegendText("Download", palette.text)
                    LegendText("Upload", palette.glow)
                }
                Spacer(Modifier.height(10.dp))
                TrafficChart(history, palette.text, palette.glow, modifier = Modifier.fillMaxWidth().height(110.dp))
                Spacer(Modifier.height(6.dp))
                Text("Last 60 seconds", color = palette.muted, style = MaterialTheme.typography.bodySmall)
            }

            Column(
                modifier = Modifier.fillMaxWidth().clip(CardShape).glass(CardShape).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Label("THIS SESSION")
                DetailLine("Downloaded", Format.bytes(traffic.downTotal))
                DetailLine("Uploaded", Format.bytes(traffic.upTotal))
                DetailLine("Server", connected.profileName)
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
}

@Composable
private fun Label(text: String) {
    Text(
        text,
        color = LocalPalette.current.muted,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.2.sp,
    )
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    Column(modifier = modifier.clip(CardShape).glass(CardShape).padding(14.dp)) {
        Label(label)
        Spacer(Modifier.height(6.dp))
        Text(
            value,
            color = palette.text,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    val palette = LocalPalette.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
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
