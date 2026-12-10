package app.smartvpn.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.smartvpn.data.ProfileStore
import app.smartvpn.vpn.Format
import app.smartvpn.vpn.IpDetails
import app.smartvpn.vpn.Traffic
import app.smartvpn.vpn.VpnState
import app.smartvpn.vpn.VpnStatus
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private val Ember = Color(0xFFFF6A00)
private val EmberLight = Color(0xFFFFB066)
private val Gold = Color(0xFFD9B46A)

/** The ember-orange glow that fills the screen. [strength] 0 = almost dark (VPN off), 1 = fully lit. */
@Composable
fun AppBackground(strength: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        fun mix(c: Color) = lerp(Color.Black, c, strength.coerceIn(0f, 1f))
        drawRect(
            brush = Brush.verticalGradient(
                0.00f to mix(Color(0xFFF2620C)),
                0.12f to mix(Color(0xFFD9480F)),
                0.28f to mix(Color(0xFF7A1D06)),
                0.48f to Color.Black,
                0.74f to mix(Color(0xFF2A0803)),
                1.00f to mix(Color(0xFFD43A06)),
            ),
        )
    }
}

@Composable
fun HomeScreen(
    onToggle: () -> Unit,
    onSettings: () -> Unit,
    onServers: () -> Unit,
) {
    val state by VpnStatus.state.collectAsStateWithLifecycle()
    val traffic by VpnStatus.traffic.collectAsStateWithLifecycle()
    val ip by VpnStatus.ip.collectAsStateWithLifecycle()
    val profiles by ProfileStore.profiles.collectAsStateWithLifecycle()

    val connected = state is VpnState.Connected
    val connecting = state is VpnState.Connecting
    val active = connected || connecting
    val enabled = profiles.isNotEmpty() || active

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
            modifier = Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(14.dp))
            StatusPill(state)
            Spacer(Modifier.weight(1f))

            Orb(
                glow = glow,
                connecting = connecting,
                modifier = Modifier
                    .size(270.dp)
                    .clickable(
                        enabled = enabled,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onToggle,
                    ),
            )
            Spacer(Modifier.height(10.dp))
            LocationBlock(state, ip, hasServers = profiles.isNotEmpty())
            Spacer(Modifier.height(18.dp))

            AnimatedVisibility(
                visible = connected,
                enter = fadeIn(tween(600)) + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                TrafficPanel(traffic, history)
            }

            Spacer(Modifier.weight(1f))
            BottomBar(
                state = state,
                glow = glow,
                enabled = enabled,
                onToggle = onToggle,
                onSettings = onSettings,
                onServers = onServers,
            )
            Spacer(Modifier.height(18.dp))
        }
    }
}

// ------------------------------------------------------------------ Pieces

@Composable
private fun StatusPill(state: VpnState) {
    val text = when (state) {
        is VpnState.Connected -> "CONNECTED"
        is VpnState.Connecting -> state.step.uppercase()
        is VpnState.Failed -> state.message.uppercase()
        VpnState.Disconnected -> "NOT CONNECTED"
    }
    Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.14f)) {
        Text(
            text,
            color = Color.White,
            fontSize = 12.sp,
            letterSpacing = 1.6.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 11.dp),
        )
    }
}

/** The glowing sphere: dark ember when off, bright and breathing when connected. */
@Composable
private fun Orb(glow: Float, connecting: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "orb")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(16_000, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
    )
    Canvas(modifier = modifier) {
        val c = center
        val scale = if (connecting) 1f + 0.035f * pulse else 1f + 0.012f * pulse * glow
        val r = size.minDimension * 0.36f * scale
        fun shade(color: Color) = lerp(Color(0xFF120402), color, glow.coerceIn(0f, 1f))

        // outer halo
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Ember.copy(alpha = 0.55f * glow),
                0.55f to Color(0xFFB83A06).copy(alpha = 0.22f * glow),
                1.0f to Color.Transparent,
                center = c,
                radius = r * 2.1f,
            ),
            radius = r * 2.1f,
            center = c,
        )

        // sphere body, lit from the top left
        val body = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r)) }
        clipPath(body) {
            drawCircle(
                brush = Brush.radialGradient(
                    0.00f to shade(Color(0xFFFFF0C2)),
                    0.22f to shade(Color(0xFFFFB347)),
                    0.50f to shade(Color(0xFFF2610C)),
                    0.80f to shade(Color(0xFF8E2205)),
                    1.00f to shade(Color(0xFF260802)),
                    center = Offset(c.x - r * 0.38f, c.y - r * 0.40f),
                    radius = r * 1.7f,
                ),
                radius = r,
                center = c,
            )
            // slow swirling soft patches (dark and bright)
            for (i in 0 until 4) {
                val a = phase * (if (i % 2 == 0) 1f else -0.8f) + i * 1.7f
                val bc = Offset(c.x + r * 0.52f * cos(a), c.y + r * 0.46f * sin(a * 0.9f + i))
                val dark = i % 2 == 0
                val col = if (dark) Color(0xFF1F0602).copy(alpha = 0.60f) else EmberLight.copy(alpha = 0.40f * glow + 0.05f)
                drawCircle(
                    brush = Brush.radialGradient(0f to col, 1f to Color.Transparent, center = bc, radius = r * 0.62f),
                    radius = r * 0.62f,
                    center = bc,
                )
            }
        }
        // thin rim light
        drawCircle(
            color = EmberLight.copy(alpha = 0.35f * glow),
            radius = r,
            center = c,
            style = Stroke(width = 1.5.dp.toPx()),
        )
    }
}

