package app.smartvpn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

// The surfaces of ETERNAL's smoked-glass design: a dark diagonal gradient, a soft sheen across the top-left, a
// hairline border and one bright highlight along the top edge. Compose cannot blur what is behind a panel, so the
// panels are tinted instead; on a pure black page the difference is small.

private val Line = Color.White

private val SmokedGlass = Brush.linearGradient(
    0f to Color.White.copy(alpha = 0.075f),
    0.48f to Color.White.copy(alpha = 0.018f),
    1f to Color.Black.copy(alpha = 0.68f),
    start = Offset.Zero,
    end = Offset.Infinite,
)

private val Sheen = Brush.linearGradient(
    0f to Color.White.copy(alpha = 0.065f),
    0.44f to Color.White.copy(alpha = 0.018f),
    0.446f to Color.Transparent,
    1f to Color.Transparent,
    start = Offset.Zero,
    end = Offset.Infinite,
)

private fun Modifier.smoked(shape: Shape, border: Float, highlight: Boolean): Modifier = this
    .background(Color(0xFF050505), shape)
    .background(SmokedGlass, shape)
    .background(Sheen, shape)
    .border(1.dp, Line.copy(alpha = border), shape)
    .drawBehind {
        if (highlight) {
            // The thin bright line along the top edge, from about 16% to 56% of the width.
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent),
                    startX = size.width * 0.16f,
                    endX = size.width * 0.56f,
                ),
                start = Offset(size.width * 0.16f, 0.5f),
                end = Offset(size.width * 0.56f, 0.5f),
                strokeWidth = 1.dp.toPx(),
            )
        }
    }

/** A page card. [selected] brightens its border. */
fun Modifier.glass(shape: Shape, selected: Boolean = false): Modifier =
    smoked(shape, if (selected) 0.44f else 0.16f, highlight = true)

/** A row or button outline. */
fun Modifier.outlinedPill(shape: Shape, selected: Boolean = false): Modifier =
    smoked(shape, if (selected) 0.44f else 0.16f, highlight = true)

fun Modifier.glassDock(shape: Shape): Modifier = smoked(shape, 0.16f, highlight = true)

fun Modifier.actionPill(shape: Shape, strong: Boolean): Modifier =
    smoked(shape, if (strong) 0.44f else 0.16f, highlight = strong)

fun Modifier.glassRing(alpha: Float): Modifier = this.border(1.dp, Line.copy(alpha = alpha), CircleShape)
