package app.smartvpn.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** What the ring shows. It always follows the real tunnel state. */
enum class RingMode { OFF, CONNECTING, CONNECTED, PAUSED }

/**
 * The hero of the Signal design: thin, incomplete concentric arcs with bright travelling heads.
 * A direct port of the neon ring in the supplied HTML, with the colors taken from the active theme
 * (tail -> body -> middle -> tip: [Palette.orbDeep], [Palette.orbEnergy], [Palette.ringMid], [Palette.orbGlint]).
 *
 * Battery: the ring redraws at about 30 frames per second while connecting or connected, and about 10 while off
 * or paused, and not at all while the app is in the background (the frame clock stops there).
 */
@Composable
fun SignalRing(
    mode: RingMode,
    palette: Palette,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var time by remember { mutableFloatStateOf(0f) }
    var energy by remember { mutableFloatStateOf(if (mode == RingMode.CONNECTED) 1f else 0.22f) }
    val currentMode by rememberUpdatedState(mode)

    LaunchedEffect(Unit) {
        var last = androidx.compose.runtime.withFrameNanos { it }
        while (true) {
            // Sleep between frames instead of waking up at 60 fps just to skip them.
            val m = currentMode
            delay(if (m == RingMode.CONNECTED || m == RingMode.CONNECTING) 25L else 90L)
            val now = androidx.compose.runtime.withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
            last = now
            val target = when (currentMode) {
                RingMode.CONNECTED -> 1.0f
                RingMode.CONNECTING -> 1.35f
                RingMode.PAUSED -> 0.30f
                RingMode.OFF -> 0.22f
            }
            val speed = when (currentMode) {
                RingMode.CONNECTING -> 2.4f
                RingMode.CONNECTED -> 1.0f
                else -> 0.25f
            }
            // The HTML eases 4.5% per frame at 60 fps and advances 0.016 per frame; both are kept per second here.
            energy += (target - energy) * (1f - 0.955f.pow(dt * 60f))
            time = (time + dt * 0.96f * speed) % 3600f
        }
    }

    val colors = remember(palette) { RingColors(palette) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = description }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRing(time, energy, mode, colors, palette)
        }
    }
}

private class RingColors(p: Palette) {
    val tail = p.orbDeep
    val body = p.orbEnergy
    val mid = p.ringMid
    /** On a pale page a pink-white tip would vanish, so light mode ends the arc in the text color. */
    val tip = if (p.isLight) p.text else p.orbGlint

    /** The color at position t (0 = tail, 1 = head), the same stops as the HTML: 0, 0.55, 0.88, 1. */
    val ramp: Array<Color> = Array(STEPS) { i ->
        val t = (i + 1f) / STEPS
        when {
            t < 0.55f -> lerp(tail, body, t / 0.55f)
            t < 0.88f -> lerp(body, mid, (t - 0.55f) / 0.33f)
            else -> lerp(mid, tip, (t - 0.88f) / 0.12f)
        }
    }
}

private const val STEPS = 46

private class Arc(
    val radiusFactor: Float,
    val startAngle: Float,
    val sweep: Float,
    val speed: Float,
    val width: Float,
    val luminance: Float,
    val hotHead: Boolean,
    val wobbleFreq: Float,
    val wobbleAmp: Float,
)

/** The six arcs of the design: uneven lengths, intentional gaps, different speeds. */
private val ARCS = listOf(
    Arc(0.96f, -2.35f, 2.35f, 0.62f, 2.1f, 1.0f, true, 1.3f, 0.14f),
    Arc(0.915f, -2.1f, 1.85f, 0.66f, 1.25f, 0.78f, true, 1.7f, 0.18f),
    Arc(1.015f, 0.75f, 1.55f, -0.34f, 1.0f, 0.42f, false, 0.9f, 0.22f),
    Arc(0.855f, 1.2f, 1.35f, 0.44f, 1.15f, 0.52f, true, 1.5f, 0.16f),
    Arc(0.94f, 0.55f, 2.1f, 0.21f, 0.9f, 0.28f, false, 0.7f, 0.12f),
    Arc(0.79f, -0.9f, 1.15f, -0.28f, 0.85f, 0.24f, false, 1.1f, 0.2f),
)

