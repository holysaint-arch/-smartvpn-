package app.smartvpn.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** What the entity should show. It follows the real tunnel, not the tap. */
enum class EntityKind { OFF, CONNECTING, CONNECTED, FAILED }

/**
 * The motion of the living entity: an open, orbiting eye of light when disconnected, and a calm rounded square
 * ("WE ARE ETERNAL") when the tunnel is really up. [morph] is 0 for the eye and 1 for the square.
 *
 * Connecting never reaches the square by itself: it stops at [CONNECTING_CAP] and waits. Only a real connected
 * state completes the change, so the square never shows before the tunnel exists.
 */
@Stable
class EntityMotion {
    var morph by mutableFloatStateOf(0f)
    var jitter by mutableFloatStateOf(0f)
    var flare by mutableFloatStateOf(0f)
    var orbit by mutableFloatStateOf(1f)
    var time by mutableFloatStateOf(0f)

    private var failPhase = 3 // 0 none, 1 rising, 2 falling back, 3 finished
    private var lastKind = EntityKind.OFF

    fun step(dt: Float, kind: EntityKind) {
        time += dt
        if (kind != lastKind) {
            failPhase = if (kind == EntityKind.FAILED) 1 else 3
            if (kind == EntityKind.FAILED) {
                jitter = 0f
                if (morph > 0.55f) morph = 0.25f
            }
            lastKind = kind
        }
        val ease = { rate: Float -> min(1f, dt * rate) }
        when (kind) {
            EntityKind.OFF -> settle(dt)
            EntityKind.CONNECTING -> {
                if (morph < CONNECTING_CAP) {
                    val early = sin(min(1f, morph * 1.3f) * PI.toFloat())
                    morph = min(CONNECTING_CAP, morph + (0.42f + sin(morph * PI.toFloat()) * 0.22f) * dt)
                    flare = early * 0.9f
                    orbit = 1f + early * 1.45f
                } else {
                    // Waiting for the tunnel: a slow pulse, not a finished look.
                    flare = 0.25f + 0.15f * sin(time * 3f)
                    orbit = 1.35f
                }
                jitter += (0f - jitter) * ease(5f)
            }
            EntityKind.CONNECTED -> {
                morph = min(1f, morph + 0.6f * dt)
                jitter = 0f
                flare += (0f - flare) * ease(4f)
                orbit += (1f - orbit) * ease(3f)
            }
            EntityKind.FAILED -> when (failPhase) {
                1 -> {
                    flare = 0.65f
                    orbit = 2.1f
                    morph += 0.45f * dt
                    if (morph >= 0.58f) {
                        morph = 0.58f
                        failPhase = 2
                    }
                }
                2 -> {
                    flare *= 0.2f.pow(dt)
                    orbit += (0.65f - orbit) * ease(3f)
                    val target = if (morph > 0.22f) 0.55f else 0f
                    jitter += (target - jitter) * ease(4.5f)
                    morph -= 0.28f * dt
                    if (morph <= 0.004f) {
                        morph = 0f
                        jitter = 0f
                        orbit = 1f
                        failPhase = 3
                    }
                }
                else -> settle(dt)
            }
        }
    }

    private fun settle(dt: Float) {
        val ease = { rate: Float -> min(1f, dt * rate) }
        if (morph > 0.004f) {
            orbit = 1.25f
            morph = max(0f, morph - (0.45f + sin(morph * PI.toFloat()) * 0.18f) * dt)
        } else {
            morph = 0f
            orbit += (1f - orbit) * ease(3f)
        }
        jitter += (0f - jitter) * ease(5f)
        flare += (0f - flare) * ease(4f)
    }

    companion object {
        const val CONNECTING_CAP = 0.82f
    }
}

/**
 * The whole tap target of the home page. Tapping it connects or disconnects (the caller decides which).
 * It animates at about 30 frames per second while the tunnel is being built or is up, about 20 otherwise,
 * and stops entirely when the app is not on screen.
 */
