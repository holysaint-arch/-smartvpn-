package app.smartvpn.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.smartvpn.data.Profile
import app.smartvpn.data.ProfileStore
import app.smartvpn.data.UserPrefs
import app.smartvpn.data.isCisco
import app.smartvpn.vpn.VpnState
import app.smartvpn.vpn.VpnStatus
import java.util.Locale
import kotlin.math.max

private val Mono = FontFamily.Monospace
private val Hair = Color.White.copy(alpha = 0.12f)
private val Faint = Color(0xFF666666)

/**
 * The home page: a title bar, the living entity (the one big tap target), and three quiet rows underneath.
 * The entity reflects the real tunnel; it never shows "connected" before the tunnel is up.
 */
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

    val connectedState = state as? VpnState.Connected
    val connected = connectedState != null
    val active = connected || state is VpnState.Connecting
    val hasServers = profiles.isNotEmpty()
    val picked: Profile? = if (prefs.selectedId.isEmpty()) null else profiles.firstOrNull { it.id == prefs.selectedId }
    val inUse: Profile? = connectedState?.let { st -> profiles.firstOrNull { it.id == st.profileId } } ?: picked
    val serverName = connectedState?.profileName ?: picked?.name ?: "Smart Connect"

    // Without servers the entity opens Locations instead of failing to connect.
    val primaryAction = if (!hasServers && !active) onPickServer else onToggle

    val kind = when (state) {
        is VpnState.Connected -> EntityKind.CONNECTED
        is VpnState.Connecting -> EntityKind.CONNECTING
        is VpnState.Failed -> EntityKind.FAILED
        else -> EntityKind.OFF
    }
    val statusText = when (state) {
        is VpnState.Connected -> "CONNECTED"
        is VpnState.Connecting -> "CONNECTING"
        is VpnState.Failed -> "CONNECTION FAILED"
        VpnState.Paused -> "PAUSED"
        VpnState.Disconnected -> "DISCONNECTED"
    }
    val whisper = when (val st = state) {
        is VpnState.Connected -> "TOUCH ENTITY TO DISCONNECT"
        is VpnState.Connecting -> "ESTABLISHING TUNNEL"
        is VpnState.Failed -> st.message.uppercase()
        VpnState.Paused -> "TOUCH ENTITY TO RESUME"
        VpnState.Disconnected -> if (hasServers) "TOUCH ENTITY TO ESTABLISH TUNNEL" else "ADD A SERVER TO BEGIN"
    }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Header(statusText = statusText, state = state, onProfile = onProfile)
        Box(Modifier.fillMaxWidth().height(1.dp).background(Hair))

        LivingEntity(
            kind = kind,
            description = "$statusText. $whisper",
            onClick = primaryAction,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )

        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 12.dp, top = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                whisper,
                color = palette.muted,
                fontSize = 10.sp,
                letterSpacing = 2.4.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!fallbackNote.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    fallbackNote.orEmpty(),
                    color = palette.muted,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(10.dp))

            // One box for the IP and the latency, and nowhere else.
            val shape16 = RoundedCornerShape(16.dp)
            val latency = when {
                connectedState != null && connectedState.latencyMs > 0 -> "${connectedState.latencyMs} MS"
                inUse != null && (pings.ms[inUse.id] ?: -1) > 0 -> "${pings.ms[inUse.id]} MS"
                else -> "NOT MEASURED"
            }
            Row(
                modifier = Modifier.fillMaxWidth().clip(shape16).glass(shape16).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    SmallLabel("VPN IP")
                    Text(
                        if (connected) ip?.ip ?: "FINDING..." else "—",
                        color = palette.text,
                        fontSize = 11.sp,
                        fontFamily = Mono,
                        letterSpacing = 1.3.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(Modifier.padding(horizontal = 12.dp).width(1.dp).height(24.dp).background(Hair))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    SmallLabel(if (connected) "SESSION LATENCY" else "LAST MEASURED")
                    Text(
                        latency,
                        color = if (connected) palette.text else palette.muted,
                        fontSize = 11.sp,
                        fontFamily = Mono,
                        letterSpacing = 1.3.sp,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            val protocolText = when {
                inUse == null -> "AUTO"
                inUse.isCisco -> "CISCO"
                else -> inUse.protocol.uppercase()
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                QuickButton(
                    label = "PROTOCOL",
                    value = protocolText,
                    description = "Protocol: $protocolText. Tap to open settings.",
                    modifier = Modifier.weight(1f),
                    onClick = onSettings,
                )
                QuickButton(
                    label = "KILL SWITCH",
                    value = if (prefs.killSwitch) "ENABLED" else "DISABLED",
                    description = "Kill switch is ${if (prefs.killSwitch) "enabled" else "disabled"}. Tap to change.",
                    modifier = Modifier.weight(1f),
                    onClick = { UserPrefs.edit { it.copy(killSwitch = !it.killSwitch) } },
                )
            }
            Spacer(Modifier.height(8.dp))

            val sub = when {
                connectedState != null -> ip?.let { d -> listOf(d.country, d.city).filter { it.isNotEmpty() }.joinToString(" • ") }
                    ?.takeIf { it.isNotEmpty() } ?: protocolText
                picked != null -> protocolText
                else -> "FASTEST WORKING SERVER"
            }
            val badge = if (picked != null || connectedState != null) "PERSONAL" else "AUTO"
            val shape = RoundedCornerShape(16.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .glass(shape)
                    .semantics { contentDescription = "Server: $serverName. Tap to change." }
                    .clickable(role = Role.Button, onClick = onPickServer)
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(if (connected) palette.text else palette.muted))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        serverName.uppercase(),
                        color = palette.text,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        sub,
                        color = palette.muted,
                        fontSize = 9.sp,
                        letterSpacing = 1.6.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                val badgeShape = RoundedCornerShape(4.dp)
                Text(
                    badge,
                    color = palette.muted,
                    fontSize = 8.sp,
                    fontFamily = Mono,
                    letterSpacing = 1.3.sp,
                    modifier = Modifier.clip(badgeShape).outlinedPill(badgeShape).padding(horizontal = 6.dp, vertical = 2.dp),
                )
                Spacer(Modifier.width(8.dp))
                LineIcon(LineIcons.ChevronRight, palette.muted, 16.dp)
            }
        }
    }
}