@Composable
private fun LocationBlock(state: VpnState, ip: IpDetails?, hasServers: Boolean) {
    val line1: String
    val line2: String
    when {
        state is VpnState.Connected && ip != null -> {
            line1 = listOf(ip.country, ip.city).filter { it.isNotEmpty() }.joinToString(", ").uppercase()
            line2 = ip.ip
        }
        state is VpnState.Connected -> {
            line1 = "LOCATING..."
            line2 = state.profileName
        }
        state is VpnState.Connecting -> {
            line1 = "PLEASE WAIT"
            line2 = ""
        }
        state is VpnState.Failed -> {
            line1 = "COULD NOT CONNECT"
            line2 = "Tap the button to try again"
        }
        hasServers -> {
            line1 = "TAP TO CONNECT"
            line2 = "Smart Connect picks the fastest server"
        }
        else -> {
            line1 = "ADD A SERVER TO START"
            line2 = "Open the list at the bottom right"
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            line1,
            color = Color.White,
            fontSize = 14.sp,
            letterSpacing = 1.4.sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
        if (line2.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                line2,
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 13.sp,
                letterSpacing = 0.6.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun TrafficPanel(traffic: Traffic, history: List<Pair<Long, Long>>) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("↓ ${Format.speed(traffic.downSpeed)}", color = Color.White, fontSize = 13.sp)
            Text("↑ ${Format.speed(traffic.upSpeed)}", color = Ember, fontSize = 13.sp)
        }
        Spacer(Modifier.height(6.dp))
        TrafficChart(history, modifier = Modifier.fillMaxWidth().height(92.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            "Total   ↓ ${Format.bytes(traffic.downTotal)}    ↑ ${Format.bytes(traffic.upTotal)}",
            color = Color.White.copy(alpha = 0.5f),
            fontSize = 11.sp,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
    }
}

/** Two smooth lines: download (white, gold fill) and upload (orange). */
@Composable
private fun TrafficChart(history: List<Pair<Long, Long>>, modifier: Modifier = Modifier) {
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

        // gold fill under the download line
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
                0f to Gold.copy(alpha = 0.65f),
                1f to Gold.copy(alpha = 0.02f),
            ),
        )
        drawPath(up, color = Ember, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
        drawPath(down, color = Color.White, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun BottomBar(
    state: VpnState,
    glow: Float,
    enabled: Boolean,
    onToggle: () -> Unit,
    onSettings: () -> Unit,
    onServers: () -> Unit,
) {
    val connecting = state is VpnState.Connecting
    val spin = rememberInfiniteTransition(label = "spin")
    val angle by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "angle",
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onSettings, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(26.dp))
        }

        Box(
            modifier = Modifier
                .size(112.dp)
                .clickable(
                    enabled = enabled,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onToggle,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = center
                val outer = size.minDimension / 2
                drawCircle(color = Color.Black.copy(alpha = 0.55f), radius = outer, center = c)
                drawCircle(color = Color.White.copy(alpha = 0.10f), radius = outer, center = c, style = Stroke(1.5.dp.toPx()))
                val inner = outer * 0.70f
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to Color(0xFFFFA24D),
                        0.6f to Ember,
                        1f to Color(0xFFC2410C),
                        center = Offset(c.x - inner * 0.3f, c.y - inner * 0.4f),
                        radius = inner * 1.5f,
                    ),
                    radius = inner,
                    center = c,
                )
                if (connecting) {
                    rotate(angle, pivot = c) {
                        drawArc(
                            color = Color.White.copy(alpha = 0.85f),
                            startAngle = 0f,
                            sweepAngle = 80f,
                            useCenter = false,
                            topLeft = Offset(c.x - outer * 0.86f, c.y - outer * 0.86f),
                            size = androidx.compose.ui.geometry.Size(outer * 1.72f, outer * 1.72f),
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                }
                // power symbol
                val ir = inner * 0.36f
                val sw = 4.dp.toPx()
                drawArc(
                    color = Color.White,
                    startAngle = -55f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = Offset(c.x - ir, c.y - ir),
                    size = androidx.compose.ui.geometry.Size(ir * 2, ir * 2),
                    style = Stroke(width = sw, cap = StrokeCap.Round),
                )
                drawLine(
                    color = Color.White,
                    start = Offset(c.x, c.y - ir * 1.2f),
                    end = Offset(c.x, c.y - ir * 0.1f),
                    strokeWidth = sw,
                    cap = StrokeCap.Round,
                )
            }
        }

        IconButton(onClick = onServers, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Filled.List, contentDescription = "Servers", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(26.dp))
        }
    }
}
