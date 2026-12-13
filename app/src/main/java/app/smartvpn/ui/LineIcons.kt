package app.smartvpn.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp

/**
 * One stroke of an icon, in a 24 x 24 box. [dash] is an on/off pattern in the same units (a dashed circle).
 */
class IconStroke(val d: String, val dash: FloatArray? = null)

/** A circle as path data, starting at 3 o'clock and going clockwise. */
private fun circle(cx: Float, cy: Float, r: Float): String =
    "M${cx + r} ${cy}a$r $r 0 1 1 ${-2 * r} 0a$r $r 0 1 1 ${2 * r} 0"

/** The icons of the Signal design, as thin strokes with round caps. */
object LineIcons {
    val Profile = listOf(
        IconStroke(circle(12f, 8.5f, 3.5f)),
        IconStroke("M5.5 19.5c1.4-3.1 4-4.5 6.5-4.5s5.1 1.4 6.5 4.5"),
    )

    val Gear = listOf(
        IconStroke(circle(12f, 12f, 3f)),
        IconStroke(
            "M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 " +
                "1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1" +
                "-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09A1.65 1.65 0 0 0 4.6 9" +
                "a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51" +
                "V3a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06" +
                "a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z",
        ),
    )

    /** Eternal: two dashed rings. */
    val Eternal = listOf(
        IconStroke(circle(12f, 12f, 8.5f), floatArrayOf(36f, 16f)),
        IconStroke(circle(12f, 12f, 4.5f), floatArrayOf(18f, 10f)),
    )

    /** Locations: a globe. */
    val Globe = listOf(
        IconStroke(circle(12f, 12f, 9f)),
        IconStroke("M3.6 9h16.8M3.6 15h16.8"),
        IconStroke("M12 3a13.5 13.5 0 0 1 0 18M12 3a13.5 13.5 0 0 0 0 18"),
    )

    /** Stats: a pulse line. */
    val Pulse = listOf(IconStroke("M22 12L18 12L15 20L9 4L6 12L2 12"))

    /** Settings: two sliders (the lines stop where the knobs sit, so no fill is needed). */
    val Sliders = listOf(
        IconStroke("M4 7H7M11 7H20"),
        IconStroke(circle(9f, 7f, 2f)),
        IconStroke("M4 17H13M17 17H20"),
        IconStroke(circle(15f, 17f, 2f)),
    )

    val ChevronRight = listOf(IconStroke("M9 18l6-6-6-6"))
}

/** Draws [strokes] (24 x 24 units) scaled to [size], in one color. */
@Composable
fun LineIcon(
    strokes: List<IconStroke>,
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    strokeWidth: Float = 1.75f,
) {
    val paths = remember(strokes) { strokes.map { PathParser().parsePathString(it.d).toPath() } }
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        scale(s, s, pivot = Offset.Zero) {
            strokes.forEachIndexed { i, st ->
                drawPath(
                    path = paths[i],
                    color = tint,
                    style = Stroke(
                        width = strokeWidth,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = st.dash?.let { PathEffect.dashPathEffect(it, 0f) },
                    ),
                )
            }
        }
    }
}
