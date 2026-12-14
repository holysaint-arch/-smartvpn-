package app.smartvpn.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** What the entity should show. It follows the real tunnel, not the tap. */
enum class EntityKind { OFF, CONNECTING, CONNECTED, FAILED }

/**
 * The motion of the living entity: an eye of light when disconnected, a calm rounded square ("WE ARE ETERNAL") when
 * the tunnel is really up. [morph] is 0 for the eye and 1 for the square.
 *
 * The design's demo finishes the change on a timer. Here it cannot: while connecting, the morph stops at
 * [CONNECTING_CAP] and waits, and only a real connected state completes it.
 */
@Stable
class EntityMotion {
    var morph by mutableFloatStateOf(0f)
    var jitter by mutableFloatStateOf(0f)
    var flare by mutableFloatStateOf(0f)
    var orbit by mutableFloatStateOf(1f)
    var time by mutableFloatStateOf(0f)
    /** Orbit speed integrated over time, so changing the speed never makes the ribbons jump. */
    var phase by mutableFloatStateOf(0f)
    var starVisibility by mutableFloatStateOf(0f)

    private var failPhase = 3 // 1 rising, 2 falling back, 3 finished
    private var lastKind = EntityKind.OFF

    fun step(dt: Float, kind: EntityKind, motionScale: Float) {
        time += dt
        phase += dt * orbit * motionScale
        if (kind != lastKind) {
            if (kind == EntityKind.FAILED) {
                failPhase = if (morph < 0.4f) 1 else 2
                jitter = 0f
            } else {
                failPhase = 3
            }
            lastKind = kind
        }
        val ease = { rate: Float -> min(1f, dt * rate) }
        when (kind) {
            EntityKind.OFF -> settle(dt)
            EntityKind.CONNECTING -> {
                morph += (CONNECTING_CAP - morph) * ease(1.65f)
                flare += (1f - flare) * ease(3.5f)
                orbit += (2.35f - orbit) * ease(3f)
                jitter += (0f - jitter) * ease(5f)
            }
            EntityKind.CONNECTED -> {
                morph += (1f - morph) * ease(5f)
                if (morph > 0.996f) morph = 1f
                jitter = 0f
                flare += (0f - flare) * ease(4f)
                orbit += (1f - orbit) * ease(3f)
            }
            EntityKind.FAILED -> when (failPhase) {
                1 -> {
                    flare += (0.65f - flare) * ease(3.5f)
                    orbit += (2.1f - orbit) * ease(3f)
                    morph += (0.56f - morph) * ease(1.65f)
                    if (morph >= 0.55f) failPhase = 2
                }
                2 -> {
                    flare += (0f - flare) * ease(1.5f)
                    orbit += (0.85f - orbit) * ease(3f)
                    if (morph > 0.01f) {
                        jitter = min(1f, jitter + dt * 2.6f)
                        morph = max(0f, morph - dt * 0.42f)
                    } else {
                        morph = 0f
                        jitter += (0f - jitter) * ease(3f)
                        if (jitter < 0.01f) {
                            jitter = 0f
                            orbit = 1f
                            failPhase = 3
                        }
                    }
                }
                else -> settle(dt)
            }
        }
        val wantStars = kind == EntityKind.CONNECTED && morph > 0.95f
        starVisibility += ((if (wantStars) 1f else 0f) - starVisibility) * ease(if (wantStars) 2.6f else 4.2f)
    }

