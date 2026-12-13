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
 * Colors and font of one theme in one mode (light or dark). The numbers in the design brief are the
 * hex values below; [muted], [onGlow], [backgroundGlow] and the status colors are derived from them
 * and checked for contrast in PaletteTest.
 *
 * Names: [glow] is the accent, [glowSecondary] the secondary color, [surfaceHigh] the elevated surface.
 * The orb* colors only tint the signal ring. Its shape and motion never depend on the palette.
 */
data class Palette(
    val theme: AppTheme,
    val isLight: Boolean,
    val background: Color,
    val backgroundGlow: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val glow: Color,
    val glowSecondary: Color,
    val highlight: Color,
    val text: Color,
    val muted: Color,
    /** Text and icons drawn on top of a [glow] fill. Near-black or white, whichever reads better. */
    val onGlow: Color,
    /**
     * Ring colors. orbDeep, orbEnergy and orbGlint are the tail, body and tip of the signal ring (with [ringMid]
     * between body and tip). orbBase is only kept for the tests; the ring needs no disc under it.
     */
    val orbBase: Color,
    val orbDeep: Color,
    val orbEnergy: Color,
    val orbGlint: Color,
    /** Particles, specks and the halo are drawn on the page itself, so they must show on its background. */
    val orbSpark: Color,
    val orbHalo: Color,
    /** The middle color of the signal ring's gradient, between [orbEnergy] and [orbGlint]. */
    val ringMid: Color,
    val ok: Color,
    val warn: Color,
    val danger: Color,
    val fonts: FontFamily,
)

val LocalPalette = staticCompositionLocalOf { paletteFor(AppTheme.SIGNAL, dark = true) }

/** Straight blend in sRGB (the same maths the contrast test uses). */
internal fun mix(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = 1f,
)

private val White = Color(0xFFFFFFFF)
private val Black = Color(0xFF000000)
private val NearBlack = Color(0xFF0B0B0F)

private fun luminance(c: Color): Double {
    fun f(v: Float): Double = v.toDouble().let { if (it <= 0.03928) it / 12.92 else Math.pow((it + 0.055) / 1.055, 2.4) }
    return 0.2126 * f(c.red) + 0.7152 * f(c.green) + 0.0722 * f(c.blue)
}

internal fun contrastRatio(a: Color, b: Color): Double {
    val x = luminance(a)
    val y = luminance(b)
    return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
}

/** Whichever of white and near-black reads better on [fill]. */
private fun bestOn(fill: Color): Color =
    if (contrastRatio(NearBlack, fill) >= contrastRatio(White, fill)) NearBlack else White

private fun pal(
    theme: AppTheme,
    light: Boolean,
    background: Color,
    surface: Color,
    elevated: Color,
    accent: Color,
    secondary: Color,
    highlight: Color,
    text: Color,
    orbBase: Color,
    orbDeep: Color,
    orbEnergy: Color,
    orbGlint: Color,
    orbSpark: Color,
    orbHalo: Color,
) = Palette(
    theme = theme,
    isLight = light,
    background = background,
    backgroundGlow = mix(background, accent, if (light) 0.16f else 0.22f),
    surface = surface,
    surfaceHigh = elevated,
    glow = accent,
    glowSecondary = secondary,
    highlight = highlight,
    text = text,
    muted = mix(text, background, 0.30f),
    onGlow = bestOn(accent),
    orbBase = orbBase,
    orbDeep = orbDeep,
    orbEnergy = orbEnergy,
    orbGlint = orbGlint,
    orbSpark = orbSpark,
    orbHalo = orbHalo,
    ringMid = mix(orbEnergy, orbGlint, 0.5f),
    ok = if (light) Color(0xFF166534) else Color(0xFF4ADE80),
    warn = if (light) Color(0xFF92400E) else Color(0xFFFFB020),
    danger = if (light) Color(0xFFB3261E) else Color(0xFFFF8A80),
    fonts = FontFamily.SansSerif,
)

/**
 * The ten palettes (5 themes x light/dark). Pure: no Android classes, so it works in unit tests.
 * In light mode the sphere stays a dark glass object with the bright energy inside it, so it reads on a pale page.
 */
