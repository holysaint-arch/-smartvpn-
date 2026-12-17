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
 * The page behind everything. Dark: pure black with a barely visible lift near the middle, like light on an empty
 * studio floor. Light: warm white that is brightest near the top and settles to a soft stone at the edges.
 * It is drawn once and never animates, so it costs no battery.
 */
@Composable
fun StudioBackground(modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(modifier = modifier.fillMaxSize().background(p.pageBase)) {
        Canvas(Modifier.fillMaxSize()) {
            if (p.violet) {
                // Deep indigo floor, with a violet glow high on the page (the approved Midnight Violet background).
                drawRect(
                    brush = Brush.radialGradient(
                        0f to Color(0xFF140D2A),
                        0.58f to Color(0xFF07050D),
                        1f to Color(0xFF030206),
                        center = Offset(size.width * 0.5f, size.height * 0.34f),
                        radius = size.maxDimension * 0.9f,
                    ),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        0f to Color(0xFF2A1B54),
                        0.38f to Color(0xFF2E1A5E).copy(alpha = 0.42f),
                        0.74f to Color.Transparent,
                        1f to Color.Transparent,
                        center = Offset(size.width * 0.5f, size.height * 0.18f),
                        radius = size.width * 0.95f,
                    ),
                )
            } else if (p.dark) {
                drawRect(
                    brush = Brush.radialGradient(
                        0f to p.pageLift,
                        1f to Color.Transparent,
                        center = Offset(size.width * 0.5f, size.height * 0.44f),
                        radius = size.maxDimension * 0.6f,
                    ),
                )
            } else {
                drawRect(
                    brush = Brush.radialGradient(
                        0f to p.pageLift,
                        0.48f to Color(0xFFF9F8F5),
                        1f to p.pageBase,
                        center = Offset(size.width * 0.5f, size.height * 0.28f),
                        radius = size.maxDimension * 0.9f,
                    ),
                )
            }
        }
    }
}
