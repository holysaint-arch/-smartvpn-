package app.smartvpn.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Light that spreads over the whole screen when the eye opens:
 * warm sunlight on the white theme, cool moonlight on the dark theme.
 */
@Composable
fun LightBackdrop(open: Float, center: Offset, dark: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "light")
    val turn by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(90_000, easing = LinearEasing), RepeatMode.Restart),
        label = "turn",
    )
    val breathe by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3200), RepeatMode.Reverse),
        label = "breathe",
    )
    Canvas(modifier = modifier.fillMaxSize()) {
        if (open <= 0.01f || center == Offset.Zero) return@Canvas
        val maxR = hypot(size.width, size.height)
        val r = maxR * (0.12f + 0.98f * open) * (0.97f + 0.03f * breathe)
        val core = if (dark) Color(0xFFCFE0FF) else Color(0xFFFFC93C)
        val a = (if (dark) 0.40f else 0.70f) * open * breathe
        drawCircle(
            brush = Brush.radialGradient(
                0f to core.copy(alpha = a),
                0.35f to core.copy(alpha = a * 0.55f),
                0.7f to core.copy(alpha = a * 0.16f),
                1f to Color.Transparent,
                center = center,
                radius = r,
            ),
            radius = r,
            center = center,
        )
        if (!dark) {
            // sun rays
            rotate(degrees = turn, pivot = center) {
                val count = 16
                val ray = Path()
                repeat(count) { i ->
                    val angle = i * (2 * PI / count)
                    val half = 0.055
                    ray.reset()
                    ray.moveTo(center.x, center.y)
                    ray.lineTo(center.x + (r * cos(angle - half)).toFloat(), center.y + (r * sin(angle - half)).toFloat())
                    ray.lineTo(center.x + (r * cos(angle + half)).toFloat(), center.y + (r * sin(angle + half)).toFloat())
                    ray.close()
                    drawPath(
                        ray,
                        brush = Brush.radialGradient(
                            0f to Color(0xFFFFD54F).copy(alpha = 0.34f * open),
                            1f to Color.Transparent,
                            center = center,
                            radius = r,
                        ),
                    )
                }
            }
        } else {
            // moonlight: soft rings
            for (k in 1..3) {
                drawCircle(
                    color = Color(0xFFDDE8FF).copy(alpha = 0.10f * open / k),
                    radius = r * (0.28f * k),
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }
        }
    }
}

/**
 * The connect button: a closed eye. [open] 0 = closed, 1 = fully open.
 * [look] (-1..1) moves the pupil sideways (the eye "searches" while connecting).
 */
@Composable
fun EyeButton(open: Float, look: Float, dark: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2
        val cy = size.height / 2
        val halfW = size.width * 0.42f
        val h = size.width * 0.27f
        val closedBulge = h * 0.36f
        val up = cy + closedBulge * (1 - open) - h * 1.45f * open
        val low = cy + closedBulge * (1 - open) + h * 1.30f * open

        val x0 = cx - halfW
        val x1 = cx - halfW * 0.45f
        val x2 = cx + halfW * 0.45f
        val x3 = cx + halfW
        val eye = Path().apply {
            moveTo(x0, cy)
            cubicTo(x1, up, x2, up, x3, cy)
            cubicTo(x2, low, x1, low, x0, cy)
            close()
        }

        val line = if (dark) Color.White else Color(0xFF1E293B)

        // --- the open eye (clipped to the lids) ---
        if (open > 0.02f) {
            val sclera = if (dark) Color(0xFF0C1630) else Color.White
            drawPath(eye, color = sclera.copy(alpha = open))
            clipPath(eye) {
                val irisR = h * 0.98f
                val ix = cx + look * halfW * 0.22f
                val iy = cy
                val c1 = if (dark) Color(0xFFF2F7FF) else Color(0xFFFFF1B8)
                val c2 = if (dark) Color(0xFF8FB4FF) else Color(0xFFFFB300)
                val c3 = if (dark) Color(0xFF2B3C8F) else Color(0xFFB45309)
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to c1, 0.4f to c2, 0.85f to c3, 1f to c3.copy(alpha = 0.9f),
                        center = Offset(ix - irisR * 0.2f, iy - irisR * 0.25f),
                        radius = irisR * 1.3f,
                    ),
                    radius = irisR,
                    center = Offset(ix, iy),
                )
                drawCircle(color = Color(0xFF050816), radius = irisR * 0.40f, center = Offset(ix, iy))
                drawCircle(color = Color.White.copy(alpha = 0.9f), radius = irisR * 0.16f, center = Offset(ix - irisR * 0.34f, iy - irisR * 0.34f))
                drawCircle(color = Color.White.copy(alpha = 0.55f), radius = irisR * 0.07f, center = Offset(ix + irisR * 0.28f, iy + irisR * 0.30f))
            }
        }

        // --- lashes on the closed lid ---
        val lashAlpha = (1f - open * 1.6f).coerceIn(0f, 1f)
        if (lashAlpha > 0f) {
            val lashLen = h * 0.30f
            for (i in 1..5) {
                val t = i / 6f
                val mt = 1 - t
                val x = mt * mt * mt * x0 + 3 * mt * mt * t * x1 + 3 * mt * t * t * x2 + t * t * t * x3
                val y = cy + closedBulge * (3 * t * mt)
                val spread = (t - 0.5f) * 2f
                drawLine(
                    color = line.copy(alpha = lashAlpha),
                    start = Offset(x, y),
                    end = Offset(x + spread * lashLen * 0.7f, y + lashLen),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }

        // --- outline: white neon on dark, ink on white ---
        if (dark) {
            drawPath(eye, color = line.copy(alpha = 0.07f), style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round))
            drawPath(eye, color = line.copy(alpha = 0.16f), style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round))
            drawPath(eye, color = line.copy(alpha = 0.40f), style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round))
            drawPath(eye, color = line, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        } else {
            drawPath(eye, color = Color(0x22000000), style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round))
            drawPath(eye, color = line, style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

/** Convenience for drawing code that needs the eye's centre. */
@Suppress("unused")
private fun DrawScope.centerOf(): Offset = Offset(size.width / 2, size.height / 2)
