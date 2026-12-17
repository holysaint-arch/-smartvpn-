package app.smartvpn.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** What the ring should show. It follows the real tunnel, never the tap. */
enum class EntityKind { OFF, CONNECTING, CONNECTED, FAILED }

/**
 * The motion of the morphing ring, ported from the design's `updateSimulation`.
 * The design finishes "connecting" on a timer. Here nothing is timed: the ring simply stays in its connecting
 * look until the real state changes to connected.
 */
@Stable
class RingMotion {
    var turbulence by mutableFloatStateOf(0f)
    var curl by mutableFloatStateOf(0f)
    var texture by mutableFloatStateOf(0f)
    var tremor by mutableFloatStateOf(0f)
    var time by mutableFloatStateOf(0f)

    private var lastKind = EntityKind.OFF
    private var leaving = false

    val settled: Boolean
        get() = !leaving && turbulence < 0.004f && curl < 0.004f && texture < 0.004f && tremor < 0.004f

    fun step(dt: Float, kind: EntityKind) {
        time += dt
        if (kind != lastKind) {
            if (kind == EntityKind.FAILED) tremor = 1f
            leaving = kind == EntityKind.OFF && (lastKind == EntityKind.CONNECTED || lastKind == EntityKind.CONNECTING)
            lastKind = kind
        }
        val e = { rate: Float -> min(1f, dt * rate) }
        when (kind) {
            EntityKind.OFF -> {
                if (leaving) {
                    // Closing: a brief ripple that calms down, then the plain circle.
                    turbulence += (0.18f - turbulence) * e(3f)
                    curl += (0f - curl) * e(5f)
                    texture += (0f - texture) * e(4f)
                    if (texture < 0.04f && turbulence < 0.22f) leaving = false
                } else {
                    turbulence += (0f - turbulence) * e(4.5f)
                    curl += (0f - curl) * e(5f)
                    texture += (0f - texture) * e(4.5f)
                }
                tremor += (0f - tremor) * e(3f)
            }
            EntityKind.CONNECTING -> {
                turbulence += (1f - turbulence) * e(2.4f)
                curl += (1f - curl) * e(1.9f)
                texture += (0f - texture) * e(3.5f)
                tremor += (0f - tremor) * e(3f)
            }
            EntityKind.CONNECTED -> {
                turbulence += (0f - turbulence) * e(3.6f)
                curl += (0f - curl) * e(4.2f)
                texture += (1f - texture) * e(2.8f)
                tremor += (0f - tremor) * e(3f)
            }
            EntityKind.FAILED -> {
                tremor = (tremor - dt * 1.35f).coerceAtLeast(0f)
                turbulence += (0f - turbulence) * e(3f)
                curl += (0f - curl) * e(3f)
                texture += (0f - texture) * e(3f)
            }
        }
    }
}

// ----------------------------------------------------------------------------- the ring geometry

private const val SEGMENTS = 240
private const val BASE_R = 96f
private val HARMONICS = intArrayOf(1, 2, 4, 5, 8, 13, 14, 24, 36, 9)
private const val H1 = 0
private const val H2 = 1
private const val H4 = 2
private const val H5 = 3
private const val H8 = 4
private const val H13 = 5
private const val H14 = 6
private const val H24 = 7
private const val H36 = 8
private const val H9 = 9

/**
 * Sine and cosine of k*theta for every point, computed once. A term like sin(5*theta + c) then costs two
 * multiplications per point instead of a call to sin, which keeps 240 points per frame cheap.
 */
private class RingTables {
    val sinK = Array(HARMONICS.size) { FloatArray(SEGMENTS + 1) }
    val cosK = Array(HARMONICS.size) { FloatArray(SEGMENTS + 1) }

    init {
        for (h in HARMONICS.indices) {
            for (i in 0..SEGMENTS) {
                val a = HARMONICS[h] * (i.toFloat() / SEGMENTS) * 2f * PI.toFloat()
                sinK[h][i] = sin(a)
                cosK[h][i] = cos(a)
            }
        }
    }
}

private val HALF_PI = (PI / 2).toFloat()

/**
 * The design's `getRingPoint` for every segment at once. [dTheta], [radius] and [t] let the same code draw the
 * main ring and the ghost filament (which is shifted a little in angle and time).
 */
