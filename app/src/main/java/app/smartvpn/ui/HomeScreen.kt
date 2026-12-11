package app.smartvpn.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.smartvpn.data.Profile
import app.smartvpn.data.ProfileStore
import app.smartvpn.data.UserPrefs
import app.smartvpn.data.isCisco
import app.smartvpn.data.isOpenVpn
import app.smartvpn.vpn.Format
import app.smartvpn.vpn.IpDetails
import app.smartvpn.vpn.Traffic
import app.smartvpn.vpn.VpnState
import app.smartvpn.vpn.VpnStatus
import kotlin.math.max

/**
 * The page background: the theme's base color with a soft glow at the top and a faint one at the bottom.
 * [strength] 0 = almost flat (VPN off), 1 = fully lit.
 */
@Composable
fun AppBackground(strength: Float, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    // Dark fintech atmosphere: restrained theme-coloured light, never a full-screen colour wash.
    val s = strength.coerceIn(0f, 1f)
    Canvas(modifier = modifier.fillMaxSize().background(palette.background)) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.radialGradient(
                0f to palette.backgroundGlow.copy(alpha = 0.16f + 0.18f * s),
                0.52f to palette.backgroundGlow.copy(alpha = 0.07f + 0.06f * s),
                1f to Color.Transparent,
                center = Offset(w * 0.50f, h * 0.43f),
                radius = w * 1.12f,
            ),
        )
        drawRect(
            brush = Brush.radialGradient(
                0f to palette.glow.copy(alpha = 0.055f + 0.075f * s),
                1f to Color.Transparent,
                center = Offset(w * 0.50f, h * 0.96f),
                radius = w * 0.82f,
            ),
        )
    }
}

@Composable
fun HomeScreen(
    onToggle: () -> Unit,
    onSettings: () -> Unit,
    onProfile: () -> Unit,
    onPickServer: () -> Unit,
) {
    val palette = LocalPalette.current
    val state by VpnStatus.state.collectAsStateWithLifecycle()
    val traffic by VpnStatus.traffic.collectAsStateWithLifecycle()
    val ip by VpnStatus.ip.collectAsStateWithLifecycle()
    val pings by VpnStatus.pings.collectAsStateWithLifecycle()
    val fallbackNote by VpnStatus.fallbackNote.collectAsStateWithLifecycle()
    val profiles by ProfileStore.profiles.collectAsStateWithLifecycle()
    val prefs by UserPrefs.state.collectAsStateWithLifecycle()

    val connected = state is VpnState.Connected
    val connecting = state is VpnState.Connecting
    val active = connected || connecting
    val enabled = profiles.isNotEmpty() || active
    val picked: Profile? = if (prefs.selectedId.isEmpty()) null else profiles.firstOrNull { it.id == prefs.selectedId }

    val glow by animateFloatAsState(
        if (connected) 1f else if (connecting) 0.65f else 0.30f,
        tween(1400, easing = FastOutSlowInEasing),
        label = "glow",
    )

    // Speed history for the chart (last 60 seconds).
    val history = remember { mutableStateListOf<Pair<Long, Long>>() }
    LaunchedEffect(traffic) {
        if (connected) {
            history.add(traffic.downSpeed to traffic.upSpeed)
            while (history.size > 60) history.removeAt(0)
        }
    }
    LaunchedEffect(connected) { if (!connected) history.clear() }

    Box(modifier = Modifier.fillMaxSize()) {
        AppBackground(strength = glow)

        Column(
            modifier = Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(8.dp))
            BrandBar(onSettings = onSettings, onProfile = onProfile)
            Spacer(Modifier.height(22.dp))
            StatusPill(state)
            Spacer(Modifier.weight(1f))

            // Opens only once the tunnel is up; while connecting the lid just pulses.
            GazeEye(
                openness = if (connected) 1f else 0f,
                connecting = connecting,
                palette = palette,
                enabled = enabled,
                onClick = onToggle,
            )
            Spacer(Modifier.height(8.dp))
            LocationBlock(state, ip, hasServers = profiles.isNotEmpty())

            Spacer(Modifier.height(18.dp))
            SelectedConfigCard(
                picked = picked,
                pings = pings.ms,
                hasServers = profiles.isNotEmpty(),
                onClick = onPickServer,
            )
            if (profiles.isNotEmpty() && !fallbackNote.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    fallbackNote.orEmpty(),
                    color = palette.glowSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(16.dp))

            AnimatedVisibility(
                visible = connected,
                enter = fadeIn(tween(600)) + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                TrafficPanel(traffic, history)
            }

            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(18.dp))
        }
    }
}

// ------------------------------------------------------------------ Pieces

@Composable
private fun StatusPill(state: VpnState) {
    val palette = LocalPalette.current
    val text = when (state) {
        is VpnState.Connected -> "Connected"
        is VpnState.Connecting -> state.step
        is VpnState.Failed -> state.message
        VpnState.Paused -> "Paused"
        VpnState.Disconnected -> "Not connected"
    }
    val dot = when (state) {
        is VpnState.Connected -> StatusGreen
        is VpnState.Connecting -> StatusAmber
        is VpnState.Failed -> MaterialTheme.colorScheme.error
        VpnState.Paused -> StatusAmber
        VpnState.Disconnected -> palette.muted
    }
    Surface(shape = RoundedCornerShape(50), color = palette.surface) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.size(8.dp))
            Text(
                text,
                color = palette.text,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 260.dp),
            )
        }
    }
}