private fun DrawScope.drawRing(time: Float, energy: Float, mode: RingMode, c: RingColors, p: Palette) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val base = min(min(w * 0.36f, h * 0.41f), 134.dp.toPx())
    val live = mode == RingMode.CONNECTED || mode == RingMode.CONNECTING

    // 1. Light cast by the main arc onto the page (no halo, no bright center).
    val main = ARCS[0]
    val mainHead = main.startAngle + time * main.speed + sin(time * main.wobbleFreq) * main.wobbleAmp
    val midAngle = mainHead - main.sweep * 0.35f
    val dx = cx + cos(midAngle) * base * 0.92f
    val dy = cy + sin(midAngle) * base * 0.92f
    drawRect(
        brush = Brush.radialGradient(
            0f to c.body.copy(alpha = (0.15f * energy).coerceIn(0f, 1f)),
            0.45f to c.tail.copy(alpha = (0.12f * energy).coerceIn(0f, 1f)),
            1f to Color.Transparent,
            center = Offset(dx, dy),
            radius = base * 1.15f,
        ),
    )

    // 2. A barely visible track.
    drawCircle(
        color = c.body.copy(alpha = 0.07f + 0.04f * energy),
        radius = base * 0.94f,
        center = Offset(cx, cy),
        style = Stroke(width = 0.75.dp.toPx()),
    )

    // 3. The arcs.
    ARCS.forEachIndexed { idx, arc ->
        val r = base * arc.radiusFactor
        val drift = sin(time * arc.wobbleFreq + idx * 1.7f) * arc.wobbleAmp
        val lengthMod = 1f + sin(time * (arc.wobbleFreq * 0.7f) + idx) * 0.08f
        val head = arc.startAngle + time * arc.speed + drift
        val tail = head - arc.sweep * lengthMod
        val pulse = 0.88f + 0.12f * sin(time * 1.4f + idx * 2.1f)
        val alpha = arc.luminance * pulse * min(1.15f, energy)
        drawTapered(cx, cy, r, tail, head, arc.width.dp.toPx(), alpha, arc.hotHead && live, c)
    }

    // 4. A clean, dark interior: the ring never glows into the middle.
    val inner = base * 0.74f
    val bg = p.background
    drawCircle(
        brush = Brush.radialGradient(
            0f to bg.copy(alpha = 0.96f),
            0.78f to bg.copy(alpha = 0.96f),
            1f to bg.copy(alpha = 0f),
            center = Offset(cx, cy),
            radius = inner,
        ),
        radius = inner,
        center = Offset(cx, cy),
    )
}

/** One arc that fades in from a dark tail to a bright head, drawn as short segments. */
private fun DrawScope.drawTapered(
    cx: Float,
    cy: Float,
    radius: Float,
    tailAngle: Float,
    headAngle: Float,
    lineWidth: Float,
    alphaScale: Float,
    hotHead: Boolean,
    c: RingColors,
) {
    val total = headAngle - tailAngle
    if (kotlin.math.abs(total) < 0.02f || alphaScale <= 0.01f) return
    val topLeft = Offset(cx - radius, cy - radius)
    val box = Size(radius * 2f, radius * 2f)
    val toDeg = (180.0 / PI).toFloat()

    for (i in 0 until STEPS) {
        val t0 = i.toFloat() / STEPS
        val t1 = (i + 1f) / STEPS
        val a0 = tailAngle + total * t0
        val a1 = tailAngle + total * t1
        val intensity = t1.pow(1.85f) * alphaScale
        if (intensity < 0.008f) continue
        drawArc(
            color = c.ramp[i].copy(alpha = min(1f, intensity)),
            startAngle = a0 * toDeg,
            sweepAngle = (a1 + 0.006f - a0) * toDeg,
            useCenter = false,
            topLeft = topLeft,
            size = box,
            style = Stroke(width = lineWidth * (0.45f + 0.55f * t1), cap = StrokeCap.Round),
        )
    }

    if (hotHead && alphaScale > 0.35f) {
        val hx = cx + cos(headAngle) * radius
        val hy = cy + sin(headAngle) * radius
        val glowR = 26.dp.toPx()
        drawCircle(
            brush = Brush.radialGradient(
                0f to c.tip.copy(alpha = (0.42f * alphaScale).coerceIn(0f, 1f)),
                0.35f to c.mid.copy(alpha = (0.20f * alphaScale).coerceIn(0f, 1f)),
                1f to c.body.copy(alpha = 0f),
                center = Offset(hx, hy),
                radius = glowR,
            ),
            radius = glowR,
            center = Offset(hx, hy),
        )
        drawCircle(
            color = c.tip.copy(alpha = min(1f, 0.92f * alphaScale)),
            radius = lineWidth * 0.72f,
            center = Offset(hx, hy),
        )
    }
}
