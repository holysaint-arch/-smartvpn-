package app.smartvpn.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// One fixed look: black with orange glow, matching the app design.
private val OrbColors = darkColorScheme(
    primary = Color(0xFFFF7A1A),
    onPrimary = Color(0xFF1A0A00),
    secondary = Color(0xFFFFB27A),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFF1E6),
    surface = Color(0xFF17100D),
    onSurface = Color(0xFFFFF1E6),
    surfaceVariant = Color(0xFF2B1A12),
    onSurfaceVariant = Color(0xFFD9B8A3),
    error = Color(0xFFFF6B5E),
)

val StatusGreen = Color(0xFF4ADE80)
val StatusAmber = Color(0xFFFFB020)

@Composable
fun SmartVpnTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = OrbColors, content = content)
}
