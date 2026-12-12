package app.smartvpn.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * ETERNAL's centerpiece: a swirling sphere with a vertical slit, a ring of orbiting particles and a halo.
 *
 * Everything is drawn with a handful of Canvas calls (no shader, no bitmap), so it costs very little.
 * [level] is the real connection state: 0.1 off, 0.6 connecting, 1 connected. It fades smoothly.
 * The motion loop runs only while [animate] is true, so a disconnected orb is a still picture
 * and uses no battery. All colors come from [palette], so the orb follows the active theme.
 */
@Composable
fun EternalOrb(
    level: Float,
    animate: Boolean,
    palette: Palette,
    description: String,
    onClick: () -> Unit,
    orbSize: Dp,
    modifier: Modifier = Modifier,
) {
    val lit by animateFloatAsState(
        level.coerceIn(0f, 1f),
        tween(1600, easing = FastOutSlowInEasing),
        label = "orbLit",
    )

    // Seconds of motion. Wraps at 7200 s, which every period below divides evenly, so there is no visible jump.
    var phase by remember { mutableStateOf(0f) }
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        var last = withFrameNanosCompat()
        while (true) {
            val now = withFrameNanosCompat()
            phase = (phase + (now - last) / 1_000_000_000f) % 7200f
            last = now
        }
    }

    Canvas(
        modifier = modifier
            .size(orbSize)
            .semantics { contentDescription = description }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        drawOrb(lit, phase, palette)
    }
}

private suspend fun withFrameNanosCompat(): Long = androidx.compose.runtime.withFrameNanos { it }

// ------------------------------------------------------------------ Fixed random layout (same on every frame)

private class Particle(val t0: Float, val jitter: Float, val size: Float, val speed: Float, val alpha: Float)

private class Speck(val x: Float, val y: Float, val size: Float, val phase: Float)

private val ringParticles: List<Particle> = Random(7).let { r ->
    List(72) {
        Particle(
            t0 = r.nextFloat(),
            jitter = (r.nextFloat() - 0.5f) * 0.07f,
            size = 0.6f + r.nextFloat() * 1.5f,
            speed = 0.8f + r.nextFloat() * 0.4f,
            alpha = 0.35f + r.nextFloat() * 0.65f,
        )
    }
}

private val specks: List<Speck> = Random(11).let { r ->
    List(26) { Speck(r.nextFloat(), r.nextFloat(), 0.5f + r.nextFloat() * 1.0f, r.nextFloat()) }
}

// ------------------------------------------------------------------ Drawing

private fun DrawScope.drawOrb(lit: Float, phase: Float, p: Palette) {
    val s = size.minDimension
    val c = Offset(size.width / 2f, size.height / 2f)
    val r = s * 0.30f
    val dim = 0.18f + 0.82f * lit
    val breathe = 1f + 0.03f * sin(2f * PI.toFloat() * phase / 4f)

    // 1. halo
    val haloR = r * 2.1f * breathe
    drawCircle(
        brush = Brush.radialGradient(
            0f to p.orbHalo.copy(alpha = 0.34f * dim),
            0.55f to p.orbHalo.copy(alpha = 0.10f * dim),
            1f to Color.Transparent,
            center = c,
            radius = haloR,
        ),
        radius = haloR,
        center = c,
    )

    // 2. specks of light in the dark
    for (sp in specks) {
        val tw = 0.2f + 0.6f * abs(sin(2f * PI.toFloat() * (phase / 8f + sp.phase)))
        drawCircle(
            color = p.orbSpark.copy(alpha = (tw * lit * 0.8f).coerceIn(0f, 1f)),
            radius = sp.size * 1.dp.toPx(),
            center = Offset(c.x + (sp.x - 0.5f) * s, c.y + (sp.y - 0.5f) * s),
        )
    }

    // 3. the far half of the particle ring (it passes behind the sphere)
    drawRing(c, r, phase, lit, p, front = false)

    // 4. the sphere
    // An opaque base first: in light mode the sphere stays dark smoked glass even when dormant.
    drawCircle(color = p.orbBase, radius = r, center = c)
    drawCircle(
        brush = Brush.radialGradient(
            0f to mix(p.orbEnergy, p.orbGlint, 0.4f).copy(alpha = 0.55f * dim + 0.1f),
            0.42f to p.orbEnergy.copy(alpha = 0.55f * dim + 0.1f),
            0.8f to p.orbDeep.copy(alpha = 0.95f),
            1f to p.orbBase.copy(alpha = 0.98f),
            center = Offset(c.x - r * 0.22f, c.y - r * 0.28f),
            radius = r * 1.55f,
        ),
        radius = r,
        center = c,
    )

    // 5. slow swirls inside the sphere
    val clip = Path().apply { addOval(Rect(center = c, radius = r)) }
    clipPath(clip) {
        swirl(c, r * 0.80f, r * 0.30f, phase * 6f, 0f, p.orbGlint, 0.30f * dim)
        swirl(c, r * 0.55f, r * 0.24f, -phase * 9f, 120f, p.orbEnergy, 0.42f * dim)
        swirl(c, r * 0.34f, r * 0.18f, phase * 15f, 240f, mix(p.orbEnergy, p.orbGlint, 0.5f), 0.50f * dim)
        // soft shade at the bottom edge gives the sphere weight
        drawCircle(
            brush = Brush.radialGradient(
                0.6f to Color.Transparent,
                1f to p.orbBase.copy(alpha = 0.55f),
                center = Offset(c.x - r * 0.18f, c.y - r * 0.22f),
                radius = r * 1.45f,
            ),
            radius = r,
            center = c,
        )
    }

    // 6. the vertical slit: a dark lens with a luminous rim
    drawSlit(c, r, lit, p)

    // 7. rim light and a small highlight
    drawCircle(
        color = p.orbSpark.copy(alpha = 0.22f * dim),
        radius = r,
        center = c,
        style = Stroke(width = 1.2.dp.toPx()),
    )
    drawArc(
        color = Color.White.copy(alpha = 0.28f * dim),
        startAngle = 200f,
        sweepAngle = 48f,
        useCenter = false,
        topLeft = Offset(c.x - r * 0.9f, c.y - r * 0.9f),
        size = Size(r * 1.8f, r * 1.8f),
        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
    )

    // 8. the near half of the particle ring (in front of the sphere)
    drawRing(c, r, phase, lit, p, front = true)
}