@Composable
fun LivingEntity(kind: EntityKind, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val motion = remember { EntityMotion() }
    val latest by rememberUpdatedState(kind)
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) {
            delay(if (latest == EntityKind.OFF) 50L else 30L)
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
            last = now
            motion.step(dt, latest)
        }
    }
    val path = remember { Path() }
    val out = remember { FloatArray(2) }

    Box(
        modifier = modifier
            .semantics { contentDescription = description }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
        ) {
            drawEntity(motion, path, out)
        }
        // The words appear only once the square has formed.
        Column(
            modifier = Modifier.graphicsLayer {
                alpha = (smoothstep(0.72f, 0.98f, motion.morph) * (1f - motion.jitter)).coerceIn(0f, 1f)
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "WE ARE",
                color = Color.White.copy(alpha = 0.95f),
                fontSize = 18.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 6.5.sp,
            )
            Text(
                "ETERNAL",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 7.5.sp,
            )
        }
    }
}

// ------------------------------------------------------------------ Geometry

private class Ribbon(
    val id: Int, val rx: Float, val ry: Float, val tilt: Float, val offsetY: Float,
    val waveAmp: Float, val waveFreq: Float, val phase: Float, val speed: Float,
    val width: Float, val alpha: Float, val arcStart: Float, val arcSpan: Float,
)

private val RIBBONS = listOf(
    Ribbon(0, 118f, 44f, -0.22f, -26f, 28f, 1f, 0f, 0.48f, 14f, 0.24f, -PI.toFloat() * 0.92f, PI.toFloat() * 1.48f),
    Ribbon(1, 118f, 44f, -0.22f, 26f, -28f, 1f, PI.toFloat(), 0.48f, 14f, 0.24f, PI.toFloat() * 0.08f, PI.toFloat() * 1.48f),
    Ribbon(2, 86f, 33f, 0.04f, 0f, 8f, 2f, 0.7f, -0.36f, 9f, 0.34f, -PI.toFloat() * 0.98f, PI.toFloat() * 1.96f),
    Ribbon(3, 76f, 27f, -0.06f, 0f, -6f, 2f, 2.4f, 0.55f, 6f, 0.38f, -PI.toFloat() * 0.85f, PI.toFloat() * 1.7f),
    Ribbon(4, 132f, 96f, 0.35f, 0f, 12f, 1f, 1.3f, 0.26f, 4.5f, 0.16f, 0f, PI.toFloat() * 2f),
    Ribbon(5, 126f, 108f, -0.42f, 0f, -10f, 1f, 3.9f, -0.22f, 3.5f, 0.15f, 0f, PI.toFloat() * 2f),
)

private class Particle(
    val angle: Float, val rx: Float, val ry: Float, val tilt: Float, val speed: Float,
    val size: Float, val alpha: Float, val sqOffset: Float, val phase: Float, val star: Boolean,
)

private const val PARTICLES = 68
private val DUST = List(PARTICLES) { i ->
    val star = i % 9 == 0
    Particle(
        angle = (i.toFloat() / PARTICLES) * 2f * PI.toFloat() + i * 0.37f,
        rx = 52f + ((i * 29) % 88),
        ry = 24f + ((i * 19) % 78),
        tilt = ((i % 7) - 3) * 0.16f,
        speed = (if (i % 2 == 0) 1f else -1f) * (0.14f + ((i * 13) % 25) * 0.01f),
        size = if (star) 1.8f else 0.65f + (i % 3) * 0.35f,
        alpha = if (star) 0.82f else 0.22f + (i % 5) * 0.09f,
        sqOffset = ((i % 11) - 5) * 2.2f,
        phase = i * 1.17f,
        star = star,
    )
}

private val GLINTS = floatArrayOf(0.25f, 0.75f)
private const val SQUIRCLE_RADIUS = 106f
private const val SQUIRCLE_N = 3.8f