    private fun settle(dt: Float) {
        val ease = { rate: Float -> min(1f, dt * rate) }
        if (morph > 0.004f) {
            orbit += (1.25f - orbit) * ease(4f)
            morph = max(0f, morph - (0.48f + sin(morph * PI.toFloat()) * 0.2f) * dt)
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
 * The whole tap target of the home page. The caller decides what a tap does.
 * It draws about 30 frames a second while a tunnel is being built or is up, about 20 otherwise (slower with
 * reduced motion), and stops entirely when the app is not on screen.
 */
@Composable
fun LivingEntity(
    kind: EntityKind,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = false,
) {
    val motion = remember { EntityMotion() }
    val latest by rememberUpdatedState(kind)
    val reduced by rememberUpdatedState(reducedMotion)
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) {
            val active = latest != EntityKind.OFF
            // Once the square has formed and is only breathing, a calmer rate looks the same and costs less.
            val settled = latest == EntityKind.CONNECTED && motion.morph >= 1f
            delay(if (reduced) (if (active) 45L else 80L) else if (settled) 45L else if (active) 30L else 50L)
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
            last = now
            motion.step(dt, latest, if (reduced) 0.35f else 1f)
        }
    }
    val path = remember { Path() }
    val clip = remember { Path() }
    val out = remember { FloatArray(2) }

    Box(
        modifier = modifier
            .semantics { contentDescription = description }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            Modifier
                .size(268.dp)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
        ) {
            drawEntity(motion, if (reducedMotion) 0.35f else 1f, path, clip, out)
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
                color = Color.White.copy(alpha = 0.86f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = 4.4.sp,
            )
            Text(
                "ETERNAL",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = 6.1.sp,
                style = LocalTextStyle.current.copy(shadow = Shadow(Color.White.copy(alpha = 0.4f), Offset.Zero, 14f)),
            )
        }
    }
}

// ------------------------------------------------------------------ Geometry (ported from the design)

private class Particle(
    val angle: Float, val rx: Float, val ry: Float, val tilt: Float, val speed: Float,
    val size: Float, val alpha: Float, val phase: Float, val star: Boolean,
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
        phase = i * 1.17f,
        star = star,
    )
}

private class Layer(val rx: Float, val ry: Float, val rot: Float, val speed: Float, val width: Float, val alpha: Float)

private val LAYERS = listOf(
    Layer(86f, 34f, -0.38f, 0.22f, 1.45f, 0.58f),
    Layer(78f, 28f, 0.32f, -0.19f, 1.15f, 0.46f),
    Layer(56f, 22f, 0.04f, 0.14f, 1.65f, 0.72f),
    Layer(94f, 46f, -0.18f, -0.12f, 0.85f, 0.32f),
)

private const val INTERIOR_STARS = 22
private class InteriorStar(
    val baseX: Float, val baseY: Float, val driftRx: Float, val driftRy: Float,
    val driftSpeedX: Float, val driftSpeedY: Float, val size: Float, val maxAlpha: Float,
    val twinkleSpeed: Float, val phase: Float, val glint: Boolean,
)

private val STARS = List(INTERIOR_STARS) { i ->
    val theta = (i * 2.3999632297f) % (2f * PI.toFloat())
    val rUnit = sqrt((i + 0.65f) / INTERIOR_STARS)
    val radial = (0.18f + rUnit * 0.36f) * 96f
    InteriorStar(
        baseX = cos(theta) * radial,
        baseY = sin(theta) * radial * 0.94f,
        driftRx = 1.1f + (i % 3) * 0.65f,
        driftRy = 1.0f + ((i + 1) % 3) * 0.6f,
        driftSpeedX = (if (i % 2 == 0) 1f else -1f) * (0.11f + (i % 4) * 0.025f),
        driftSpeedY = (if (i % 3 == 0) -1f else 1f) * (0.10f + ((i + 2) % 4) * 0.025f),
        size = 0.6f + (i % 5) * 0.24f,
        maxAlpha = 0.14f + (i % 4) * 0.065f,
        twinkleSpeed = 0.65f + (i % 5) * 0.21f,
        phase = i * 1.47f,
        glint = i % 6 == 0,
    )
}

private const val SQ_RADIUS = 92f
private const val SQ_POWER = 3.8f

internal fun smoothstep(e0: Float, e1: Float, x: Float): Float {
    val v = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
    return v * v * (3f - 2f * v)
}

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

