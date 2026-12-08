package app.smartvpn.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Colors = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF04202D),
    secondary = Color(0xFF94A3B8),
    background = Color(0xFF0B1220),
    onBackground = Color(0xFFE2E8F0),
    surface = Color(0xFF111A2E),
    onSurface = Color(0xFFE2E8F0),
    surfaceVariant = Color(0xFF1B2640),
    onSurfaceVariant = Color(0xFF94A3B8),
    error = Color(0xFFF87171),
)

val StatusGreen = Color(0xFF4ADE80)
val StatusAmber = Color(0xFFFBBF24)

@Composable
fun SmartVpnTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