private fun fillRing(
    tb: RingTables,
    xs: FloatArray,
    ys: FloatArray,
    dTheta: Float,
    radius: Float,
    t: Float,
    turb: Float,
    curl: Float,
    tex: Float,
    tremor: Float,
) {
    // Every term is sin(k*theta + phase); the phase is the same for all points, so its sin and cos are taken once.
    fun cp(k: Int, p: Float) = cos(k * dTheta + p)
    fun sp(k: Int, p: Float) = sin(k * dTheta + p)

    val ovalAmp = 2.2f * (1f - turb * 0.4f) + turb * 7.5f
    val oc = cp(2, -t * 0.48f); val os = sp(2, -t * 0.48f)
    val w5c = cp(5, t * 2.2f); val w5s = sp(5, t * 2.2f)
    val w8c = cp(8, -t * 2.8f + HALF_PI); val w8s = sp(8, -t * 2.8f + HALF_PI)
    val w13c = cp(13, t * 3.6f); val w13s = sp(13, t * 3.6f)
    val f24c = cp(24, t * 3.1f); val f24s = sp(24, t * 3.1f)
    val f36c = cp(36, -t * 2.4f + HALF_PI); val f36s = sp(36, -t * 2.4f + HALF_PI)
    val g9c = cp(9, t * 18f); val g9s = sp(9, t * 18f)
    val g14c = cp(14, -t * 14f + HALF_PI); val g14s = sp(14, -t * 14f + HALF_PI)
    val lpSc = cp(14, t * 2.6f); val lpSs = sp(14, t * 2.6f)               // sin(loopPhase)
    val lpCc = cp(14, t * 2.6f + HALF_PI); val lpCs = sp(14, t * 2.6f + HALF_PI) // cos(loopPhase)
    val enc = cp(4, -t * 1.4f); val ens = sp(4, -t * 1.4f)
    val thC = cos(dTheta); val thS = sin(dTheta)                            // for sin/cos of the shifted angle
    val thCc = cos(dTheta + HALF_PI); val thCs = sin(dTheta + HALF_PI)

    val a5 = 9.5f * turb; val a8 = 6.2f * turb; val a13 = 3.4f * turb
    val a24 = 1.15f * tex; val a36 = 0.75f * tex
    val a9 = 2.6f * tremor; val a14 = 1.5f * tremor
    val doCurl = curl > 0.002f

    for (i in 0..SEGMENTS) {
        val s1 = tb.sinK[H1][i]; val c1 = tb.cosK[H1][i]
        val sinTh = s1 * thC + c1 * thS            // sin(theta + dTheta)
        val cosTh = s1 * thCc + c1 * thCs          // cos(theta + dTheta)
        val oval = (tb.sinK[H2][i] * oc + tb.cosK[H2][i] * os) * ovalAmp
        var r = radius + oval
        if (turb > 0.001f) {
            r += (tb.sinK[H5][i] * w5c + tb.cosK[H5][i] * w5s) * a5
            r += (tb.sinK[H8][i] * w8c + tb.cosK[H8][i] * w8s) * a8
            r += (tb.sinK[H13][i] * w13c + tb.cosK[H13][i] * w13s) * a13
        }
        if (tex > 0.001f) {
            r += (tb.sinK[H24][i] * f24c + tb.cosK[H24][i] * f24s) * a24
            r += (tb.sinK[H36][i] * f36c + tb.cosK[H36][i] * f36s) * a36
        }
        if (tremor > 0.001f) {
            r += (tb.sinK[H9][i] * g9c + tb.cosK[H9][i] * g9s) * a9
            r += (tb.sinK[H14][i] * g14c + tb.cosK[H14][i] * g14s) * a14
        }
        var x = cosTh * r
        var y = sinTh * r
        if (doCurl) {
            val sinLoop = tb.sinK[H14][i] * lpSc + tb.cosK[H14][i] * lpSs
            val cosLoop = tb.sinK[H14][i] * lpCc + tb.cosK[H14][i] * lpCs
            val env = 0.45f + 0.55f * (tb.sinK[H4][i] * enc + tb.cosK[H4][i] * ens)
            val lr = 6.8f * curl * env
            x += cosLoop * lr - sinTh * sinLoop * (lr * 0.45f)
            y += sinLoop * lr + cosTh * sinLoop * (lr * 0.45f)
        }
        xs[i] = x
        ys[i] = y
    }
}

// ----------------------------------------------------------------------------- the composable

