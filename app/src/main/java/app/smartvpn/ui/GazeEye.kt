package app.smartvpn.ui

import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.smartvpn.data.AppTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The eye on the home screen. An almond shape with pointed corners, drawn with paths.
 *
 * - [openness] is the target: 0 = closed (off, connecting, failed, paused), 1 = open (connected).
 *   The eye animates there in about 900 ms.
 * - [connecting] keeps the eye closed but makes the lid line pulse.
 * - Colors come only from [palette], so a theme change shows at once.
 *
 * One infinite transition (14 s per turn) drives every smoke wisp, the gaze drift and the pulse.
 * All of them use whole-number multiples of that phase, so the loop has no jump.
 */
@Composable
fun GazeEye(
    openness: Float,
    connecting: Boolean,
    palette: Palette,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit = {},
) {
    val open by animateFloatAsState(
        targetValue = openness.coerceIn(0f, 1f),
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "eyeOpen",
    )
    val phase = rememberEyePhase()
    val tones = remember(palette) { smokeTones(palette) }
    val almond = remember { Path() }
    val lid = lidColor(palette)
    val description = if (openness > 0.5f || connecting) "Disconnect" else "Connect"

    Canvas(
        modifier = modifier
            .size(300.dp, 150.dp)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = description,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = description },
    ) {
        // State is read here, in the draw phase, so animation frames redraw without recomposing.
        drawEye(open, connecting, phase.value, palette, tones, lid, almond)
    }
}

/** Phase 0..2*PI over 14 s. Frozen when the user turned animations off. */
@Composable
private fun rememberEyePhase(): State<Float> {
    val context = LocalContext.current
    val still = remember {
        try {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        } catch (e: Exception) {
            false
        }
    }
    if (still) return remember { mutableStateOf(1.2f) }
    val transition = rememberInfiniteTransition(label = "eye")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(14_000, easing = LinearEasing), RepeatMode.Restart),
        label = "eyePhase",
    )
}

private fun lidColor(p: Palette): Color = when (p.theme) {
    AppTheme.SARA -> p.glow
    else -> p.highlight
}

/** Five smoke colors, back to front, taken from the palette. */
private fun smokeTones(p: Palette): List<Color> = listOf(p.glow, p.backgroundGlow, p.glowSecondary, p.backgroundGlow, p.highlight)

private class Wisp(
    val ax: Float,
    val ay: Float,
    val radius: Float,
    val squash: Float,
    val turns: Int,
    val offset: Float,
    val tilt: Float,
    val alpha: Float,
)

private val Wisps = arrayOf(
    Wisp(ax = 0.16f, ay = 0.20f, radius = 0.38f, squash = 0.38f, turns = 1, offset = 0.0f, tilt = -12f, alpha = 0.55f),
    Wisp(ax = 0.22f, ay = 0.26f, radius = 0.32f, squash = 0.36f, turns = -1, offset = 2.1f, tilt = 10f, alpha = 0.60f),
    Wisp(ax = 0.12f, ay = 0.12f, radius = 0.26f, squash = 0.50f, turns = 2, offset = 4.0f, tilt = 25f, alpha = 0.40f),
    Wisp(ax = 0.26f, ay = 0.30f, radius = 0.38f, squash = 0.30f, turns = -2, offset = 1.0f, tilt = -20f, alpha = 0.65f),
    Wisp(ax = 0.18f, ay = 0.22f, radius = 0.30f, squash = 0.40f, turns = 1, offset = 3.3f, tilt = 5f, alpha = 0.30f),
)

private const val CornerPull = 0.34f // how far from the center the lid control points sit (share of half width)
private val LashT = floatArrayOf(0.18f, 0.34f, 0.50f, 0.66f, 0.82f)

