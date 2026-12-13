package app.smartvpn.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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
import app.smartvpn.data.transports
import app.smartvpn.vpn.Format
import app.smartvpn.vpn.VpnState
import app.smartvpn.vpn.VpnStatus
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.max

private val Mono = FontFamily.Monospace

/** The home page: one frosted card over the moving light, with the aperture as the single main action. */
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
    val traffic by VpnStatus.traffic.collectAsStateWithLifecycle()
    val since by VpnStatus.connectedSince.collectAsStateWithLifecycle()
    val fallbackNote by VpnStatus.fallbackNote.collectAsStateWithLifecycle()
    val profiles by ProfileStore.profiles.collectAsStateWithLifecycle()
    val prefs by UserPrefs.state.collectAsStateWithLifecycle()

    val connectedState = state as? VpnState.Connected
    val connected = connectedState != null
    val connecting = state is VpnState.Connecting
    val active = connected || connecting
    val hasServers = profiles.isNotEmpty()
    val picked: Profile? = if (prefs.selectedId.isEmpty()) null else profiles.firstOrNull { it.id == prefs.selectedId }
    val inUse: Profile? = connectedState?.let { st -> profiles.firstOrNull { it.id == st.profileId } } ?: picked
    val serverName = connectedState?.profileName ?: picked?.name ?: "Smart Connect"

    // Without servers the main buttons lead to the Servers screen instead of failing to connect.
    val primaryAction = if (!hasServers && !active) onPickServer else onToggle

    val (headline, subtitle) = when (val st = state) {
        is VpnState.Connected -> "Connected" to "Traffic goes through $serverName"
        is VpnState.Connecting -> "Connecting" to "Negotiating tunnel..."
        is VpnState.Failed -> "Couldn't connect" to st.message
        VpnState.Paused -> "Paused" to "Tap to resume"
        VpnState.Disconnected -> if (hasServers) "Disconnected" to "Tap to connect" else "No server yet" to "Add a server to start"
    }
    val actionLabel = when (state) {
        is VpnState.Connected -> "Disconnect"
        is VpnState.Connecting -> "Cancel"
        is VpnState.Failed -> "Try again"
        VpnState.Paused -> "Resume"
        VpnState.Disconnected -> if (hasServers) "Connect" else "Add a server"
    }

    // The timer only ticks while a tunnel is really up.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(connected) {
        while (connected) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }

    val lit by animateFloatAsState(
        when (state) {
            is VpnState.Connected -> 1f
            is VpnState.Connecting -> 0.5f
            else -> 0f
        },
        tween(900),
        label = "lit",
    )

    Column(
        modifier = Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp),
    ) {
        Header(state = state, onProfile = onProfile)
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            val shape = RoundedCornerShape(32.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .clip(shape)
                    .glass(shape)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Session", color = palette.muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Text(
                        if (connected) uptimeText(since, now) else "00:00:00",
                        color = palette.muted,
                        fontSize = 12.sp,
                        fontFamily = Mono,
                    )
                }
                Spacer(Modifier.height(22.dp))
                Aperture(
                    lit = lit,
                    spinning = active,
                    description = "$headline. $subtitle",
                    onClick = primaryAction,
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    headline,
                    color = palette.text,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    subtitle,
                    color = palette.muted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!fallbackNote.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        fallbackNote.orEmpty(),
                        color = palette.warn,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(20.dp))
                ActionPill(label = actionLabel, strong = !active, onClick = primaryAction)
                Spacer(Modifier.height(12.dp))

                val latency = when {
                    connectedState != null && connectedState.latencyMs > 0 -> "${connectedState.latencyMs} ms"
                    inUse != null && (pings.ms[inUse.id] ?: -1) > 0 -> "${pings.ms[inUse.id]} ms"
                    else -> ""
                }
                OutlinedRow(onClick = onPickServer, description = "Server: $serverName. Tap to change.") {
                    val flag = ip?.takeIf { connected }?.let { flagEmoji(it.countryCode) }
                    if (flag != null) Text(flag, fontSize = 15.sp) else LineIcon(LineIcons.Globe, palette.muted, 16.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        serverName,
                        color = palette.text,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (latency.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                        Text(latency, color = palette.muted, fontSize = 12.sp, fontFamily = Mono)
                    }
                    Spacer(Modifier.width(8.dp))
                    LineIcon(LineIcons.ChevronRight, palette.muted, 14.dp)
                }
                Spacer(Modifier.height(10.dp))
                val protocolText = when {
                    inUse == null -> "No server yet"
                    inUse.isCisco -> "Cisco · Secure Client"
                    else -> inUse.protocol.uppercase() + " · " + inUse.transports().joinToString("/") { it.uppercase() }
                } + if (prefs.killSwitch) " · Kill switch" else ""
                OutlinedRow(onClick = onSettings, description = "Protocol: $protocolText. Tap to open settings.") {
                    LineIcon(LineIcons.Shield, palette.muted, 16.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        protocolText,
                        color = palette.text,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    LineIcon(LineIcons.ChevronRight, palette.muted, 14.dp)
                }

                Spacer(Modifier.height(16.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.12f)))
                Spacer(Modifier.height(12.dp))
                var ipVisible by remember { mutableStateOf(false) }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (connected) "↓ ${Format.speed(traffic.downSpeed)}  ↑ ${Format.speed(traffic.upSpeed)}" else "↓ —  ↑ —",
                        color = palette.muted,
                        fontSize = 11.5.sp,
                        fontFamily = Mono,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    val addr = ip?.ip.orEmpty()
                    Text(
                        when {
                            !connected || addr.isEmpty() -> "—"
                            ipVisible -> addr
                            else -> maskIp(addr)
                        },
                        color = palette.muted,
                        fontSize = 11.5.sp,
                        fontFamily = Mono,
                        maxLines = 1,
                    )
                    if (connected && addr.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .semantics { contentDescription = if (ipVisible) "Hide IP address" else "Show IP address" }
                                .clickable(role = Role.Button) { ipVisible = !ipVisible },
                            contentAlignment = Alignment.Center,
                        ) {
                            LineIcon(if (ipVisible) LineIcons.EyeOff else LineIcons.Eye, palette.muted, 15.dp)
                        }
                    }
                }
            }
        }
    }
}