private fun organicNoise(angle: Float, time: Float): Float =
    sin(angle * 3f + time * 1.15f) * 0.42f +
        cos(angle * 5f - time * 0.85f) * 0.31f +
        sin(angle * 8f + time * 1.75f) * 0.17f +
        cos(angle * 13f - time * 2.1f) * 0.10f

internal fun smoothstep(e0: Float, e1: Float, x: Float): Float {
    val v = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
    return v * v * (3f - 2f * v)
}

private fun squirclePoint(theta: Float, radius: Float, out: FloatArray) {
    val c = cos(theta)
    val s = sin(theta)
    val e = 2f / SQUIRCLE_N
    out[0] = sign(c) * abs(c).pow(e) * radius
    out[1] = sign(s) * abs(s).pow(e) * radius
}

private val sq = FloatArray(2)

private fun ribbonPoint(r: Ribbon, theta: Float, time: Float, phase: Float, m: Float, jitter: Float, out: FloatArray) {
    val local = theta + phase
    val rawX = cos(local) * r.rx
    val rawY = sin(local) * r.ry + sin(local * r.waveFreq) * r.waveAmp * 0.38f
    val breath = 1f + sin(time * 0.9f + r.id) * 0.025f
    val rx = rawX * breath
    val ry = rawY * breath
    val ct = cos(r.tilt)
    val st = sin(r.tilt)
    val eyeX = rx * ct - ry * st
    val eyeY = rx * st + ry * ct + r.offsetY * (1f - m)

    val target = theta + r.id * 0.12f
    squirclePoint(target, SQUIRCLE_RADIUS + organicNoise(target, time) * 2.3f, sq)

    val eased = smoothstep(0f, 1f, m)
    val pinch = sin(eased * PI.toFloat()) * 0.14f
    val swirl = sin(eased * PI.toFloat()) * 0.35f * (if (r.id % 2 == 0) 1f else -1f)
    val bx = eyeX * (1f - eased) + sq[0] * eased
    val by = eyeY * (1f - eased) + sq[1] * eased
    val cs = cos(swirl)
    val sn = sin(swirl)
    val sx = (bx * cs - by * sn) * (1f - pinch)
    val sy = (bx * sn + by * cs) * (1f - pinch)

    if (jitter > 0.001f) {
        val ang = atan2(sy, sx) + sin(time * 7f + r.id) * 0.25f
        val dist = jitter * (26f + r.id * 7f) * (0.7f + 0.3f * sin(theta * 4f + time * 9f))
        out[0] = sx + cos(ang) * dist
        out[1] = sy + sin(ang) * dist
    } else {
        out[0] = sx
        out[1] = sy
    }
}

private fun white(a: Float) = Color.White.copy(alpha = a.coerceIn(0f, 1f))

private fun DrawScope.flare(x: Float, y: Float, radius: Float, alpha: Float) {
    if (alpha <= 0.02f) return
    val c = white(alpha)
    drawLine(c, Offset(x - radius, y), Offset(x + radius, y), strokeWidth = 0.65f, blendMode = BlendMode.Plus)
    drawLine(c, Offset(x, y - radius), Offset(x, y + radius), strokeWidth = 0.65f, blendMode = BlendMode.Plus)
}

/** A quadratic curve written as a cubic, so it does not depend on which Path helper this Compose version has. */
private fun Path.quad(x0: Float, y0: Float, cx: Float, cy: Float, x1: Float, y1: Float) {
    cubicTo(
        x0 + 2f / 3f * (cx - x0), y0 + 2f / 3f * (cy - y0),
        x1 + 2f / 3f * (cx - x1), y1 + 2f / 3f * (cy - y1),
        x1, y1,
    )
}

