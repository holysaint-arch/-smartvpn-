package app.smartvpn.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9CC8FF),
    onPrimary = Color(0xFF04202D),
    secondary = Color(0xFF94A3B8),
    background = Color(0xFF070B16),
    onBackground = Color(0xFFE6ECF8),
    surface = Color(0xFF0F1626),
    onSurface = Color(0xFFE6ECF8),
    surfaceVariant = Color(0xFF1A2440),
    onSurfaceVariant = Color(0xFF9AA8C4),
    error = Color(0xFFF87171),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0B5FA8),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF475569),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFF3F6FA),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE3EAF3),
    onSurfaceVariant = Color(0xFF475569),
    error = Color(0xFFD92D20),
)

// Readable on both the white and the dark background.
val StatusGreen = Color(0xFF16A34A)
val StatusAmber = Color(0xFFD97706)

@Composable
fun SmartVpnTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
