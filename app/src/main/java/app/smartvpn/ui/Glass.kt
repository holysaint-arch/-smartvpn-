package app.smartvpn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * The card surface of the Signal design: a faint diagonal gradient with a hairline border.
 * Dark pages get a translucent panel; light pages get a plain white one with a soft border.
 * Compose has no cheap backdrop blur, so this is the gradient and the border without the blur.
 */
@Composable
fun Modifier.glass(shape: Shape, selected: Boolean = false): Modifier {
    val p = LocalPalette.current
    val line = when {
        selected -> p.glow.copy(alpha = 0.55f)
        p.isLight -> p.text.copy(alpha = 0.10f)
        else -> p.highlight.copy(alpha = 0.09f)
    }
    val filled = if (p.isLight) {
        this.background(p.surface, shape)
    } else {
        this.background(
            Brush.linearGradient(
                listOf(p.surfaceHigh.copy(alpha = 0.68f), p.surface.copy(alpha = 0.86f)),
                start = Offset.Zero,
                end = Offset(600f, 900f),
            ),
            shape,
        )
    }
    return filled.border(1.dp, line, shape)
}