// ------------------------------------------------------------------ Pieces

/** ETERNAL and the live status on the left; the profile button on the right. */
@Composable
private fun Header(statusText: String, state: VpnState, onProfile: () -> Unit) {
    val palette = LocalPalette.current
    val dot = when (state) {
        is VpnState.Connected -> palette.text
        is VpnState.Connecting -> palette.text.copy(alpha = 0.8f)
        is VpnState.Failed -> palette.muted
        VpnState.Paused -> palette.muted
        VpnState.Disconnected -> Faint
    }
    val label = when (state) {
        is VpnState.Connected, is VpnState.Connecting, is VpnState.Failed -> palette.text
        else -> palette.muted
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("ETERNAL", color = palette.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, letterSpacing = 4.2.sp)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(dot))
                Spacer(Modifier.width(8.dp))
                Text(statusText, color = label, fontSize = 10.sp, fontFamily = Mono, letterSpacing = 2.sp, maxLines = 1)
            }
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .glass(CircleShape)
                .semantics { contentDescription = "Profile" }
                .clickable(role = Role.Button, onClick = onProfile),
            contentAlignment = Alignment.Center,
        ) {
            LineIcon(LineIcons.Account, palette.text, 16.dp)
        }
    }
}

@Composable
private fun SmallLabel(text: String) {
    Text(text, color = Faint, fontSize = 9.sp, letterSpacing = 1.6.sp, maxLines = 1)
}

@Composable
private fun QuickButton(label: String, value: String, description: String, modifier: Modifier, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .glass(shape)
            .semantics { contentDescription = description }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = palette.muted, fontSize = 9.sp, letterSpacing = 1.4.sp, maxLines = 1)
        Spacer(Modifier.width(6.dp))
        Text(value, color = palette.text, fontSize = 9.5.sp, fontFamily = Mono, letterSpacing = 1.2.sp, maxLines = 1)
    }
}

/** "NL" -> the Dutch flag emoji. Returns null for anything that is not two A-Z letters. */
internal fun flagEmoji(code: String): String? {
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

