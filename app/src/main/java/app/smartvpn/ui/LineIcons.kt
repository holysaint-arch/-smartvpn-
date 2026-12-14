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

/** The icons of the glass design, as thin 1.5 strokes with round caps. */
object LineIcons {
    val Account = listOf(
        IconStroke(circle(12f, 8f, 4f)),
        IconStroke("M5 20a7 7 0 0 1 14 0"),
    )

    val Home = listOf(IconStroke("M3 10.5L12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1v-9.5z"))

    val Globe = listOf(
        IconStroke(circle(12f, 12f, 9f)),
        IconStroke("M3.6 9h16.8M3.6 15h16.8"),
        IconStroke("M12 3a13.5 13.5 0 0 1 0 18M12 3a13.5 13.5 0 0 0 0 18"),
    )

    val Bars = listOf(IconStroke("M5 20V13M10 20V7M15 20V11M20 20V4"))

    val Pulse = listOf(IconStroke("M22 12L18 12L15 20L9 4L6 12L2 12"))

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

    val Power = listOf(
        IconStroke("M12 3v8"),
        IconStroke("M18.36 6.64a9 9 0 1 1-12.73 0"),
    )

    val Shield = listOf(IconStroke("M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"))

    val Eye = listOf(
        IconStroke("M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"),
        IconStroke(circle(12f, 12f, 3f)),
    )

    val EyeOff = listOf(
        IconStroke("M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94"),
        IconStroke("M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19"),
        IconStroke("M1 1L23 23"),
    )

    val ChevronRight = listOf(IconStroke("M9 18l6-6-6-6"))

    val ChevronDown = listOf(IconStroke("M6 9l6 6 6-6"))

    /** Home tab: two concentric circles. */
    val Rings = listOf(IconStroke(circle(12f, 12f, 8.5f)), IconStroke(circle(12f, 12f, 2.2f)))

    /** Stats tab: a rising line. */
    val Trend = listOf(IconStroke("M4 17l4.5-5 4 3 7.5-8"))

    val Refresh = listOf(IconStroke("M21 12a9 9 0 1 1-3-6.7"), IconStroke("M21 4v5h-5"))

    val Plus = listOf(IconStroke("M12 5v14M5 12h14"))
}

/** Draws [strokes] (24 x 24 units) scaled to [size], in one color. */
@Composable
fun LineIcon(
    strokes: List<IconStroke>,
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    strokeWidth: Float = 1.5f,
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