fun paletteFor(theme: AppTheme, dark: Boolean = true): Palette = when (theme) {
    // Signal: the violet design. Flat midnight page (the ring supplies the light), violet accent, magenta ring.
    AppTheme.SIGNAL -> if (dark) {
        val bg = Color(0xFF030817)
        val magenta = Color(0xFFD946EF)
        val pink = Color(0xFFF3C7FF)
        pal(theme, false, bg, Color(0xFF09142A), Color(0xFF0F1D3A), Color(0xFF762BFF), magenta, pink, Color(0xFFF4F5FA),
            orbBase = bg, orbDeep = Color(0xFF241044), orbEnergy = Color(0xFF762BFF),
            orbGlint = pink, orbSpark = pink, orbHalo = Color(0xFF762BFF))
            .copy(backgroundGlow = bg, muted = Color(0xFF8B94B0), ringMid = magenta)
    } else {
        val base = Color(0xFF0A1430)
        val magenta = Color(0xFFB02FC9)
        val bg = Color(0xFFF6F4FC)
        pal(theme, true, bg, Color(0xFFFFFFFF), Color(0xFFECE8F7), Color(0xFF6A1FE0), magenta, Color(0xFFEADBFF), Color(0xFF1A1033),
            orbBase = base, orbDeep = Color(0xFF241044), orbEnergy = Color(0xFF762BFF),
            orbGlint = Color(0xFFF3C7FF), orbSpark = Color(0xFF6A1FE0), orbHalo = Color(0xFF6A1FE0))
            .copy(backgroundGlow = bg, ringMid = magenta)
    }
    AppTheme.OBSIDIAN -> if (dark) {
        val bg = Color(0xFF101114)
        val accent = Color(0xFFFF7138)
        val hi = Color(0xFFF6E8DC)
        pal(theme, false, bg, Color(0xFF191A1F), Color(0xFF24252B), accent, hi, hi, Color(0xFFF5F3F0),
            orbBase = mix(bg, Black, 0.35f), orbDeep = mix(bg, accent, 0.25f), orbEnergy = accent,
            orbGlint = hi, orbSpark = hi, orbHalo = accent)
    } else {
        val base = Color(0xFF191A1F)
        val hot = Color(0xFFFF7138)
        pal(theme, true, Color(0xFFF4F3F0), Color(0xFFFFFFFF), Color(0xFFE9E8E4), Color(0xFFD95725), Color(0xFFFFFFFF),
            Color(0xFFFFFFFF), base,
            orbBase = base, orbDeep = mix(base, hot, 0.28f), orbEnergy = hot,
            orbGlint = Color(0xFFF6E8DC), orbSpark = Color(0xFFD95725), orbHalo = Color(0xFFD95725))
    }
    AppTheme.HANA -> if (dark) {
        val bg = Color(0xFF161316)
        val accent = Color(0xFFFF6D29)
        val glint = mix(accent, White, 0.55f)
        pal(theme, false, bg, Color(0xFF211B20), Color(0xFF30252B), accent, Color(0xFF453027), glint, White,
            orbBase = mix(bg, Black, 0.30f), orbDeep = Color(0xFF453027), orbEnergy = accent,
            orbGlint = glint, orbSpark = glint, orbHalo = accent)
    } else {
        val base = Color(0xFF211B20)
        val glint = mix(Color(0xFFFF6D29), White, 0.55f)
        pal(theme, true, Color(0xFFF7F1ED), Color(0xFFFFFFFF), Color(0xFFEFE3DC), Color(0xFFD95625), Color(0xFFB87959),
            glint, base,
            orbBase = base, orbDeep = Color(0xFF453027), orbEnergy = Color(0xFFFF6D29),
            orbGlint = glint, orbSpark = Color(0xFFD95625), orbHalo = Color(0xFFD95625))
    }
    AppTheme.SHAPA -> if (dark) {
        val bg = Color(0xFF071A2B)
        val accent = Color(0xFF16A6B6)
        val mint = Color(0xFF73D9C2)
        pal(theme, false, bg, Color(0xFF10283C), Color(0xFF193A50), accent, Color(0xFF174EA6), mint, Color(0xFFE5FFF5),
            orbBase = mix(bg, Black, 0.30f), orbDeep = mix(bg, Color(0xFF174EA6), 0.80f), orbEnergy = accent,
            orbGlint = mint, orbSpark = mint, orbHalo = accent)
    } else {
        val base = Color(0xFF10283C)
        pal(theme, true, Color(0xFFF0F5F7), Color(0xFFFFFFFF), Color(0xFFDFEBEF), Color(0xFF087E91), Color(0xFF356DAA),
            Color(0xFFD4F5EC), base,
            orbBase = base, orbDeep = mix(base, Color(0xFF174EA6), 0.60f), orbEnergy = Color(0xFF16A6B6),
            orbGlint = Color(0xFF73D9C2), orbSpark = Color(0xFF087E91), orbHalo = Color(0xFF087E91))
    }
    AppTheme.SARA -> if (dark) {
        val bg = Color(0xFF101312)
        val accent = Color(0xFFD7D94A)
        val amber = Color(0xFFFFC026)
        pal(theme, false, bg, Color(0xFF191E1B), Color(0xFF282E29), accent, Color(0xFF4CADFF), amber, White,
            orbBase = mix(bg, Black, 0.30f), orbDeep = mix(bg, amber, 0.22f), orbEnergy = accent,
            orbGlint = amber, orbSpark = amber, orbHalo = accent)
    } else {
        val base = Color(0xFF171B18)
        val amber = Color(0xFFFFC026)
        pal(theme, true, Color(0xFFF7F7EF), Color(0xFFFFFFFF), Color(0xFFE9EBDD), Color(0xFF858A18), Color(0xFF2679C2),
            Color(0xFFF0C34B), base,
            orbBase = base, orbDeep = mix(base, amber, 0.25f), orbEnergy = Color(0xFFD7D94A),
            orbGlint = amber, orbSpark = Color(0xFF858A18), orbHalo = Color(0xFF858A18))
    }
    AppTheme.AYTAN -> if (dark) {
        val bg = Color(0xFF0B132B)
        val accent = Color(0xFF748EAD)
        pal(theme, false, bg, Color(0xFF151F39), Color(0xFF24324D), accent, Color(0xFF3A506B), White, Color(0xFFF5F7FA),
            orbBase = mix(bg, Black, 0.30f), orbDeep = Color(0xFF3A506B), orbEnergy = accent,
            orbGlint = White, orbSpark = White, orbHalo = accent)
    } else {
        val base = Color(0xFF18243A)
        pal(theme, true, Color(0xFFF1F3F7), Color(0xFFFFFFFF), Color(0xFFE2E7EF), Color(0xFF496B91), Color(0xFF8A9DB2),
            Color(0xFFFFFFFF), base,
            orbBase = base, orbDeep = Color(0xFF3A506B), orbEnergy = Color(0xFF748EAD),
            orbGlint = White, orbSpark = Color(0xFF496B91), orbHalo = Color(0xFF496B91))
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
