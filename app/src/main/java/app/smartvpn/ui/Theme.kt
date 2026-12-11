package app.smartvpn.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.smartvpn.data.UserPrefs

// Readable on all four dark backgrounds (checked in PaletteTest).
val StatusGreen = Color(0xFF4ADE80)
val StatusAmber = Color(0xFFFFB020)

private val ErrorRed = Color(0xFFFF8A80)

/** Follows UserPrefs.theme: changing the theme recolors the whole app at once. */
@Composable
fun SmartVpnTheme(content: @Composable () -> Unit) {
    val prefs by UserPrefs.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val theme = prefs.theme

    // One font family for the whole app, rebuilt only when the font choice changes.
    val fonts = remember(prefs.systemFont) { fontsFor(context, prefs.systemFont) }
    val palette = remember(theme, fonts) { paletteFor(theme).copy(fonts = fonts) }
    val typography = remember(palette) { typographyFor(fonts, androidx.compose.ui.text.font.FontWeight.SemiBold) }

    val scheme = remember(palette) {
        darkColorScheme(
            primary = palette.glow,
            onPrimary = palette.onGlow,
            primaryContainer = palette.surfaceHigh,
            onPrimaryContainer = palette.text,
            secondary = palette.glowSecondary,
            onSecondary = palette.onGlow,
            secondaryContainer = palette.surfaceHigh,
            onSecondaryContainer = palette.text,
            tertiary = palette.highlight,
            onTertiary = palette.onGlow,
            background = palette.background,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surfaceHigh,
            onSurfaceVariant = palette.muted,
            surfaceTint = palette.glow,
            outline = mix(palette.muted, palette.background, 0.45f),
            outlineVariant = palette.surfaceHigh,
            error = ErrorRed,
            onError = Color(0xFF2B0000),
            surfaceContainerLowest = palette.background,
            surfaceContainerLow = palette.surface,
            surfaceContainer = palette.surface,
            surfaceContainerHigh = palette.surfaceHigh,
            surfaceContainerHighest = palette.surfaceHigh,
        )
    }

    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalContentColor provides palette.text,
    ) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
