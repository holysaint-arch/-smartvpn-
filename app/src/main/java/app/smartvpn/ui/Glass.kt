package app.smartvpn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

// The glass surfaces of ETERNAL. Compose has no cheap backdrop blur, so these are the translucent gradient,
// the hairline border and the bright top edge, without the blur. The ribbons behind are already soft.

private val Line = Color.White

/** The frosted acrylic card: a faint diagonal gradient and a bright hairline border. */
fun Modifier.glass(shape: Shape, selected: Boolean = false): Modifier = this
    .background(
        Brush.linearGradient(
            listOf(Color(0xFF181A24).copy(alpha = 0.58f), Color(0xFF0E1017).copy(alpha = 0.64f)),
            start = Offset.Zero,
            end = Offset(600f, 900f),
        ),
        shape,
    )
    .border(1.dp, Line.copy(alpha = if (selected) 0.55f else 0.22f), shape)

/** An outlined pill row or control inside a card. */
fun Modifier.outlinedPill(shape: Shape, selected: Boolean = false): Modifier = this
    .background(Line.copy(alpha = if (selected) 0.14f else 0.045f), shape)
    .border(1.dp, Line.copy(alpha = if (selected) 0.55f else 0.30f), shape)

/** The floating header pills and the bottom dock. */
fun Modifier.glassDock(shape: Shape): Modifier = this
    .background(Color(0xFF10121A).copy(alpha = 0.62f), shape)
    .border(1.dp, Line.copy(alpha = 0.22f), shape)

/** The big action button: stronger when it is the thing to do next (connect). */
fun Modifier.actionPill(shape: Shape, strong: Boolean): Modifier = this
    .background(Line.copy(alpha = if (strong) 0.14f else 0.075f), shape)
    .border(1.dp, Line.copy(alpha = if (strong) 0.55f else 0.38f), shape)

/** A thin circular border whose strength follows the connection state (the aperture). */
fun Modifier.glassRing(alpha: Float): Modifier = this.border(1.dp, Line.copy(alpha = alpha), androidx.compose.foundation.shape.CircleShape)
