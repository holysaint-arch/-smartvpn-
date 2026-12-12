package app.smartvpn.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.smartvpn.data.ThemeMode
import app.smartvpn.data.UserPrefs

/** Follows UserPrefs.theme and UserPrefs.mode: changing either recolors the whole app at once. */
@Composable
fun SmartVpnTheme(content: @Composable () -> Unit) {
    val prefs by UserPrefs.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val dark = when (prefs.mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val theme = prefs.theme

    // One font family for the whole app, rebuilt only when the font choice changes.
    val fonts = remember(prefs.systemFont) { fontsFor(context, prefs.systemFont) }
    val palette = remember(theme, dark, fonts) { paletteFor(theme, dark).copy(fonts = fonts) }
    val typography = remember(palette) { typographyFor(fonts, FontWeight.SemiBold) }

    val scheme = remember(palette) {
        val onError = if (palette.isLight) Color(0xFFFFFFFF) else Color(0xFF2B0000)
        if (palette.isLight) {
            lightColorScheme(
                primary = palette.glow,
                onPrimary = palette.onGlow,
                primaryContainer = palette.surfaceHigh,
                onPrimaryContainer = palette.text,
                secondary = palette.glowSecondary,
                onSecondary = palette.onGlow,
                secondaryContainer = palette.surfaceHigh,
                onSecondaryContainer = palette.text,
                tertiary = palette.highlight,
                onTertiary = palette.text,
                background = palette.background,
                onBackground = palette.text,
                surface = palette.surface,
                onSurface = palette.text,
                surfaceVariant = palette.surfaceHigh,
                onSurfaceVariant = palette.muted,
                surfaceTint = palette.glow,
                outline = mix(palette.muted, palette.background, 0.45f),
                outlineVariant = palette.surfaceHigh,
                error = palette.danger,
                onError = onError,
                surfaceContainerLowest = palette.background,
                surfaceContainerLow = palette.surface,
                surfaceContainer = palette.surface,
                surfaceContainerHigh = palette.surfaceHigh,
                surfaceContainerHighest = palette.surfaceHigh,
            )
        } else {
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
                error = palette.danger,
                onError = onError,
                surfaceContainerLowest = palette.background,
                surfaceContainerLow = palette.surface,
                surfaceContainer = palette.surface,
                surfaceContainerHigh = palette.surfaceHigh,
                surfaceContainerHighest = palette.surfaceHigh,
            )
        }
    }

    // Status bar and navigation bar icons must be dark on a light page and light on a dark one.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = palette.isLight
                controller.isAppearanceLightNavigationBars = palette.isLight
            }
        }
    }

    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalContentColor provides palette.text,
    ) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