/** A ring with one bright stretch that turns slowly; two strokes (wide and faint, narrow and clear) keep it soft. */
private fun DrawScope.swirl(c: Offset, radius: Float, width: Float, degrees: Float, offset: Float, color: Color, alpha: Float) {
    val brush = Brush.sweepGradient(
        0f to Color.Transparent,
        0.45f to color.copy(alpha = alpha),
        0.62f to color.copy(alpha = alpha * 0.2f),
        1f to Color.Transparent,
        center = c,
    )
    rotate(degrees = degrees + offset, pivot = c) {
        drawArc(
            brush = brush,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(c.x - radius, c.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = width, cap = StrokeCap.Round),
        )
        drawArc(
            brush = brush,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(c.x - radius, c.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = width * 0.35f, cap = StrokeCap.Round),
        )
    }
}

private fun DrawScope.drawSlit(c: Offset, r: Float, lit: Float, p: Palette) {
    val h = r * 1.08f
    val w = r * 0.17f
    val slit = Path().apply {
        moveTo(c.x, c.y - h / 2f)
        cubicTo(c.x + w * 1.7f, c.y - h * 0.2f, c.x + w * 1.7f, c.y + h * 0.2f, c.x, c.y + h / 2f)
        cubicTo(c.x - w * 1.7f, c.y + h * 0.2f, c.x - w * 1.7f, c.y - h * 0.2f, c.x, c.y - h / 2f)
        close()
    }
    val dim = 0.18f + 0.82f * lit
    // glow around the opening
    drawPath(slit, color = p.orbEnergy.copy(alpha = 0.16f * dim), style = Stroke(width = r * 0.16f))
    drawPath(slit, color = p.orbEnergy.copy(alpha = 0.30f * dim), style = Stroke(width = r * 0.07f))
    // the void
    drawPath(slit, color = mix(p.orbBase, Color.Black, 0.6f))
    // light leaking from inside, strongest when connected
    drawPath(
        slit,
        brush = Brush.verticalGradient(
            0f to Color.Transparent,
            0.5f to p.orbGlint.copy(alpha = 0.22f * lit),
            1f to Color.Transparent,
            startY = c.y - h / 2f,
            endY = c.y + h / 2f,
        ),
    )
    drawPath(slit, color = p.orbGlint.copy(alpha = 0.55f * dim), style = Stroke(width = 1.2.dp.toPx()))
}

private fun DrawScope.drawRing(c: Offset, r: Float, phase: Float, lit: Float, p: Palette, front: Boolean) {
    val a = r * 1.95f
    val b = r * 0.62f
    val tilt = -18f * PI.toFloat() / 180f
    val ct = cos(tilt)
    val st = sin(tilt)
    val tau = 2f * PI.toFloat()

    if (front) {
        // the thin orbit line, drawn once with the near half
        rotate(degrees = -18f, pivot = c) {
            drawOval(
                color = p.orbSpark.copy(alpha = 0.16f * (0.2f + 0.8f * lit)),
                topLeft = Offset(c.x - a, c.y - b),
                size = Size(a * 2f, b * 2f),
                style = Stroke(width = 0.8.dp.toPx()),
            )
        }
    }

    for (pt in ringParticles) {
        val angle = tau * (pt.t0 + phase * pt.speed / 60f)
        val ex = (a * (1f + pt.jitter)) * cos(angle)
        val ey = (b * (1f + pt.jitter * 2f)) * sin(angle)
        val isFront = ey >= 0f
        if (isFront != front) continue
        val x = c.x + ex * ct - ey * st
        val y = c.y + ex * st + ey * ct
        val fade = if (front) 1f else 0.55f
        drawCircle(
            color = p.orbSpark.copy(alpha = (pt.alpha * (0.2f + 0.8f * lit) * fade).coerceIn(0f, 1f)),
            radius = pt.size * 1.dp.toPx(),
            center = Offset(x, y),
        )
    }
}