/**
 * The morphing ring: the one big tap target on Home. The status text lives inside the ring, as in the design.
 *
 * @param primary the main status word (CONNECTED, CONNECTING, DISCONNECTED, CONNECTION FAILED, PAUSED)
 * @param sub the small line under it (standby, protocol or the failure reason)
 * @param sinceMs when the tunnel came up; while connected the small line shows the live session time instead
 * @param onClick connect or disconnect; the ring always reflects the real tunnel afterwards
 * @param onTryAgain shown only after a failed connection
 */
@Composable
fun MorphingRing(
    kind: EntityKind,
    primary: String,
    sub: String,
    sinceMs: Long,
    description: String,
    onClick: () -> Unit,
    onTryAgain: () -> Unit,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = false,
) {
    val motion = remember { RingMotion() }
    val latest by rememberUpdatedState(kind)
    val reduced by rememberUpdatedState(reducedMotion)
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) {
            val calm = latest == EntityKind.OFF && motion.settled
            // A resting ring needs few frames; an active one needs a smooth rate. Reduced motion lowers both.
            delay(
                when {
                    reduced -> if (calm) 120L else 50L
                    calm -> 80L
                    latest == EntityKind.CONNECTED -> 40L
                    else -> 30L
                },
            )
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
            last = now
            motion.step(dt, latest)
        }
    }

    val dark = LocalPalette.current.dark
    val violet = LocalPalette.current.violet
    val tables = remember { RingTables() }
    val xs = remember { FloatArray(SEGMENTS + 1) }
    val ys = remember { FloatArray(SEGMENTS + 1) }
    val gx = remember { FloatArray(SEGMENTS + 1) }
    val gy = remember { FloatArray(SEGMENTS + 1) }
    val ring = remember { Path() }
    val ghost = remember { Path() }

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
            drawRing(motion, kind, if (reducedMotion) 0.35f else 1f, dark, violet, tables, xs, ys, gx, gy, ring, ghost)
        }
        StatusOverlay(kind = kind, primary = primary, sub = sub, sinceMs = sinceMs, onTryAgain = onTryAgain)
    }
}