private fun DrawScope.drawWisp(wisp: Wisp, color: Color, phase: Float, level: Float, reach: Float) {
    val w = size.width
    val h = size.height
    val angle = wisp.turns * phase + wisp.offset
    val c = Offset(
        w / 2f + wisp.ax * w * reach * cos(angle),
        h / 2f + wisp.ay * h * reach * sin(angle),
    )
    val r = wisp.radius * w
    val a = (wisp.alpha * level).coerceIn(0f, 1f)
    withTransform({
        rotate(wisp.tilt, c)
        scale(1f, wisp.squash, c)
    }) {
        drawCircle(
            brush = Brush.radialGradient(
                0f to color.copy(alpha = a),
                0.5f to color.copy(alpha = a * 0.35f),
                1f to Color.Transparent,
                center = c,
                radius = r,
            ),
            radius = r,
            center = c,
        )
    }
}

private fun bezier(p0: Offset, p1: Offset, p2: Offset, p3: Offset, t: Float): Offset {
    val u = 1f - t
    val a = u * u * u
    val b = 3f * u * u * t
    val c = 3f * u * t * t
    val d = t * t * t
    return Offset(
        a * p0.x + b * p1.x + c * p2.x + d * p3.x,
        a * p0.y + b * p1.y + c * p2.y + d * p3.y,
    )
}

private fun bezierTangent(p0: Offset, p1: Offset, p2: Offset, p3: Offset, t: Float): Offset {
    val u = 1f - t
    val a = 3f * u * u
    val b = 6f * u * t
    val c = 3f * t * t
    return Offset(
        a * (p1.x - p0.x) + b * (p2.x - p1.x) + c * (p3.x - p2.x),
        a * (p1.y - p0.y) + b * (p2.y - p1.y) + c * (p3.y - p2.y),
    )
}