private fun DrawScope.drawEntity(mo: EntityMotion, path: Path, out: FloatArray) {
    val m = mo.morph
    val jitter = mo.jitter
    val time = mo.time
    val density = this.density
    val k = min(size.width / (390f * density), size.height / (520f * density)).coerceAtLeast(0.2f)
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f + sin(time * 0.75f) * 4.5f * (1f - m * 0.5f) * k * density

    withTransform({
        translate(cx, cy)
        scale(k * density, k * density, Offset.Zero)
    }) {
        // Soft ambient light.
        val ambientR = 155f - m * 15f
        val ambientA = (0.07f + mo.flare * 0.05f) * (1f - jitter * 0.6f)
        drawCircle(
            brush = Brush.radialGradient(
                0f to white(ambientA),
                0.55f to white(ambientA * 0.28f),
                1f to Color.Transparent,
                center = Offset.Zero,
                radius = ambientR,
            ),
            radius = ambientR,
            center = Offset.Zero,
        )

        // Ribbons of light.
        val segments = 96
        val fadeBase = 1f - smoothstep(0.68f, 1f, m) * 0.62f
        for (r in RIBBONS) {
            val phase = r.phase + time * r.speed * mo.orbit
            val fade = fadeBase * (1f - jitter * 0.45f)
            if (fade <= 0.01f) continue
            for (pass in 0..1) {
                val core = pass == 1
                val w = if (core) 1.15f else r.width * (1f - m * 0.55f)
                val a = (if (core) r.alpha * 1.45f else r.alpha * 0.42f) * fade
                path.reset()
                for (s in 0..segments) {
                    val theta = r.arcStart + (s.toFloat() / segments) * r.arcSpan
                    ribbonPoint(r, theta, time, phase, m, jitter, out)
                    if (s == 0) path.moveTo(out[0], out[1]) else path.lineTo(out[0], out[1])
                }
                drawPath(
                    path, white(min(0.65f, a)),
                    style = Stroke(width = max(0.6f, w), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    blendMode = BlendMode.Plus,
                )
            }
            if (m < 0.75f) {
                val glint = (1f - m / 0.75f) * 0.65f * (1f - jitter * 0.7f)
                for (f in GLINTS) {
                    ribbonPoint(r, r.arcStart + r.arcSpan * f, time, phase, m, jitter, out)
                    flare(out[0], out[1], 6.5f, glint)
                }
            }
        }

        // The rounded square.
        val sqVis = smoothstep(0.32f, 1f, m) * (1f - jitter * 0.65f)
        if (sqVis > 0.005f) {
            val steps = 160
            fun build(offset: Float) {
                path.reset()
                for (i in 0..steps) {
                    val theta = (i.toFloat() / steps) * 2f * PI.toFloat()
                    val wave = organicNoise(theta, time) * (2.2f * sqVis) + jitter * sin(theta * 7f + time * 12f) * 8f
                    val pulse = (0.5f + 0.5f * sin(theta * 2f - time * 1.9f)).pow(3) * 1.3f
                    squirclePoint(theta, SQUIRCLE_RADIUS + offset + wave + pulse, out)
                    if (i == 0) path.moveTo(out[0], out[1]) else path.lineTo(out[0], out[1])
                }
                path.close()
            }
            build(-1.5f)
            drawPath(
                path,
                brush = Brush.radialGradient(
                    0f to Color(0f, 0f, 0f, 0.96f * sqVis),
                    0.78f to Color(3 / 255f, 3 / 255f, 3 / 255f, 0.92f * sqVis),
                    1f to Color(14 / 255f, 14 / 255f, 14 / 255f, 0.65f * sqVis),
                    center = Offset.Zero,
                    radius = SQUIRCLE_RADIUS * 1.15f,
                ),
            )
            build(1f)
            drawPath(path, white(0.11f * sqVis), style = Stroke(18f), blendMode = BlendMode.Plus)
            build(0.4f)
            drawPath(path, white(0.22f * sqVis), style = Stroke(8f), blendMode = BlendMode.Plus)
            build(0f)
            drawPath(path, white(0.88f * sqVis), style = Stroke(1.75f), blendMode = BlendMode.Plus)
            build(-2.2f)
            drawPath(path, white(0.25f * sqVis), style = Stroke(0.8f), blendMode = BlendMode.Plus)
        }

        // The star at the center of the eye.
        val starVis = (1f - smoothstep(0.25f, 0.88f, m)) * (1f - jitter * 0.55f)
        if (starVis > 0.005f) {
            val breath = 1f + sin(time * 1.6f) * 0.08f + mo.flare * 0.42f
            val contraction = 1f - smoothstep(0f, 0.65f, m) * 0.72f
            val vLen = 152f * breath * contraction
            val hLen = 132f * breath * contraction

            drawRect(
                brush = Brush.linearGradient(
                    0f to Color.Transparent,
                    0.36f to white(0.18f * starVis),
                    0.5f to white(0.85f * starVis),
                    0.64f to white(0.18f * starVis),
                    1f to Color.Transparent,
                    start = Offset(0f, -vLen), end = Offset(0f, vLen),
                ),
                topLeft = Offset(-0.85f, -vLen), size = Size(1.7f, vLen * 2f),
                blendMode = BlendMode.Plus,
            )
            drawRect(
                brush = Brush.linearGradient(
                    0f to Color.Transparent,
                    0.36f to white(0.16f * starVis),
                    0.5f to white(0.78f * starVis),
                    0.64f to white(0.16f * starVis),
                    1f to Color.Transparent,
                    start = Offset(-hLen, 0f), end = Offset(hLen, 0f),
                ),
                topLeft = Offset(-hLen, -0.75f), size = Size(hLen * 2f, 1.5f),
                blendMode = BlendMode.Plus,
            )

            val v = 27f * breath * (1f - m * 0.45f)
            val h = 21f * breath * (1f - m * 0.45f)
            val wst = 3.8f * breath
            path.reset()
            path.moveTo(0f, -v)
            path.quad(0f, -v, wst * 0.6f, -wst * 0.6f, h, 0f)
            path.quad(h, 0f, wst * 0.6f, wst * 0.6f, 0f, v)
            path.quad(0f, v, -wst * 0.6f, wst * 0.6f, -h, 0f)
            path.quad(-h, 0f, -wst * 0.6f, -wst * 0.6f, 0f, -v)
            path.close()
            drawPath(
                path,
                brush = Brush.radialGradient(
                    0f to white(0.98f * starVis),
                    0.45f to white(0.65f * starVis),
                    1f to Color.Transparent,
                    center = Offset.Zero, radius = v,
                ),
                blendMode = BlendMode.Plus,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    0f to white(0.52f * starVis),
                    1f to Color.Transparent,
                    center = Offset.Zero, radius = 32f * breath,
                ),
                radius = 32f * breath, center = Offset.Zero,
                blendMode = BlendMode.Plus,
            )
        }

        // Dust.
        val eased = smoothstep(0f, 1f, m)
        for (i in 0 until PARTICLES) {
            val p = DUST[i]
            val theta = p.angle + time * p.speed * mo.orbit
            val ox = cos(theta) * p.rx
            val oy = sin(theta) * p.ry
            val ct = cos(p.tilt)
            val st = sin(p.tilt)
            val ex = ox * ct - oy * st
            val ey = ox * st + oy * ct
            squirclePoint(theta, SQUIRCLE_RADIUS + 10f + p.sqOffset, out)
            var px = ex * (1f - eased) + out[0] * eased
            var py = ey * (1f - eased) + out[1] * eased
            if (jitter > 0.001f) {
                val drift = atan2(py, px)
                px += cos(drift) * jitter * (35f + (i % 25))
                py += sin(drift) * jitter * (35f + (i % 25))
            }
            val twinkle = 0.55f + 0.45f * sin(time * 2.1f + p.phase)
            val a = p.alpha * twinkle * (1f - jitter * 0.4f)
            drawCircle(white(a), radius = p.size, center = Offset(px, py), blendMode = BlendMode.Plus)
            if (p.star && m < 0.6f) flare(px, py, 4.5f, a * (1f - m / 0.6f))
        }
    }
}
