package app.smartvpn.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.smartvpn.vpn.Format
import app.smartvpn.vpn.VpnState
import app.smartvpn.vpn.VpnStatus
import kotlinx.coroutines.delay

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

    Column(modifier = Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 16.dp)) {
        Text(
            "Stats",
            color = palette.text,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(top = 20.dp, bottom = 12.dp),
        )

        if (connected == null) {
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
            return@Column
        }

        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max)) {
                StatTile("Uptime", uptimeText(since, now), Modifier.weight(1f).fillMaxHeight())
                StatTile(
                    "Latency",
                    if (connected.latencyMs > 0) "${connected.latencyMs} ms" else "Not measured",
                    Modifier.weight(1f).fillMaxHeight(),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max)) {
                StatTile("Downloaded", Format.bytes(traffic.downTotal), Modifier.weight(1f).fillMaxHeight())
                StatTile("Uploaded", Format.bytes(traffic.upTotal), Modifier.weight(1f).fillMaxHeight())
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.highlight.copy(alpha = 0.12f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        LegendText("Download ${Format.speed(traffic.downSpeed)}", palette.highlight)
                        LegendText("Upload ${Format.speed(traffic.upSpeed)}", palette.glow)
                    }
                    Spacer(Modifier.height(10.dp))
                    TrafficChart(history, palette.highlight, palette.glow, modifier = Modifier.fillMaxWidth().height(110.dp))
                    Spacer(Modifier.height(6.dp))
                    Text("Last 60 seconds", color = palette.muted, style = MaterialTheme.typography.bodySmall)
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.highlight.copy(alpha = 0.12f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DetailLine("Server", connected.profileName)
                    ip?.let { d ->
                        val place = listOf(d.city, d.country).filter { it.isNotEmpty() }.joinToString(", ")
                        if (place.isNotEmpty()) DetailLine("Location", place)
                        DetailLine("IP address", d.ip)
                        if (d.isp.isNotEmpty()) DetailLine("Provider", d.isp)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.highlight.copy(alpha = 0.12f)),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(label, color = palette.muted, style = MaterialTheme.typography.labelSmall, letterSpacing = 0.8.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                value,
                color = palette.text,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    val palette = LocalPalette.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = palette.muted, style = MaterialTheme.typography.bodyMedium)
        Text(
            value,
            color = palette.text,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 16.dp),
        )
    }
}