/** "185.156.46.12" -> "185.156.46.•••"; IPv6 loses its last group. */
internal fun maskIp(ip: String): String = when {
    ':' in ip -> ip.substringBeforeLast(':') + ":•••"
    '.' in ip -> ip.substringBeforeLast('.') + ".•••"
    else -> ip
}

// ------------------------------------------------------------------ Pieces

/** The wordmark on the left; the connection status and the account button on the right. */
@Composable
private fun Header(state: VpnState, onProfile: () -> Unit) {
    val palette = LocalPalette.current
    val label = when (state) {
        is VpnState.Connected -> "Connected"
        is VpnState.Connecting -> "Connecting"
        is VpnState.Failed -> "Failed"
        VpnState.Paused -> "Paused"
        VpnState.Disconnected -> "Disconnected"
    }
    val dot = when (state) {
        is VpnState.Connected -> palette.ok
        is VpnState.Connecting, VpnState.Paused -> palette.warn
        is VpnState.Failed -> palette.danger
        VpnState.Disconnected -> palette.muted.copy(alpha = 0.7f)
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "ETERNAL",
            color = palette.text,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.9.sp,
            modifier = Modifier.weight(1f),
        )
        val pill = RoundedCornerShape(50)
        Row(
            modifier = Modifier.clip(pill).glassDock(pill).padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(7.dp))
            Text(label, color = palette.text.copy(alpha = 0.9f), fontSize = 11.5.sp, maxLines = 1)
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .glassDock(CircleShape)
                .semantics { contentDescription = "Account" }
                .clickable(role = Role.Button, onClick = onProfile),
            contentAlignment = Alignment.Center,
        ) {
            LineIcon(LineIcons.Account, palette.text.copy(alpha = 0.85f), 16.dp)
        }
    }
}

/**
 * The main control: a round glass aperture with a power mark. [lit] runs 0 (off), 0.5 (connecting), 1 (connected).
 * The thin ring around it turns only while a tunnel is being built or is up, so it costs nothing when idle.
 */
@Composable
private fun Aperture(lit: Float, spinning: Boolean, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(150.dp)
            .semantics { contentDescription = description }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // Soft cyan and orange light behind the glass, only when it is lit.
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            drawCircle(
                brush = Brush.radialGradient(
                    0f to Color(0x6638BDF8).copy(alpha = 0.40f * lit),
                    1f to Color.Transparent,
                    center = Offset(size.width * 0.38f, size.height * 0.42f),
                    radius = r * 0.95f,
                ),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    0f to Color(0xFFFB923C).copy(alpha = 0.34f * lit),
                    1f to Color.Transparent,
                    center = Offset(size.width * 0.64f, size.height * 0.62f),
                    radius = r * 0.95f,
                ),
            )
        }
        OrbitRing(spinning = spinning, lit = lit, modifier = Modifier.size(126.dp))
        Box(
            modifier = Modifier
                .size(112.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        0f to Color.White.copy(alpha = 0.035f + 0.125f * lit),
                        0.55f to Color.White.copy(alpha = 0.02f + 0.02f * lit),
                        1f to Color.White.copy(alpha = 0.015f + 0.005f * lit),
                        center = Offset(40f, 36f),
                        radius = 300f,
                    ),
                    CircleShape,
                )
                .glassRing(0.22f + 0.20f * lit),
            contentAlignment = Alignment.Center,
        ) {
            LineIcon(LineIcons.Power, Color.White.copy(alpha = 0.55f + 0.40f * lit), 36.dp, strokeWidth = 1.5f)
        }
    }
}

@Composable
private fun OrbitRing(spinning: Boolean, lit: Float, modifier: Modifier) {
    if (spinning) {
        val turn = rememberInfiniteTransition(label = "orbit")
        val angle by turn.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Restart),
            label = "angle",
        )
        OrbitCanvas(angle, 1f, modifier)
    } else {
        OrbitCanvas(0f, 0.35f + 0.65f * lit, modifier)
    }
}

@Composable
private fun OrbitCanvas(angle: Float, strength: Float, modifier: Modifier) {
    Canvas(modifier) {
        val stroke = 1.dp.toPx()
        val inset = stroke
        val d = size.minDimension - inset * 2
        rotate(angle) {
            drawCircle(Color.White.copy(alpha = 0.10f * strength), radius = d / 2f, style = Stroke(stroke))
            drawArc(
                color = Color.White.copy(alpha = 0.70f * strength),
                startAngle = -90f, sweepAngle = 66f, useCenter = false,
                topLeft = Offset(inset, inset), size = Size(d, d),
                style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round),
            )
            drawArc(
                color = Color(0xFF7DD3FC).copy(alpha = 0.70f * strength),
                startAngle = 90f, sweepAngle = 61f, useCenter = false,
                topLeft = Offset(inset, inset), size = Size(d, d),
                style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
private fun ActionPill(label: String, strong: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(shape)
            .actionPill(shape, strong)
            .semantics { contentDescription = label }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = palette.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun OutlinedRow(
    onClick: () -> Unit,
    description: String,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .outlinedPill(shape)
            .semantics { contentDescription = description }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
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