// The rounded-square outline is the same shape every frame except for a small wave. Its unit points and the
// wave's fixed parts are worked out once here, so drawing a frame needs no power or extra sin/cos per point.
private const val SQ_STEPS = 128
private val TH = FloatArray(SQ_STEPS + 1) { it.toFloat() / SQ_STEPS * 2f * PI.toFloat() }
private val UX = FloatArray(SQ_STEPS + 1) {
    val c = cos(TH[it]); val s = sin(TH[it])
    c / (abs(c).pow(SQ_POWER) + abs(s).pow(SQ_POWER)).pow(1f / SQ_POWER)
}
private val UY = FloatArray(SQ_STEPS + 1) {
    val c = cos(TH[it]); val s = sin(TH[it])
    s / (abs(c).pow(SQ_POWER) + abs(s).pow(SQ_POWER)).pow(1f / SQ_POWER)
}
private val S3 = FloatArray(SQ_STEPS + 1) { sin(TH[it] * 3f) }
private val C3 = FloatArray(SQ_STEPS + 1) { cos(TH[it] * 3f) }
private val S5 = FloatArray(SQ_STEPS + 1) { sin(TH[it] * 5f) }
private val C5 = FloatArray(SQ_STEPS + 1) { cos(TH[it] * 5f) }

/** The time-dependent factors of the wave, set once per frame: cos/sin of 1.1t and of 0.8t. */
private val WF = FloatArray(4)

/** Same wave as before: sin(3a + 1.1t) * amp + cos(5a - 0.8t) * amp * 0.55, using the tables. */
private fun waveAt(i: Int, amp: Float): Float =
    (S3[i] * WF[0] + C3[i] * WF[1]) * amp + (C5[i] * WF[2] + S5[i] * WF[3]) * amp * 0.55f

private fun squirclePoint(theta: Float, radius: Float, time: Float, amp: Float, out: FloatArray) {
    val c = cos(theta)
    val s = sin(theta)
    val denom = (abs(c).pow(SQ_POWER) + abs(s).pow(SQ_POWER)).pow(1f / SQ_POWER)
    val wave = sin(theta * 3f + time * 1.1f) * amp + cos(theta * 5f - time * 0.8f) * amp * 0.55f
    val r = radius + wave
    out[0] = c / denom * r
    out[1] = s / denom * r
}

private fun white(a: Float) = Color.White.copy(alpha = a.coerceIn(0f, 1f))

private fun DrawScope.microFlare(x: Float, y: Float, radius: Float, alpha: Float) {
    if (alpha <= 0.005f) return
    drawCircle(
        brush = Brush.radialGradient(
            0f to white(alpha), 0.35f to white(alpha * 0.42f), 1f to Color.Transparent,
            center = Offset(x, y), radius = radius,
        ),
        radius = radius, center = Offset(x, y), blendMode = BlendMode.Plus,
    )
    val c = white(alpha * 0.85f)
    val arm = radius * 1.35f
    drawLine(c, Offset(x - arm, y), Offset(x + arm, y), strokeWidth = 0.75f, blendMode = BlendMode.Plus)
    drawLine(c, Offset(x, y - arm), Offset(x, y + arm), strokeWidth = 0.75f, blendMode = BlendMode.Plus)
}

/** A quadratic curve written as a cubic, so it does not depend on which Path helper this Compose version has. */
private fun Path.quad(x0: Float, y0: Float, cx: Float, cy: Float, x1: Float, y1: Float) {
    cubicTo(
        x0 + 2f / 3f * (cx - x0), y0 + 2f / 3f * (cy - y0),
        x1 + 2f / 3f * (cx - x1), y1 + 2f / 3f * (cy - y1),
        x1, y1,
    )
}

