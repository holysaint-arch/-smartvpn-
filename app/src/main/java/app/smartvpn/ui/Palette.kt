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

/**
 * The colors and font of ETERNAL. There is one look: frosted glass over slowly moving light ribbons, on near-black.
 *
 * Names: [glow] is the accent (cool cyan), [glowSecondary] the warm amber that the ribbons also use,
 * [surfaceHigh] the raised surface. [muted] is white at about 62% over the page, as a solid color.
 * Contrast is checked in PaletteTest.
 */
data class Palette(
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val glow: Color,
    val glowSecondary: Color,
    val highlight: Color,
    val text: Color,
    val muted: Color,
    /** Text and icons drawn on top of a [glow] fill. */
    val onGlow: Color,
    val ok: Color,
    val warn: Color,
    val danger: Color,
    val fonts: FontFamily,
)

val LocalPalette = staticCompositionLocalOf { eternalPalette() }

/** Straight blend in sRGB (the same maths the contrast test uses). */
internal fun mix(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = 1f,
)

private fun luminance(c: Color): Double {
    fun f(v: Float): Double = v.toDouble().let { if (it <= 0.03928) it / 12.92 else Math.pow((it + 0.055) / 1.055, 2.4) }
    return 0.2126 * f(c.red) + 0.7152 * f(c.green) + 0.0722 * f(c.blue)
}

internal fun contrastRatio(a: Color, b: Color): Double {
    val x = luminance(a)
    val y = luminance(b)
    return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
}

/** Pure (no Android classes), so it works in unit tests. */
fun eternalPalette(): Palette {
    // Pure black and white. The design uses no accent color at all; hierarchy comes from white, grey and borders.
    val white = Color(0xFFFFFFFF)
    return Palette(
        background = Color(0xFF000000),
        surface = Color(0xFF090909),
        surfaceHigh = Color(0xFF111111),
        glow = white,
        glowSecondary = Color(0xFFA0A0A0),
        highlight = white,
        text = white,
        muted = Color(0xFFA0A0A0),
        onGlow = Color(0xFF000000),
        ok = white,
        warn = Color(0xFFA0A0A0),
        danger = white,
        fonts = FontFamily.SansSerif,
    )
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
