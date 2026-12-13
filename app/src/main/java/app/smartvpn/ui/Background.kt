package app.smartvpn.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * The page behind everything: pure black with a barely visible lift near the middle, like light on an empty studio floor.
 * It is drawn once and never animates, so it costs no battery.
 */
@Composable
fun StudioBackground(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    0f to Color.White.copy(alpha = 0.022f),
                    1f to Color.Transparent,
                    center = Offset(size.width * 0.5f, size.height * 0.44f),
                    radius = size.maxDimension * 0.6f,
                ),
            )
        }
    }
}