private fun buildSquircle(p: Path, offset: Float, amp: Float) {
    p.reset()
    for (i in 0..SQ_STEPS) {
        val r = SQ_RADIUS + offset + waveAt(i, amp)
        val x = UX[i] * r
        val y = UY[i] * r
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
}

private fun DrawScope.drawEntity(mo: EntityMotion, ms: Float, path: Path, clip: Path, out: FloatArray) {
    val m = mo.morph
    val jitter = mo.jitter
    val time = mo.time
    val d = density

    val floatX = sin(time * 0.55f) * 2.4f * (1f - m * 0.65f) * ms
    val floatY = cos(time * 0.42f) * 3.2f * (1f - m * 0.55f) * ms
    val shakeX = if (jitter > 0f) sin(time * 34f) * 3.5f * jitter else 0f
    val shakeY = if (jitter > 0f) cos(time * 29f) * 2.5f * jitter else 0f

    val eyeVis = 1f - smoothstep(0.28f, 0.92f, m)
    val sqVis = smoothstep(0.22f, 0.95f, m)
    val edgeWave = (1.15f + jitter * 4.5f) * ms
    WF[0] = cos(time * 1.1f)
    WF[1] = sin(time * 1.1f)
    WF[2] = cos(time * 0.8f)
    WF[3] = sin(time * 0.8f)

    withTransform({
        translate(size.width / 2f + (floatX + shakeX) * d, size.height / 2f + (floatY + shakeY) * d)
        scale(d, d, Offset.Zero)
    }) {
        // A. Particles: orbits around the eye, then the edge of the square.
        val morphP = smoothstep(0.15f, 0.95f, m)
        for (i in 0 until PARTICLES) {
            val p = DUST[i]
            val a = p.angle + mo.phase * p.speed
            val ox = cos(a) * p.rx
            val oy = sin(a) * p.ry
            val ct = cos(p.tilt)
            val st = sin(p.tilt)
            val ex = ox * ct - oy * st
            val ey = ox * st + oy * ct
            squirclePoint(a, SQ_RADIUS + 3f + (i % 5) * 1.4f, time, edgeWave, out)
            val disperse = 1f + jitter * 0.35f
            val px = lerp(ex, out[0], morphP) * disperse
            val py = lerp(ey, out[1], morphP) * disperse
            val twinkle = 0.55f + 0.45f * sin(time * 1.6f + p.phase)
            val alpha = p.alpha * twinkle * (1f - jitter * 0.4f)
            drawCircle(white(alpha), radius = p.size, center = Offset(px, py), blendMode = BlendMode.Plus)
            if (p.star && eyeVis > 0.15f) microFlare(px, py, 5.5f, alpha * 0.55f * eyeVis)
        }

        // B. Ribbons, beams and the core star.
        if (eyeVis > 0.01f) {
            val morphFactor = smoothstep(0.1f, 0.92f, m)
            for ((idx, layer) in LAYERS.withIndex()) {
                val phaseRot = layer.rot + sin(mo.phase * layer.speed + idx) * 0.14f * ms
                val cr = cos(phaseRot)
                val sr = sin(phaseRot)
                path.reset()
                for (s in 0..SQ_STEPS) {
                    val theta = TH[s]
                    val wave = sin(theta * 2f + time * 0.9f + idx) * 4.5f * ms
                    val ox0 = cos(theta) * (layer.rx + wave)
                    val oy0 = sin(theta) * (layer.ry + wave * 0.5f)
                    val ox = ox0 * cr - oy0 * sr
                    val oy = ox0 * sr + oy0 * cr
                    val qr = SQ_RADIUS - idx * 1.2f + waveAt(s, edgeWave)
                    val x = lerp(ox, UX[s] * qr, morphFactor) * (1f + jitter * 0.25f)
                    val y = lerp(oy, UY[s] * qr, morphFactor) * (1f + jitter * 0.25f)
                    if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(
                    path, white(layer.alpha * eyeVis * (1f - jitter * 0.45f)),
                    style = Stroke(width = layer.width, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    blendMode = BlendMode.Plus,
                )
            }

            val corePulse = 1f + 0.08f * sin(time * 1.9f * ms) + mo.flare * 0.45f
            val beamAlpha = (0.34f + mo.flare * 0.35f) * eyeVis * (1f - jitter * 0.6f)
            if (beamAlpha > 0.01f) {
                val v = 118f * corePulse
                val h = 108f * corePulse
                drawLine(
                    Brush.linearGradient(
                        0f to Color.Transparent, 0.5f to white(beamAlpha), 1f to Color.Transparent,
                        start = Offset(0f, -v), end = Offset(0f, v),
                    ),
                    Offset(0f, -v), Offset(0f, v), strokeWidth = 1f, blendMode = BlendMode.Plus,
                )
                drawLine(
                    Brush.linearGradient(
                        0f to Color.Transparent, 0.5f to white(beamAlpha * 0.85f), 1f to Color.Transparent,
                        start = Offset(-h, 0f), end = Offset(h, 0f),
                    ),
                    Offset(-h, 0f), Offset(h, 0f), strokeWidth = 1f, blendMode = BlendMode.Plus,
                )
            }

            val so = 24f * corePulse * (1f - m * 0.5f)
            val si = 5.2f * corePulse * (1f - m * 0.5f)
            val coreAlpha = (0.92f - jitter * 0.5f) * eyeVis
            val haloR = 42f * corePulse
            drawCircle(
                brush = Brush.radialGradient(
                    0f to white(0.55f * coreAlpha), 0.45f to white(0.16f * coreAlpha), 1f to Color.Transparent,
                    center = Offset.Zero, radius = haloR,
                ),
                radius = haloR, center = Offset.Zero, blendMode = BlendMode.Plus,
            )
            path.reset()
            path.moveTo(0f, -so)
            path.quad(0f, -so, si * 0.45f, -si * 0.45f, so * 0.72f, 0f)
            path.quad(so * 0.72f, 0f, si * 0.45f, si * 0.45f, 0f, so)
            path.quad(0f, so, -si * 0.45f, si * 0.45f, -so * 0.72f, 0f)
            path.quad(-so * 0.72f, 0f, -si * 0.45f, -si * 0.45f, 0f, -so)
            path.close()
            drawPath(path, white(coreAlpha), blendMode = BlendMode.Plus)
        }

        // C. The rounded square.
        if (sqVis > 0.01f) {
            buildSquircle(path, -1.5f, edgeWave)
            drawPath(
                path,
                brush = Brush.radialGradient(
                    0f to Color(0f, 0f, 0f, 0.96f * sqVis),
                    0.78f to Color(3 / 255f, 3 / 255f, 3 / 255f, 0.92f * sqVis),
                    1f to Color(14 / 255f, 14 / 255f, 14 / 255f, 0.65f * sqVis),
                    center = Offset.Zero, radius = SQ_RADIUS * 1.15f,
                ),
            )

            if (mo.starVisibility > 0.004f) {
                val envelope = mo.starVisibility * (1f - jitter * 0.85f)
                buildSquircle(clip, -3f, edgeWave)
                clipPath(clip) {
                    for (st in STARS) {
                        val sx = st.baseX + sin(time * st.driftSpeedX * ms + st.phase) * st.driftRx
                        val sy = st.baseY + cos(time * st.driftSpeedY * ms + st.phase * 1.25f) * st.driftRy
                        val twinkle = 0.42f + 0.58f * (0.5f + 0.5f * sin(time * st.twinkleSpeed + st.phase))
                        val a = st.maxAlpha * twinkle * envelope
                        if (a <= 0.004f) continue
                        drawCircle(white(a), radius = st.size, center = Offset(sx, sy), blendMode = BlendMode.Plus)
                        if (st.glint && a > 0.11f) microFlare(sx, sy, st.size * 2.3f, a * 0.5f)
                    }
                }
            }

            val borderAlpha = sqVis * (1f - jitter * 0.55f)
            buildSquircle(path, 0f, edgeWave)
            // Compose has no shadow blur for strokes, so the glow is two soft wide strokes under the crisp line.
            drawPath(path, white(0.10f * borderAlpha), style = Stroke(16f), blendMode = BlendMode.Plus)
            drawPath(path, white(0.18f * borderAlpha), style = Stroke(7f), blendMode = BlendMode.Plus)
            drawPath(path, white(0.34f * borderAlpha), style = Stroke(3.2f), blendMode = BlendMode.Plus)
            drawPath(path, white(0.88f * borderAlpha), style = Stroke(1.35f), blendMode = BlendMode.Plus)

            squirclePoint(time * 0.75f * ms, SQ_RADIUS, time, edgeWave, out)
            microFlare(out[0], out[1], 9f, 0.32f * borderAlpha)
        }
    }
}
