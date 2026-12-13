package app.smartvpn.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.border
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
    onSettings: () -> Unit,
) {
    val palette = LocalPalette.current
    val state by VpnStatus.state.collectAsStateWithLifecycle()
    val ip by VpnStatus.ip.collectAsStateWithLifecycle()
    val pings by VpnStatus.pings.collectAsStateWithLifecycle()
    val fallbackNote by VpnStatus.fallbackNote.collectAsStateWithLifecycle()
    val profiles by ProfileStore.profiles.collectAsStateWithLifecycle()
    val prefs by UserPrefs.state.collectAsStateWithLifecycle()

    val connected = state is VpnState.Connected
    val connecting = state is VpnState.Connecting
    val active = connected || connecting
    val hasServers = profiles.isNotEmpty()
    val picked: Profile? = if (prefs.selectedId.isEmpty()) null else profiles.firstOrNull { it.id == prefs.selectedId }
    val inUse: Profile? = (state as? VpnState.Connected)?.let { st -> profiles.firstOrNull { it.id == st.profileId } } ?: picked

    // Without servers the main buttons lead to the Servers screen instead of failing to connect.
    val primaryAction = if (!hasServers && !active) onPickServer else onToggle

    val (title, subtitle) = when (val st = state) {
        is VpnState.Connected -> "CONNECTED" to "Tap to disconnect"
        is VpnState.Connecting -> "CONNECTING" to "Tap to cancel"
        is VpnState.Failed -> "TRY AGAIN" to st.message
        VpnState.Paused -> "PAUSED" to "Tap to resume"
        VpnState.Disconnected -> if (hasServers) "CONNECT" to "Tap to connect" else "ADD A SERVER" to "Open Locations, then tap +"
    }

    val ringMode = when (state) {
        is VpnState.Connected -> RingMode.CONNECTED
        is VpnState.Connecting -> RingMode.CONNECTING
        VpnState.Paused -> RingMode.PAUSED
        else -> RingMode.OFF
    }

    Column(
        modifier = Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TopBar(onProfile = onProfile, onSettings = onSettings)
        Spacer(Modifier.height(14.dp))
        StatusCapsule(state)

        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().heightIn(min = 240.dp).padding(vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            SignalRing(
                mode = ringMode,
                palette = palette,
                description = "$title. $subtitle",
                onClick = primaryAction,
            )
        }

        PrimaryButton(title = title, subtitle = subtitle, mode = ringMode, failed = state is VpnState.Failed, onClick = primaryAction)
        if (!fallbackNote.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                fallbackNote.orEmpty(),
                color = palette.muted,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(12.dp))

        val connectedState = state as? VpnState.Connected
        val location = if (connectedState != null) {
            ip?.let { d -> listOf(d.city, d.country).filter { it.isNotEmpty() }.joinToString(", ") }
                ?.takeIf { it.isNotEmpty() } ?: "Finding location"
        } else {
            picked?.protocol?.uppercase() ?: "Fastest working server"
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
        ) {
            InfoCard(
                label = if (connected) "ACTIVE SERVER" else "SELECTED SERVER",
                flag = ip?.takeIf { connected }?.let { flagEmoji(it.countryCode) },
                value = connectedState?.profileName ?: picked?.name ?: "Smart Connect",
                detail = location,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = onPickServer,
            )
            InfoCard(
                label = "PROTOCOL",
                flag = null,
                value = inUse?.protocol?.uppercase() ?: "None yet",
                detail = when {
                    inUse == null -> "Add a server"
                    inUse.isCisco -> "Cisco Secure Client"
                    else -> inUse.transports().joinToString(" / ") { it.uppercase() } +
                        when {
                            connectedState != null && connectedState.latencyMs > 0 -> " · ${connectedState.latencyMs} ms"
                            (pings.ms[inUse.id] ?: -1) > 0 -> " · ${pings.ms[inUse.id]} ms"
                            else -> ""
                        }
                },
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = onSettings,
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}

// ------------------------------------------------------------------ Pieces

/** Profile on the left, the wordmark in the middle, settings on the right. */
@Composable
private fun TopBar(onProfile: () -> Unit, onSettings: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIconButton(LineIcons.Profile, "Profile", onProfile)
        Text(
            "ETERNAL",
            color = palette.text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 3.9.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        RoundIconButton(LineIcons.Gear, "Settings", onSettings)
    }
}

@Composable
private fun RoundIconButton(icon: List<IconStroke>, description: String, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .glass(CircleShape)
            .semantics { contentDescription = description }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        LineIcon(icon, tint = palette.text.copy(alpha = 0.85f), size = 18.dp)
    }
}

@Composable
private fun StatusCapsule(state: VpnState) {
    val palette = LocalPalette.current
    val text = when (state) {
        is VpnState.Connected -> "CONNECTED"
        is VpnState.Connecting -> "ESTABLISHING TUNNEL"
        is VpnState.Failed -> "CONNECTION FAILED"
        VpnState.Paused -> "PAUSED"
        VpnState.Disconnected -> "DISCONNECTED"
    }
    val dot = when (state) {
        is VpnState.Connected -> palette.ringMid
        is VpnState.Connecting -> palette.glow
        is VpnState.Failed -> palette.danger
        VpnState.Paused -> palette.warn
        VpnState.Disconnected -> palette.muted.copy(alpha = 0.6f)
    }
    val label = when (state) {
        is VpnState.Connected -> palette.text
        is VpnState.Connecting -> if (palette.isLight) palette.glow else palette.highlight
        else -> palette.muted
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .glass(RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(14.dp)) {
            drawCircle(
                brush = Brush.radialGradient(0f to dot.copy(alpha = 0.55f), 1f to Color.Transparent),
                radius = size.minDimension / 2f,
            )
            drawCircle(color = dot, radius = 3.dp.toPx())
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text,
            color = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.7.sp,
            maxLines = 1,
        )
    }
}

private class ButtonStyle(val fill: Brush, val border: Color, val title: Color, val hint: Color)

/** The one obvious action. Its words and colors follow the real connection state. */
@Composable
private fun PrimaryButton(title: String, subtitle: String, mode: RingMode, failed: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    val glow = palette.glow
    val bg = palette.background
    val style = when {
        mode == RingMode.CONNECTED -> ButtonStyle(
            Brush.linearGradient(listOf(mix(glow, Color.Black, 0.15f), mix(glow, palette.ringMid, 0.12f), mix(glow, palette.ringMid, 0.60f))),
            palette.highlight.copy(alpha = 0.22f),
            palette.onGlow,
            palette.onGlow.copy(alpha = 0.85f),
        )
        mode == RingMode.CONNECTING -> ButtonStyle(
            Brush.linearGradient(listOf(mix(glow, bg, 0.78f), mix(glow, bg, 0.45f), mix(glow, bg, 0.18f))),
            palette.highlight.copy(alpha = 0.16f),
            palette.text,
            palette.text.copy(alpha = 0.75f),
        )
        else -> ButtonStyle(
            Brush.linearGradient(listOf(palette.surfaceHigh.copy(alpha = 0.9f), palette.surface.copy(alpha = 0.95f))),
            if (failed) palette.danger.copy(alpha = 0.6f) else glow.copy(alpha = 0.40f),
            palette.text,
            palette.muted,
        )
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(style.fill, shape)
            .border(1.dp, style.border, shape)
            .semantics { contentDescription = "$title. $subtitle" }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            title,
            color = style.title,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            subtitle,
            color = style.hint,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun InfoCard(
    label: String,
    flag: String?,
    value: String,
    detail: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)?,
) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    val click = if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
    Column(
        modifier = modifier
            .heightIn(min = 82.dp)
            .clip(shape)
            .glass(shape)
            .then(click)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                color = palette.muted,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            if (onClick != null) LineIcon(LineIcons.ChevronRight, tint = palette.muted.copy(alpha = 0.8f), size = 14.dp, strokeWidth = 2f)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (flag != null) {
                Text(flag, fontSize = 14.sp)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                value,
                color = palette.text,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            detail,
            color = palette.muted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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

