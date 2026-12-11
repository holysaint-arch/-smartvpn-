package app.smartvpn.ui

import android.content.Context
import android.graphics.Typeface
import androidx.compose.material3.Typography
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.ExperimentalTextApi
import app.smartvpn.data.AppTheme

/**
 * Colors and font of one theme. Every color is one of the theme's listed hexes or a blend of them.
 * [fonts] starts as the system font; the theme composable swaps in the bundled files (see [loadFonts]).
 */
data class Palette(
    val theme: AppTheme,
    val background: Color,
    val backgroundGlow: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val glow: Color,
    val glowSecondary: Color,
    val highlight: Color,
    val text: Color,
    val muted: Color,
    /** Text and icons drawn on top of a [glow] fill. */
    val onGlow: Color,
    val fonts: FontFamily,
)

val LocalPalette = staticCompositionLocalOf { paletteFor(AppTheme.HANA) }

/** Straight blend in sRGB (the same maths the contrast test uses). */
internal fun mix(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = 1f,
)

private val White = Color(0xFFFFFFFF)

private fun build(
    theme: AppTheme,
    background: Color,
    backgroundGlow: Color,
    glow: Color,
    glowSecondary: Color,
    highlight: Color,
    text: Color,
    muted: Color,
) = Palette(
    theme = theme,
    background = background,
    backgroundGlow = backgroundGlow,
    surface = mix(background, backgroundGlow, 0.35f),
    surfaceHigh = mix(background, backgroundGlow, 0.60f),
    glow = glow,
    glowSecondary = glowSecondary,
    highlight = highlight,
    text = text,
    muted = muted,
    onGlow = background,
    fonts = FontFamily.SansSerif,
)

/** Pure: no Android classes, so it works in unit tests. */
fun paletteFor(theme: AppTheme): Palette = when (theme) {
    AppTheme.HANA -> {
        val bg = Color(0xFF161316)
        val glow = Color(0xFFFF6D29)
        build(
            theme, bg,
            backgroundGlow = Color(0xFF453027),
            glow = glow,
            glowSecondary = mix(glow, White, 0.35f),
            highlight = mix(glow, White, 0.60f),
            text = White,
            muted = Color(0xFFBABABA),
        )
    }
    AppTheme.SHAPA -> {
        val bg = Color(0xFF071A3D)
        val text = Color(0xFFE5FFF5)
        build(
            theme, bg,
            backgroundGlow = Color(0xFF174EA6),
            glow = Color(0xFF16A6B6),
            glowSecondary = Color(0xFF73D9C2),
            highlight = text,
            text = text,
            muted = mix(text, bg, 0.30f),
        )
    }
    AppTheme.SARA -> {
        val bg = Color(0xFF101312)
        build(
            theme, bg,
            backgroundGlow = mix(bg, Color(0xFFFFC026), 0.20f),
            glow = Color(0xFFFBFF28),
            glowSecondary = Color(0xFFFFC026),
            highlight = Color(0xFF4CADFF),
            text = White,
            muted = mix(White, bg, 0.30f),
        )
    }
    AppTheme.AYTAN -> {
        val bg = Color(0xFF0B132B)
        val atmosphere = Color(0xFF3A506B)
        build(
            theme, bg,
            backgroundGlow = atmosphere,
            glow = White,
            glowSecondary = mix(atmosphere, White, 0.55f),
            highlight = White,
            text = White,
            muted = mix(White, atmosphere, 0.35f),
        )
    }
}

// ------------------------------------------------------------------ Fonts

/** Neue Montreal is the app font. Its three weights are looked for in assets/fonts/ (see the README there). */
const val APP_FONT_NAME = "Neue Montreal"

private val NEUE_MONTREAL_FILES = listOf(
    "NeueMontreal-Regular" to FontWeight.Normal,
    "NeueMontreal-Medium" to FontWeight.Medium,
    "NeueMontreal-SemiBold" to FontWeight.SemiBold,
)

private fun bundledFontNames(context: Context): Set<String> = try {
    context.assets.list("fonts")?.toSet() ?: emptySet()
} catch (e: Exception) {
    emptySet()
}

/** True when at least one Neue Montreal file is bundled. Without it the app really is using the system font. */
fun fontAvailable(context: Context): Boolean {
    val present = bundledFontNames(context)
    return NEUE_MONTREAL_FILES.any { fontFileName(it.first, present) != null }
}

/** The bundled file for [name]: .otf or .ttf, whichever exists. */
private fun fontFileName(name: String, present: Set<String>): String? =
    listOf("$name.otf", "$name.ttf").firstOrNull { it in present }

/**
 * The app font family. [systemFont] = true gives the phone's own font. Otherwise Neue Montreal is used;
 * when its files are not bundled, the system font is used and [fontAvailable] says so (the Settings screen shows it).
 */
fun fontsFor(context: Context, systemFont: Boolean): FontFamily =
    if (systemFont) FontFamily.Default else loadFonts(context, NEUE_MONTREAL_FILES, FontFamily.Default)

/**
 * Builds a family from assets/fonts/<name>.otf or .ttf for every name that exists and loads.
 * Missing or unreadable files are skipped; with none left, [fallback] is returned.
 */
@OptIn(ExperimentalTextApi::class)
fun loadFonts(context: Context, names: List<Pair<String, FontWeight>>, fallback: FontFamily): FontFamily {
    val present = bundledFontNames(context)
    val found = ArrayList<Font>()
    for ((name, weight) in names) {
        val file = fontFileName(name, present) ?: continue
        try {
            // Throws when the file is corrupt, so a bad font cannot crash later while drawing text.
            Typeface.createFromAsset(context.assets, "fonts/$file")
            found.add(Font(path = "fonts/$file", assetManager = context.assets, weight = weight))
        } catch (e: Exception) {
            // skip this file
        }
    }
    return if (found.isEmpty()) fallback else FontFamily(found)
}

/** Material typography in the theme's font. Headings use the heaviest weight the font has. */
internal fun typographyFor(fonts: FontFamily, heavy: FontWeight): Typography {
    val d = Typography()
    fun TextStyle.styled(weight: FontWeight? = null): TextStyle =
        copy(fontFamily = fonts, fontWeight = weight ?: fontWeight)
    return Typography(
        displayLarge = d.displayLarge.styled(),
        displayMedium = d.displayMedium.styled(),
        displaySmall = d.displaySmall.styled(),
        headlineLarge = d.headlineLarge.styled(heavy),
        headlineMedium = d.headlineMedium.styled(heavy),
        headlineSmall = d.headlineSmall.styled(heavy),
        titleLarge = d.titleLarge.styled(heavy),
        titleMedium = d.titleMedium.styled(FontWeight.Medium),
        titleSmall = d.titleSmall.styled(FontWeight.Medium),
        bodyLarge = d.bodyLarge.styled(FontWeight.Normal),
        bodyMedium = d.bodyMedium.styled(FontWeight.Normal),
        bodySmall = d.bodySmall.styled(FontWeight.Normal),
        labelLarge = d.labelLarge.styled(FontWeight.Medium),
        labelMedium = d.labelMedium.styled(FontWeight.Medium),
        labelSmall = d.labelSmall.styled(FontWeight.Medium),
    )
}
