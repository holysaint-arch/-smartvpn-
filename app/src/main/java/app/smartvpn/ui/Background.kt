package app.smartvpn.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private class Ribbon(
    val colors: List<Color>,
    val width: Float,
    val speed: Float,
    val phase: Float,
    val yStart: Float,
    val yEnd: Float,
    val ampX: Float,
    val ampY: Float,
)

private fun c(r: Int, g: Int, b: Int, a: Float) = Color(r / 255f, g / 255f, b / 255f, a)

/** Three wide, soft ribbons (blurred about 14), and two thin bright cores (blurred about 3.5). The numbers are the HTML design's. */
private val SOFT = listOf(
    Ribbon(listOf(c(56, 189, 248, 0f), c(56, 189, 248, .75f), c(255, 255, 255, .92f), c(139, 92, 246, .72f), c(56, 189, 248, 0f)), 34f, .0055f, .2f, .06f, .86f, .42f, .22f),
    Ribbon(listOf(c(251, 146, 60, 0f), c(249, 115, 22, .78f), c(255, 237, 213, .90f), c(236, 72, 153, .65f), c(251, 146, 60, 0f)), 30f, .0048f, 1.9f, .18f, .94f, .46f, .25f),
    Ribbon(listOf(c(168, 85, 247, 0f), c(139, 92, 246, .75f), c(224, 242, 254, .88f), c(59, 130, 246, .72f), c(168, 85, 247, 0f)), 28f, .0062f, 3.4f, .12f, .78f, .38f, .26f),
)
private val CORES = listOf(
    Ribbon(listOf(c(255, 255, 255, 0f), c(125, 211, 252, .85f), c(255, 255, 255, .96f), c(253, 186, 116, .82f), c(255, 255, 255, 0f)), 10f, .0055f, .22f, .06f, .86f, .42f, .22f),
    Ribbon(listOf(c(255, 255, 255, 0f), c(251, 146, 60, .82f), c(255, 255, 255, .95f), c(192, 132, 252, .78f), c(255, 255, 255, 0f)), 8f, .0048f, 1.92f, .18f, .94f, .46f, .25f),
)
private val STOPS = floatArrayOf(0f, .26f, .52f, .78f, 1f)

/**
 * The page behind everything: slowly drifting light ribbons on near-black, with a dark vignette.
 * [targetIntensity] follows the real tunnel state (1 connected, 1.25 connecting, 0.42 otherwise) and eases.
 *
 * Battery: the ribbons move at about 30 frames per second while connected and about 15 otherwise; nothing runs
 * while the app is in the background. The blur uses the system's blur effect (Android 12 and newer); on older phones
 * the ribbons are drawn sharp.
 */
@Composable
fun IridescentBackground(targetIntensity: Float, modifier: Modifier = Modifier) {
    var time by remember { mutableFloatStateOf(0f) }
    var intensity by remember { mutableFloatStateOf(targetIntensity) }
    val target by rememberUpdatedState(targetIntensity)

    LaunchedEffect(Unit) {
        var last = androidx.compose.runtime.withFrameNanos { it }
        while (true) {
            delay(if (target > 0.9f) 30L else 60L)
            val now = androidx.compose.runtime.withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.2f)
            last = now
            // The HTML eases 3.5% per frame and advances 0.006 * (0.35 + 0.65 * intensity) per frame at 60 fps.
            intensity += (target - intensity) * (1f - 0.965f.pow(dt * 60f))
            time += dt * 60f * 0.006f * (0.35f + 0.65f * intensity)
        }
    }

    Box(modifier = modifier.fillMaxSize().background(Color(0xFF050507))) {
        Canvas(Modifier.fillMaxSize().blur(14.dp, BlurredEdgeTreatment.Unbounded)) {
            SOFT.forEach { drawRibbon(it, time, 0.88f * intensity) }
        }
        Canvas(Modifier.fillMaxSize().blur(22.dp, BlurredEdgeTreatment.Unbounded)) { drawLoop(time, 0.72f * intensity) }
        Canvas(Modifier.fillMaxSize().blur(3.5.dp, BlurredEdgeTreatment.Unbounded)) {
            CORES.forEach { drawRibbon(it, time, 0.88f * intensity) }
        }
        // A dark vignette keeps the edges calm and the text readable.
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.45f)
            val far = sqrt((size.width * 0.5f) * (size.width * 0.5f) + (size.height * 0.55f) * (size.height * 0.55f))
            drawRect(
                brush = Brush.radialGradient(
                    0f to Color.Transparent,
                    0.35f to Color.Transparent,
                    1f to Color(3 / 255f, 3 / 255f, 5 / 255f, 0.52f),
                    center = center,
                    radius = far,
                ),
            )
        }
    }
}

private fun DrawScope.drawRibbon(r: Ribbon, time: Float, alpha: Float) {
    val w = size.width
    val h = size.height
    val t = time * (r.speed / 0.0055f) + r.phase
    val x0 = -w * 0.18f
    val y0 = h * r.yStart + sin(t) * h * 0.08f
    val x3 = w * 1.18f
    val y3 = h * r.yEnd + cos(t * 0.95f) * h * 0.08f
    val path = Path().apply {
        moveTo(x0, y0)
        cubicTo(
            w * (0.25f + cos(t * 0.9f) * r.ampX), h * (0.35f + sin(t * 1.1f) * r.ampY),
            w * (0.75f - sin(t * 0.85f) * r.ampX), h * (0.65f - cos(t * 1.05f) * r.ampY),
            x3, y3,
        )
    }
    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colorStops = Array(5) { STOPS[it] to r.colors[it] },
            start = Offset(x0, y0),
            end = Offset(x3, y3),
        ),
        alpha = min(1f, max(0f, alpha)),
        style = Stroke(width = r.width.dp.toPx(), cap = StrokeCap.Round),
        blendMode = BlendMode.Screen,
    )
}

/** The wide diagonal loop that adds a second sweep of color. */
private fun DrawScope.drawLoop(time: Float, alpha: Float) {
    val w = size.width
    val h = size.height
    val t = time * 0.85f
    val path = Path().apply {
        moveTo(w * 0.95f, -h * 0.05f)
        cubicTo(
            w * (0.15f + sin(t) * 0.25f), h * 0.35f,
            w * (0.85f + cos(t) * 0.25f), h * 0.65f,
            w * 0.05f, h * 1.05f,
        )
    }
    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0f to c(56, 189, 248, 0f),
                0.35f to c(99, 102, 241, .65f),
                0.55f to c(255, 255, 255, .85f),
                0.75f to c(251, 146, 60, .72f),
                1f to c(251, 146, 60, 0f),
            ),
            start = Offset(0f, h * 0.15f),
            end = Offset(w, h * 0.85f),
        ),
        alpha = min(1f, max(0f, alpha)),
        style = Stroke(width = 42.dp.toPx()),
        blendMode = BlendMode.Screen,
    )
}
