package app.smartvpn.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.smartvpn.data.Profile
import app.smartvpn.data.ProfileStore
import app.smartvpn.data.UserPrefs
import app.smartvpn.data.isCisco
import app.smartvpn.data.transports
import app.smartvpn.vpn.IpDetails
import app.smartvpn.vpn.VpnState
import app.smartvpn.vpn.VpnStatus
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.max

/**
 * The page background: the theme's base color with a soft glow at the top and a faint one at the bottom.
 * [strength] 0 = almost flat (VPN off), 1 = fully lit.
 */
@Composable
fun AppBackground(strength: Float, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val s = strength.coerceIn(0f, 1f)
    Canvas(modifier = modifier.fillMaxSize().background(palette.background)) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.radialGradient(
                0f to palette.backgroundGlow.copy(alpha = 0.25f + 0.65f * s),
                1f to Color.Transparent,
                center = Offset(w / 2f, 0f),
                radius = w * 1.15f,
            ),
        )
        drawRect(
            brush = Brush.radialGradient(
                0f to palette.backgroundGlow.copy(alpha = 0.10f + 0.20f * s),
                1f to Color.Transparent,
                center = Offset(w / 2f, h),
                radius = w * 0.9f,
            ),
        )
    }
}

@Composable
fun HomeScreen(
    onToggle: () -> Unit,
    onProfile: () -> Unit,
    onPickServer: () -> Unit,
) {
    val palette = LocalPalette.current
    val state by VpnStatus.state.collectAsStateWithLifecycle()
    val ip by VpnStatus.ip.collectAsStateWithLifecycle()
    val pings by VpnStatus.pings.collectAsStateWithLifecycle()
    val since by VpnStatus.connectedSince.collectAsStateWithLifecycle()
    val fallbackNote by VpnStatus.fallbackNote.collectAsStateWithLifecycle()
    val profiles by ProfileStore.profiles.collectAsStateWithLifecycle()
    val prefs by UserPrefs.state.collectAsStateWithLifecycle()

    val connected = state is VpnState.Connected
    val connecting = state is VpnState.Connecting
    val active = connected || connecting
    val hasServers = profiles.isNotEmpty()
    val picked: Profile? = if (prefs.selectedId.isEmpty()) null else profiles.firstOrNull { it.id == prefs.selectedId }
    val inUse: Profile? = (state as? VpnState.Connected)?.let { st -> profiles.firstOrNull { it.id == st.profileId } } ?: picked

    // Clock for the uptime line; it ticks only while connected.
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(connected) {
        while (connected) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }

    // Without servers the main buttons lead to the Servers screen instead of failing to connect.
    val primaryAction = if (!hasServers && !active) onPickServer else onToggle

    val (title, subtitle) = when (val st = state) {
        is VpnState.Connected -> "CONNECTED" to "Tap to disconnect"
        is VpnState.Connecting -> "CONNECTING" to "Tap to cancel"
        is VpnState.Failed -> "TRY AGAIN" to st.message
        VpnState.Paused -> "PAUSED" to "Tap to resume"
        VpnState.Disconnected -> if (hasServers) "CONNECT" to "Tap to connect" else "ADD A SERVER" to "Open Locations, then tap +"
    }

    val orbLevel = when {
        connected -> 1f
        connecting -> 0.6f
        state is VpnState.Paused -> 0.25f
        else -> 0.1f
    }

    Column(
        modifier = Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TopBar(initial = prefs.email.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "U", onProfile = onProfile)
        Spacer(Modifier.height(12.dp))
        StatusPill(state)

        BoxWithConstraints(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val side = minOf(minOf(maxWidth, maxHeight), 320.dp)
            EternalOrb(
                level = orbLevel,
                animate = active || state is VpnState.Paused,
                palette = palette,
                description = "$title. $subtitle",
                onClick = primaryAction,
                orbSize = side,
            )
        }

        PrimaryButton(title = title, subtitle = subtitle, onClick = primaryAction)
        if (!fallbackNote.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                fallbackNote.orEmpty(),
                color = palette.glowSecondary,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(16.dp))

        val connectedState = state as? VpnState.Connected
        val location = if (connectedState != null) {
            ip?.let { d -> listOf(d.city, d.country).filter { it.isNotEmpty() }.joinToString(", ") }
                ?.takeIf { it.isNotEmpty() } ?: "Finding location"
        } else {
            picked?.protocol?.uppercase() ?: "Fastest working server"
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
        ) {
            InfoCard(
                label = if (connected) "ACTIVE SERVER" else "SELECTED SERVER",
                trailing = ip?.takeIf { connected }?.let { flagEmoji(it.countryCode) },
                value = connectedState?.profileName ?: picked?.name ?: "Smart Connect",
                detail = location,
                footer = if (connected) "Uptime ${uptimeText(since, now)}" else "Tap to change",
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = onPickServer,
            )
            InfoCard(
                label = "PROTOCOL",
                trailing = null,
                value = inUse?.protocol?.uppercase() ?: "None yet",
                detail = when {
                    inUse == null -> "Add a server"
                    inUse.isCisco -> "Cisco Secure Client"
                    else -> inUse.transports().joinToString(" / ") { it.uppercase() }
                },
                footer = when {
                    connectedState != null && connectedState.latencyMs > 0 -> "Latency ${connectedState.latencyMs} ms"
                    inUse != null && (pings.ms[inUse.id] ?: -1) > 0 -> "Ping ${pings.ms[inUse.id]} ms"
                    else -> "Not connected"
                },
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = null,
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}

// ------------------------------------------------------------------ Pieces

/** Profile avatar on the left, the wordmark in the middle. Settings live in the tab bar below. */
@Composable
private fun TopBar(initial: String, onProfile: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(palette.glow)
                .semantics { contentDescription = "Profile" }
                .clickable(role = Role.Button, onClick = onProfile),
            contentAlignment = Alignment.Center,
        ) {
            Text(initial, color = palette.onGlow, style = MaterialTheme.typography.titleMedium)
        }
        Text(
            "ETERNAL",
            color = palette.highlight,
            style = MaterialTheme.typography.titleLarge,
            letterSpacing = 4.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(48.dp))
    }
}

@Composable
private fun StatusPill(state: VpnState) {
    val palette = LocalPalette.current
    val text = when (state) {
        is VpnState.Connected -> "ETERNAL CONNECTION \u2022 ACTIVE"
        is VpnState.Connecting -> "ETERNAL CONNECTION \u2022 CONNECTING"
        is VpnState.Failed -> "ETERNAL CONNECTION \u2022 FAILED"
        VpnState.Paused -> "ETERNAL CONNECTION \u2022 PAUSED"
        VpnState.Disconnected -> "ETERNAL CONNECTION \u2022 OFF"
    }
    val dot = when (state) {
        is VpnState.Connected -> StatusGreen
        is VpnState.Connecting -> StatusAmber
        is VpnState.Failed -> MaterialTheme.colorScheme.error
        VpnState.Paused -> StatusAmber
        VpnState.Disconnected -> palette.muted
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.highlight.copy(alpha = 0.18f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(8.dp))
            Text(
                text,
                color = palette.text,
                style = MaterialTheme.typography.labelMedium,
                letterSpacing = 0.8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The one obvious action. Its words follow the real connection state. */
@Composable
private fun PrimaryButton(title: String, subtitle: String, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Surface(
        shape = RoundedCornerShape(50),
        color = palette.glow,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .semantics { contentDescription = "$title. $subtitle" }
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                title,
                color = palette.onGlow,
                style = MaterialTheme.typography.titleMedium,
                letterSpacing = 1.sp,
                maxLines = 1,
            )
            Text(
                subtitle,
                color = palette.onGlow.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun InfoCard(
    label: String,
    trailing: String?,
    value: String,
    detail: String,
    footer: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)?,
) {
    val palette = LocalPalette.current
    val click = if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.highlight.copy(alpha = 0.12f)),
        modifier = modifier.heightIn(min = 132.dp).then(click),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label,
                    color = palette.muted,
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                if (trailing != null) Text(trailing, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                value,
                color = palette.text,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                detail,
                color = palette.muted,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            Spacer(Modifier.weight(1f))
            Box(Modifier.fillMaxWidth().height(1.dp).background(palette.highlight.copy(alpha = 0.12f)))
            Spacer(Modifier.height(8.dp))
            Text(
                footer,
                color = palette.muted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** "NL" -> the Dutch flag emoji. Returns null for anything that is not two A-Z letters. */
private fun flagEmoji(code: String): String? {
    val up = code.uppercase(Locale.US)
    if (up.length != 2 || up.any { it !in 'A'..'Z' }) return null
    return String(Character.toChars(0x1F1E6 + (up[0] - 'A'))) + String(Character.toChars(0x1F1E6 + (up[1] - 'A')))
}

internal fun uptimeText(sinceMs: Long, nowMs: Long): String {
    if (sinceMs <= 0L) return "00:00:00"
    val s = ((nowMs - sinceMs) / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
}

@Composable
internal fun LegendText(text: String, dot: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.size(8.dp))
        Text(text, color = LocalPalette.current.text, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Two smooth lines: download (highlight, glow fill) and upload (glow). */
@Composable
internal fun TrafficChart(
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

