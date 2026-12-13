package app.smartvpn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

// The surfaces of ETERNAL's living-entity design: matte near-black panels with a hairline white border.
// A selected panel gets a brighter border instead of a color.

private val Line = Color.White
private val Panel = Color(0xFF090909)
private val PanelRaised = Color(0xFF111111)

/** A page card. [selected] brightens its border. */
fun Modifier.glass(shape: Shape, selected: Boolean = false): Modifier = this
    .background(Panel, shape)
    .border(1.dp, Line.copy(alpha = if (selected) 0.55f else 0.12f), shape)

/** A row or button outline. */
fun Modifier.outlinedPill(shape: Shape, selected: Boolean = false): Modifier = this
    .background(Panel, shape)
    .border(1.dp, Line.copy(alpha = if (selected) 0.55f else 0.12f), shape)

fun Modifier.glassDock(shape: Shape): Modifier = this
    .background(Panel, shape)
    .border(1.dp, Line.copy(alpha = 0.16f), shape)

fun Modifier.actionPill(shape: Shape, strong: Boolean): Modifier = this
    .background(PanelRaised, shape)
    .border(1.dp, Line.copy(alpha = if (strong) 0.55f else 0.12f), shape)

fun Modifier.glassRing(alpha: Float): Modifier = this.border(1.dp, Line.copy(alpha = alpha), CircleShape)