private fun DrawScope.drawEye(
    open: Float,
    connecting: Boolean,
    phase: Float,
    p: Palette,
    tones: List<Color>,
    lid: Color,
    almond: Path,
) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val cy = h / 2f
    val dp = 1.dp.toPx()

    // ---- geometry. Half width a; open half height is a/3, so the open eye is 3:1.
    val a = w * 0.46f
    val halfOpen = a / 3f
    val control = halfOpen / 0.75f // a cubic peaks at 0.75 of its control offset
    val sag = a * 0.16f // closed lid hangs a little below the center line
    val upper = lerpF(sag, -control, open)
    val lower = lerpF(sag, control, open)
    val left = Offset(cx - a, cy)
    val right = Offset(cx + a, cy)

    almond.reset()
    almond.moveTo(left.x, left.y)
    almond.cubicTo(cx - a * CornerPull, cy + upper, cx + a * CornerPull, cy + upper, right.x, right.y)
    almond.cubicTo(cx + a * CornerPull, cy + lower, cx - a * CornerPull, cy + lower, left.x, left.y)
    almond.close()

    val pulse = if (connecting) 0.5f + 0.5f * sin(phase * 8f) else 0f
    val level = 0.30f + 0.45f * open + (if (connecting) 0.12f else 0f)
    val reach = 0.85f + 0.30f * open

    // ---- soft light behind the eye, only once it is open
    if (open > 0.01f) {
        drawCircle(
            brush = Brush.radialGradient(
                0f to p.glow.copy(alpha = 0.22f * open),
                1f to Color.Transparent,
                center = Offset(cx, cy),
                radius = w * 0.55f,
            ),
            radius = w * 0.55f,
            center = Offset(cx, cy),
        )
    }

    // ---- smoke behind the eye
    for (i in 0 until 4) drawWisp(Wisps[i], tones[i], phase, level, reach)

    // ---- the eye
    if (open > 0.02f) {
        drawPath(
            almond,
            brush = Brush.radialGradient(
                0f to p.surfaceHigh,
                1f to p.background,
                center = Offset(cx, cy),
                radius = a,
            ),
        )
        val gaze = a * 0.03f * sin(phase) * open
        val ic = Offset(cx + gaze, cy)
        val r = halfOpen * 0.94f
        clipPath(almond) {
            // iris: glow in the middle, secondary color outside, background at the rim
            drawCircle(
                brush = Brush.radialGradient(
                    0f to p.glow,
                    0.50f to p.glow,
                    0.84f to p.glowSecondary,
                    1f to p.background,
                    center = ic,
                    radius = r,
                ),
                radius = r,
                center = ic,
            )
            // small bright core around the pupil
            drawCircle(
                brush = Brush.radialGradient(
                    0f to p.highlight.copy(alpha = 0.95f),
                    1f to Color.Transparent,
                    center = ic,
                    radius = r * 0.52f,
                ),
                radius = r * 0.52f,
                center = ic,
            )
            // round pupil
            drawCircle(color = p.background, radius = r * 0.27f, center = ic)
            drawCircle(
                color = p.highlight.copy(alpha = 0.75f),
                radius = r * 0.27f,
                center = ic,
                style = Stroke(width = 1.dp.toPx()),
            )
            // thin crisp specular highlight: a short arc and a dot, upper left
            val arcR = r * 0.74f
            drawArc(
                color = p.text.copy(alpha = 0.9f),
                startAngle = 200f,
                sweepAngle = 38f,
                useCenter = false,
                topLeft = Offset(ic.x - arcR, ic.y - arcR),
                size = Size(arcR * 2f, arcR * 2f),
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
            )
            drawCircle(color = p.text.copy(alpha = 0.9f), radius = 1.5.dp.toPx(), center = Offset(ic.x - r * 0.55f, ic.y - r * 0.50f))
            // the upper lid shades the top of the eye
            drawRect(
                brush = Brush.verticalGradient(
                    0f to p.background.copy(alpha = 0.65f),
                    1f to Color.Transparent,
                    startY = cy - halfOpen * open,
                    endY = cy + halfOpen * 0.2f,
                ),
                topLeft = Offset(cx - a, cy - halfOpen * 1.2f),
                size = Size(a * 2f, halfOpen * 1.4f),
            )
        }
    }

    // ---- lid line
    val lidColor = if (connecting) lerpColor(lid, p.glow, 1f - pulse) else lid
    if (connecting) {
        drawPath(
            almond,
            color = p.glow.copy(alpha = 0.10f + 0.22f * pulse),
            style = Stroke(width = 10.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round),
        )
    }
    drawPath(
        almond,
        color = lidColor,
        style = Stroke(width = (3.5f + 1.0f * pulse) * dp, join = StrokeJoin.Miter, miter = 6f, cap = StrokeCap.Round),
    )

    // ---- lashes under the closed lid, fading as the eye opens
    val closed = 1f - open
    if (closed > 0.02f) {
        val p0 = left
        val p1 = Offset(cx - a * CornerPull, cy + lower)
        val p2 = Offset(cx + a * CornerPull, cy + lower)
        val p3 = right
        for (t in LashT) {
            val pt = bezier(p0, p1, p2, p3, t)
            val tan = bezierTangent(p0, p1, p2, p3, t)
            val len = sqrt(tan.x * tan.x + tan.y * tan.y).coerceAtLeast(0.001f)
            var nx = -tan.y / len
            var ny = tan.x / len
            if (ny < 0f) {
                nx = -nx
                ny = -ny
            }
            nx += (t - 0.5f) * 0.9f // fan outward from the middle
            val nl = sqrt(nx * nx + ny * ny)
            nx /= nl
            ny /= nl
            val lash = (11f - 8f * kotlin.math.abs(t - 0.5f)) * dp
            drawLine(
                color = lid.copy(alpha = 0.85f * closed),
                start = pt,
                end = Offset(pt.x + nx * lash, pt.y + ny * lash),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }

    // ---- one wisp in front, very light
    drawWisp(Wisps[4], tones[4], phase, level * 0.6f, reach)
}

private fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun lerpColor(a: Color, b: Color, t: Float): Color = mix(a, b, t.coerceIn(0f, 1f))
