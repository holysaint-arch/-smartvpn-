package app.smartvpn

import androidx.compose.ui.graphics.Color
import app.smartvpn.data.AppTheme
import app.smartvpn.ui.Palette
import app.smartvpn.ui.paletteFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteTest {
    private fun lum(c: Color): Double {
        fun f(v: Float): Double = v.toDouble().let { if (it <= 0.03928) it / 12.92 else Math.pow((it + 0.055) / 1.055, 2.4) }
        return 0.2126 * f(c.red) + 0.7152 * f(c.green) + 0.0722 * f(c.blue)
    }

    private fun contrast(a: Color, b: Color): Double {
        val x = lum(a)
        val y = lum(b)
        return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
    }

    private fun every(block: (String, Palette) -> Unit) {
        for (theme in AppTheme.entries) for (dark in listOf(true, false)) {
            block("$theme ${if (dark) "dark" else "light"}", paletteFor(theme, dark))
        }
    }

    private fun c(hex: Long) = Color(hex)

    @Test
    fun darkPalettesKeepTheirExactColors() {
        fun check(t: AppTheme, bg: Long, surface: Long, elevated: Long, accent: Long, text: Long) {
            val p = paletteFor(t, dark = true)
            assertEquals("$t bg", c(bg), p.background)
            assertEquals("$t surface", c(surface), p.surface)
            assertEquals("$t elevated", c(elevated), p.surfaceHigh)
            assertEquals("$t accent", c(accent), p.glow)
            assertEquals("$t text", c(text), p.text)
        }
        check(AppTheme.SIGNAL, 0xFF030817, 0xFF09142A, 0xFF0F1D3A, 0xFF762BFF, 0xFFF4F5FA)
        check(AppTheme.OBSIDIAN, 0xFF101114, 0xFF191A1F, 0xFF24252B, 0xFFFF7138, 0xFFF5F3F0)
        check(AppTheme.HANA, 0xFF161316, 0xFF211B20, 0xFF30252B, 0xFFFF6D29, 0xFFFFFFFF)
        check(AppTheme.SHAPA, 0xFF071A2B, 0xFF10283C, 0xFF193A50, 0xFF16A6B6, 0xFFE5FFF5)
        check(AppTheme.SARA, 0xFF101312, 0xFF191E1B, 0xFF282E29, 0xFFD7D94A, 0xFFFFFFFF)
        check(AppTheme.AYTAN, 0xFF0B132B, 0xFF151F39, 0xFF24324D, 0xFF748EAD, 0xFFF5F7FA)
    }

    @Test
    fun lightPalettesKeepTheirExactColors() {
        fun check(t: AppTheme, bg: Long, surface: Long, elevated: Long, accent: Long, text: Long) {
            val p = paletteFor(t, dark = false)
            assertEquals("$t bg", c(bg), p.background)
            assertEquals("$t surface", c(surface), p.surface)
            assertEquals("$t elevated", c(elevated), p.surfaceHigh)
            assertEquals("$t accent", c(accent), p.glow)
            assertEquals("$t text", c(text), p.text)
        }
        check(AppTheme.SIGNAL, 0xFFF6F4FC, 0xFFFFFFFF, 0xFFECE8F7, 0xFF6A1FE0, 0xFF1A1033)
        check(AppTheme.OBSIDIAN, 0xFFF4F3F0, 0xFFFFFFFF, 0xFFE9E8E4, 0xFFD95725, 0xFF191A1F)
        check(AppTheme.HANA, 0xFFF7F1ED, 0xFFFFFFFF, 0xFFEFE3DC, 0xFFD95625, 0xFF211B20)
        check(AppTheme.SHAPA, 0xFFF0F5F7, 0xFFFFFFFF, 0xFFDFEBEF, 0xFF087E91, 0xFF10283C)
        check(AppTheme.SARA, 0xFFF7F7EF, 0xFFFFFFFF, 0xFFE9EBDD, 0xFF858A18, 0xFF171B18)
        check(AppTheme.AYTAN, 0xFFF1F3F7, 0xFFFFFFFF, 0xFFE2E7EF, 0xFF496B91, 0xFF18243A)
    }

    @Test
    fun secondaryAndHighlightColorsAreTheSuppliedOnes() {
        assertEquals(c(0xFF453027), paletteFor(AppTheme.HANA, true).glowSecondary)
        assertEquals(c(0xFFB87959), paletteFor(AppTheme.HANA, false).glowSecondary)
        assertEquals(c(0xFF174EA6), paletteFor(AppTheme.SHAPA, true).glowSecondary)
        assertEquals(c(0xFF73D9C2), paletteFor(AppTheme.SHAPA, true).highlight)
        assertEquals(c(0xFF356DAA), paletteFor(AppTheme.SHAPA, false).glowSecondary)
        assertEquals(c(0xFFD4F5EC), paletteFor(AppTheme.SHAPA, false).highlight)
        assertEquals(c(0xFF4CADFF), paletteFor(AppTheme.SARA, true).glowSecondary)
        assertEquals(c(0xFFFFC026), paletteFor(AppTheme.SARA, true).highlight)
        assertEquals(c(0xFF2679C2), paletteFor(AppTheme.SARA, false).glowSecondary)
        assertEquals(c(0xFFF0C34B), paletteFor(AppTheme.SARA, false).highlight)
        assertEquals(c(0xFF3A506B), paletteFor(AppTheme.AYTAN, true).glowSecondary)
        assertEquals(c(0xFF8A9DB2), paletteFor(AppTheme.AYTAN, false).glowSecondary)
        assertEquals(c(0xFFF6E8DC), paletteFor(AppTheme.OBSIDIAN, true).highlight)
        // Signal: the violet and magenta of the supplied design
        assertEquals(c(0xFFF3C7FF), paletteFor(AppTheme.SIGNAL, true).highlight)
        assertEquals(c(0xFFD946EF), paletteFor(AppTheme.SIGNAL, true).glowSecondary)
        assertEquals(c(0xFFD946EF), paletteFor(AppTheme.SIGNAL, true).ringMid)
        assertEquals(c(0xFF8B94B0), paletteFor(AppTheme.SIGNAL, true).muted)
        assertEquals(c(0xFF241044), paletteFor(AppTheme.SIGNAL, true).orbDeep)
    }

    @Test
    fun textMeetsWcagAaOnEverySurface() {
        every { name, p ->
            for ((label, bg) in listOf("bg" to p.background, "surface" to p.surface, "elevated" to p.surfaceHigh)) {
                assertTrue("$name text on $label", contrast(p.text, bg) >= 4.5)
                assertTrue("$name muted on $label", contrast(p.muted, bg) >= 4.5)
                assertTrue("$name ok on $label", contrast(p.ok, bg) >= 4.5)
                assertTrue("$name warn on $label", contrast(p.warn, bg) >= 4.5)
                assertTrue("$name danger on $label", contrast(p.danger, bg) >= 4.5)
            }
        }
    }

    @Test
    fun buttonTextIsReadableOnTheAccent() {
        every { name, p -> assertTrue("$name text on accent", contrast(p.onGlow, p.glow) >= 4.5) }
    }

    @Test
    fun accentIsVisibleAsAControlOnThePage() {
        // Controls and large shapes need 3:1 (WCAG 1.4.11).
        every { name, p -> assertTrue("$name accent on bg", contrast(p.glow, p.background) >= 3.0) }
    }

    @Test
    fun sphereParticlesShowOnThePageBackground() {
        every { name, p -> assertTrue("$name sphere sparks on bg", contrast(p.orbSpark, p.background) >= 3.0) }
    }

    @Test
    fun lightModeKeepsTheSphereBodyDark() {
        for (theme in AppTheme.entries) {
            val p = paletteFor(theme, dark = false)
            assertTrue("$theme body", lum(p.orbBase) < 0.05)
            assertTrue("$theme glint reads on the body", contrast(p.orbGlint, p.orbBase) >= 4.5)
        }
    }

    @Test
    fun darkAndLightAreDifferentPalettes() {
        for (theme in AppTheme.entries) {
            assertTrue(paletteFor(theme, true).background != paletteFor(theme, false).background)
        }
    }
}
