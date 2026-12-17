package app.smartvpn.ui

import android.app.Activity
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.smartvpn.data.ThemeMode
import app.smartvpn.data.UserPrefs

/** The ETERNAL look in dark, light or Midnight Violet (UserPrefs.themeMode), with the font chosen by UserPrefs.systemFont. */
@Composable
fun SmartVpnTheme(content: @Composable () -> Unit) {
    val prefs by UserPrefs.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // One font family for the whole app, rebuilt only when the font choice changes.
    val fonts = remember(prefs.systemFont) { fontsFor(context, prefs.systemFont) }
    val systemDark = isSystemInDarkTheme()
    val dark = when (prefs.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.VIOLET -> true
        ThemeMode.SYSTEM -> systemDark
    }
    val violet = prefs.themeMode == ThemeMode.VIOLET
    val palette = remember(fonts, dark, violet) { eternalPalette(dark, violet).copy(fonts = fonts) }
    val typography = remember(fonts) { typographyFor(fonts, FontWeight.SemiBold) }

    val scheme = remember(palette) {
        (if (palette.dark) darkColorScheme() else lightColorScheme()).copy(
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
            onError = if (palette.dark) androidx.compose.ui.graphics.Color(0xFF2B0000) else androidx.compose.ui.graphics.Color.White,
            surfaceContainerLowest = palette.background,
            surfaceContainerLow = palette.surface,
            surfaceContainer = palette.surface,
            surfaceContainerHigh = palette.surfaceHigh,
            surfaceContainerHighest = palette.surfaceHigh,
        )
    }

    // Status bar and navigation bar icons: light icons on the dark page, dark icons on the light page.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !palette.dark
                controller.isAppearanceLightNavigationBars = !palette.dark
                // No grey scrim behind a transparent navigation bar.
                if (android.os.Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
                // What shows before the first frame of a new screen matches the page.
                window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(palette.pageBase.toArgb()))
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