@Composable
private fun StatusOverlay(kind: EntityKind, primary: String, sub: String, sinceMs: Long, onTryAgain: () -> Unit) {
    val p = LocalPalette.current
    val dark = p.dark
    val violet = p.violet
    val primaryColor = if (violet) {
        when (kind) {
            EntityKind.CONNECTED -> Color.White
            EntityKind.CONNECTING -> Color(0xFFE4DCFF)
            EntityKind.FAILED -> Color(0xFFB7A9D6)
            EntityKind.OFF -> Color(0xFF9186AB)
        }
    } else if (dark) {
        when (kind) {
            EntityKind.CONNECTED -> Color.White
            EntityKind.CONNECTING -> Color(0xFFE2E2E2)
            EntityKind.FAILED -> Color(0xFFB8B8B8)
            EntityKind.OFF -> Color(0xFF888888)
        }
    } else {
        when (kind) {
            EntityKind.CONNECTED -> Color(0xFF0A0A0A)
            EntityKind.CONNECTING -> Color(0xFF242424)
            EntityKind.FAILED -> Color(0xFF4A4A4A)
            EntityKind.OFF -> Color(0xFF6E6E6E)
        }
    }
    // The soft pulse and the progress sweep exist only while connecting, so a resting screen runs no animation.
    val pulse = if (kind == EntityKind.CONNECTING) {
        val tr = rememberInfiniteTransition(label = "pulse")
        val a by tr.animateFloat(0.55f, 1f, infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Reverse), label = "a")
        a
    } else 1f
    val sweep = if (kind == EntityKind.CONNECTING) {
        val tr = rememberInfiniteTransition(label = "sweep")
        val s by tr.animateFloat(-1.2f, 2.6f, infiniteRepeatable(tween(1350, easing = LinearEasing)), label = "s")
        s
    } else 0f

    Column(
        modifier = Modifier.size(200.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Text(
            primary,
            color = primaryColor,
            fontSize = 12.5.sp,
            fontWeight = if (kind == EntityKind.CONNECTED) FontWeight.Medium else FontWeight.Normal,
            letterSpacing = if (kind == EntityKind.FAILED) 2.5.sp else 3.2.sp,
            maxLines = 1,
            modifier = Modifier.graphicsLayer { alpha = pulse },
            style = LocalTextStyle.current.copy(
                shadow = if (kind == EntityKind.CONNECTED && dark) Shadow((if (violet) Color(0xFFA78BFA) else Color.White).copy(alpha = if (violet) 0.5f else 0.32f), Offset.Zero, 18f) else null,
            ),
        )
        if (kind == EntityKind.CONNECTING) {
            Box(
                Modifier
                    .padding(top = 9.dp)
                    .width(68.dp)
                    .height(1.5.dp)
                    .clip(CircleShape)
                    .background(p.lineBase.copy(alpha = if (dark) 0.12f else 0.10f)),
            ) {
                Box(
                    Modifier
                        .width(31.dp)
                        .height(1.5.dp)
                        .graphicsLayer { translationX = sweep * 31.dp.toPx() }
                        .background(Brush.horizontalGradient(listOf(Color.Transparent, (if (violet) Color(0xFFC4B5FD) else if (dark) Color.White else Color(0xFF0A0A0A)).copy(alpha = 0.85f), Color.Transparent))),
                )
            }
        }
        // Only this small piece recomposes every second, and only while a tunnel is up.
        val subText = if (kind == EntityKind.CONNECTED && sinceMs > 0L) sessionText(sinceMs) else sub
        Text(
            subText,
            color = if (violet) Color(0xFF9186AB) else if (dark) Color(0xFF7D7D7D) else Color(0xFF7A7A7A),
            fontSize = 10.sp,
            letterSpacing = 1.8.sp,
            maxLines = 1,
            modifier = Modifier.padding(top = 7.dp),
        )
        if (kind == EntityKind.FAILED) {
            Text(
                "TRY AGAIN",
                color = if (violet) Color(0xFFE4DCFF) else if (dark) Color(0xFFD4D4D4) else Color(0xFF1F1F1F),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 2.1.sp,
                modifier = Modifier
                    .padding(top = 11.dp)
                    .clip(CircleShape)
                    .background(p.lineBase.copy(alpha = if (dark) 0.06f else 0.04f))
                    .border(1.dp, p.lineBase.copy(alpha = 0.22f), CircleShape)
                    .clickable(role = Role.Button, onClick = onTryAgain)
                    .padding(horizontal = 15.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun sessionText(since: Long): String {
    val now by produceState(System.currentTimeMillis(), since) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1000)
        }
    }
    return uptimeText(since, now)
}

// ----------------------------------------------------------------------------- the drawing

private fun DrawScope.drawRing(
    m: RingMotion,
    kind: EntityKind,
    motionScale: Float,
    dark: Boolean,
    violet: Boolean,
    tb: RingTables,
    xs: FloatArray,
    ys: FloatArray,
    gx: FloatArray,
    gy: FloatArray,
    ring: Path,
    ghost: Path,
) {
    val t = m.time
    val turb = m.turbulence * motionScale
    val curl = m.curl * motionScale
    val tex = m.texture * motionScale
    val tremor = m.tremor * motionScale
    val unit = size.minDimension / 268f

    fillRing(tb, xs, ys, 0f, BASE_R, t, turb, curl, tex, tremor)

    val brightness = when (kind) {
        EntityKind.CONNECTED -> 1f
        EntityKind.CONNECTING -> 0.92f
        EntityKind.FAILED -> 0.56f
        EntityKind.OFF -> 0.74f
    }
    val specular = when (kind) {
        EntityKind.CONNECTED -> t * 0.35f * motionScale
        EntityKind.CONNECTING -> t * 1.45f * motionScale
        else -> -0.65f
    }
    // Dark mode paints light onto black (added together); light mode paints ink onto white (laid over it).
    val halo = if (dark) {
        when (kind) {
            EntityKind.CONNECTED -> 0.24f
            EntityKind.CONNECTING -> 0.20f
            EntityKind.FAILED -> 0.06f
            EntityKind.OFF -> 0.11f
        }
    } else {
        when (kind) {
            EntityKind.CONNECTED -> 0.14f
            EntityKind.CONNECTING -> 0.12f
            EntityKind.FAILED -> 0.04f
            EntityKind.OFF -> 0.07f
        }
    }
    val blend = if (dark) BlendMode.Plus else BlendMode.SrcOver
    val haloColor = if (violet) Color(0xFF8B5CF6) else if (dark) Color.White else Color(0xFF0C0C0E)
    val ghostColor = if (violet) Color(0xFFA78BFA) else if (dark) Color(0xFFDCE1E8) else Color(0xFF3C3E44)
    val rimColor = if (violet) Color(0xFFEDE9FE) else if (dark) Color(0xFFF5F7FA) else Color(0xFF0E0E12)
    val rimBase = if (dark) 0.16f else 0.20f
    val rimGain = if (dark) 0.84f else 0.76f
    val rimCap = if (dark) 1f else 0.96f

    withTransform({
        translate(size.width / 2f, size.height / 2f)
        scale(unit, unit, pivot = Offset.Zero)
    }) {
        // The disc behind the status text: dark smoked glass, or pale frosted alabaster.
        val discCenter = if (violet) Color(0xE11E1338) else if (dark) Color(0xDB0C0C0C) else Color(0xE0FFFFFF)
        val discEdge = if (violet) Color(0xF007050D) else if (dark) Color(0xEB050505) else Color(0xEBF4F2ED)
        drawCircle(
            brush = Brush.radialGradient(
                0f to discCenter,
                0.75f to discEdge,
                1f to Color.Transparent,
                center = Offset.Zero,
                radius = BASE_R + 6f,
            ),
            radius = BASE_R + 6f,
        )
        val disc = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset.Zero, BASE_R - 2f)) }
        clipPath(disc) {
            drawRect(
                brush = Brush.linearGradient(
                    0f to (if (violet) Color(0xFFEDE9FE) else Color.White).copy(alpha = if (violet) 0.08f else if (dark) 0.045f else 0.85f),
                    0.48f to (if (violet) Color(0xFFA78BFA) else Color.White).copy(alpha = if (violet) 0.025f else if (dark) 0.012f else 0.25f),
                    0.49f to Color.Transparent,
                    1f to Color.Transparent,
                    start = Offset(-BASE_R, -BASE_R),
                    end = Offset(BASE_R * 0.6f, BASE_R * 0.6f),
                ),
                topLeft = Offset(-BASE_R, -BASE_R),
                size = androidx.compose.ui.geometry.Size(BASE_R * 2f, BASE_R * 2f),
            )
        }

        ring.rewind()
        ring.moveTo(xs[0], ys[0])
        for (i in 1 until SEGMENTS) ring.lineTo(xs[i], ys[i])
        ring.close()

        // Pass 1: soft halo (a wide faint stroke under a narrower one stands in for the design's shadow blur).
        val haloWidth = if (kind == EntityKind.CONNECTED) 5.5f else 4.2f
        drawPath(ring, haloColor.copy(alpha = halo * 0.45f), style = Stroke(haloWidth + 7f, join = StrokeJoin.Round), blendMode = blend)
        drawPath(ring, haloColor.copy(alpha = halo), style = Stroke(haloWidth, join = StrokeJoin.Round), blendMode = blend)

        // Pass 2: the ghost filament that gives depth while connecting and connected.
        if (m.turbulence > 0.03f || m.texture > 0.05f) {
            val ghostAlpha = if (dark) (m.turbulence * 0.28f + m.texture * 0.22f).coerceIn(0f, 1f)
            else (m.turbulence * 0.24f + m.texture * 0.18f).coerceIn(0f, 1f)
            fillRing(tb, gx, gy, 0.12f, BASE_R - 1.5f, t - 0.18f, turb, curl, tex, tremor)
            ghost.rewind()
            ghost.moveTo(gx[0], gy[0])
            for (i in 1 until SEGMENTS) ghost.lineTo(gx[i], gy[i])
            ghost.close()
            drawPath(ghost, ghostColor.copy(alpha = ghostAlpha), style = Stroke(1.05f, join = StrokeJoin.Round), blendMode = blend)
        }

        // Pass 3: the metallic rim. Brightness and thickness follow two bright arcs that travel around the ring.
        for (i in 0 until SEGMENTS) {
            val theta = i.toFloat() / SEGMENTS * 2f * PI.toFloat()
            val dual = abs(cos(theta - specular)).pow(2.2f)
            val secondary = abs(cos(theta - specular + 1.15f)).pow(4f) * 0.35f
            val shimmer = if (kind == EntityKind.CONNECTED) 0.85f + 0.15f * sin(theta * 18f + t * 2.5f) else 1f
            val lum = ((rimBase + rimGain * (dual + secondary)) * brightness * shimmer).coerceIn(0f, rimCap)
            val width = when (kind) {
                EntityKind.CONNECTED -> 1.35f + dual * 1.15f
                EntityKind.CONNECTING -> 1.15f + dual * 0.95f
                else -> 1.05f + dual * 0.95f
            }
            drawLine(
                color = rimColor.copy(alpha = lum),
                start = Offset(xs[i], ys[i]),
                end = Offset(xs[i + 1], ys[i + 1]),
                strokeWidth = width,
                cap = StrokeCap.Round,
                blendMode = blend,
            )
        }
    }
}