@Composable
private fun LocationBlock(state: VpnState, ip: IpDetails?, hasServers: Boolean) {
    val palette = LocalPalette.current
    val line1: String
    val line2: String
    when {
        state is VpnState.Connected && ip != null -> {
            line1 = listOf(ip.country, ip.city).filter { it.isNotEmpty() }.joinToString(", ")
            line2 = ip.ip
        }
        state is VpnState.Connected -> {
            line1 = "Finding your location"
            line2 = state.profileName
        }
        state is VpnState.Connecting -> {
            line1 = "Please wait"
            line2 = ""
        }
        state is VpnState.Failed -> {
            line1 = "Could not connect"
            line2 = "Tap the eye to try again"
        }
        state is VpnState.Paused -> {
            line1 = "Paused"
            line2 = "Tap the eye to resume"
        }
        hasServers -> {
            line1 = "Tap the eye to connect"
            line2 = ""
        }
        else -> {
            line1 = "Add a server to get started"
            line2 = "Tap the server card below to import a configuration"
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            line1,
            color = palette.text,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
        if (line2.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                line2,
                color = palette.muted,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

/** The user's pick (or Smart Connect). Tapping it opens the plans page. */
@Composable
private fun SelectedConfigCard(
    picked: Profile?,
    pings: Map<String, Int>,
    hasServers: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalPalette.current
    val title = when {
        !hasServers -> "Add a server"
        picked == null -> "Smart Connect"
        else -> picked.name
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.surface,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .semantics { contentDescription = "Selected config: $title. Opens the server list." }
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    color = palette.text,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!hasServers) {
                    Text(
                        "Import a config, scan a QR code or paste a link",
                        color = palette.muted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else if (picked == null) {
                    Text(
                        "Picks the fastest working config",
                        color = palette.muted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            picked.protocol.uppercase(),
                            color = palette.muted,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (!picked.isCisco) {
                            PingBadge(pings[picked.id])
                        }
                    }
                    if (picked.isCisco) {
                        Text(
                            "Opens Cisco Secure Client",
                            color = palette.muted,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            Icon(
                Icons.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.muted,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun TrafficPanel(traffic: Traffic, history: List<Pair<Long, Long>>) {
    val palette = LocalPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            LegendText("Download ${Format.speed(traffic.downSpeed)}", palette.highlight)
            LegendText("Upload ${Format.speed(traffic.upSpeed)}", palette.glow)
        }
        Spacer(Modifier.height(8.dp))
        TrafficChart(history, palette.highlight, palette.glow, modifier = Modifier.fillMaxWidth().height(80.dp))
        Spacer(Modifier.height(8.dp))
        Text(
            "Total: ${Format.bytes(traffic.downTotal)} down, ${Format.bytes(traffic.upTotal)} up",
            color = palette.muted,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LegendText(text: String, dot: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.size(8.dp))
        Text(text, color = LocalPalette.current.text, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Two smooth lines: download (highlight, glow fill) and upload (glow). */
@Composable
private fun TrafficChart(
    history: List<Pair<Long, Long>>,
    downColor: Color,
    upColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val n = 60
        if (history.size < 2) return@Canvas
        val peak = max(1f, history.maxOf { max(it.first, it.second) }.toFloat()) * 1.15f
        val w = size.width
        val h = size.height

        fun line(values: List<Float>): Path {
            val path = Path()
            val offset = n - values.size
            values.forEachIndexed { i, v ->
                val x = w * (i + offset) / (n - 1)
                val y = h - (v / peak) * h * 0.92f - 2f
                if (i == 0) {
                    path.moveTo(x, y)
                } else {
                    val px = w * (i - 1 + offset) / (n - 1)
                    val py = h - (values[i - 1] / peak) * h * 0.92f - 2f
                    val mid = (px + x) / 2f
                    path.cubicTo(mid, py, mid, y, x, y)
                }
            }
            return path
        }

        val down = line(history.map { it.first.toFloat() })
        val up = line(history.map { it.second.toFloat() })

        // soft fill under the download line
        val fill = Path().apply {
            addPath(down)
            val firstX = w * (n - history.size) / (n - 1)
            lineTo(w, h)
            lineTo(firstX, h)
            close()
        }
        drawPath(
            fill,
            brush = Brush.verticalGradient(
                0f to upColor.copy(alpha = 0.35f),
                1f to upColor.copy(alpha = 0.02f),
            ),
        )
        drawPath(up, color = upColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
        drawPath(down, color = downColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun BrandBar(onSettings: () -> Unit, onProfile: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "ETERNAL",
                color = palette.text,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.4.sp,
            )
            Text(
                "PRIVATE CONNECTION",
                color = palette.muted,
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 1.8.sp,
            )
        }
        IconButton(onClick = onSettings, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = palette.muted, modifier = Modifier.size(22.dp))
        }
        IconButton(onClick = onProfile, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Filled.Person, contentDescription = "Profile", tint = palette.muted, modifier = Modifier.size(22.dp))
        }
    }
}
