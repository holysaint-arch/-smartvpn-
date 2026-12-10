package app.smartvpn

import androidx.compose.ui.graphics.Color
import app.smartvpn.data.AppTheme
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

    @Test
    fun themesKeepTheirExactColors() {
        assertEquals(Color(0xFFFF6D29), paletteFor(AppTheme.HANA).glow)
        assertEquals(Color(0xFF161316), paletteFor(AppTheme.HANA).background)
        assertEquals(Color(0xFF453027), paletteFor(AppTheme.HANA).backgroundGlow)
        assertEquals(Color(0xFF16A6B6), paletteFor(AppTheme.SHAPA).glow)
        assertEquals(Color(0xFF73D9C2), paletteFor(AppTheme.SHAPA).glowSecondary)
        assertEquals(Color(0xFF071A3D), paletteFor(AppTheme.SHAPA).background)
        assertEquals(Color(0xFFFBFF28), paletteFor(AppTheme.SARA).glow)
        assertEquals(Color(0xFFFFC026), paletteFor(AppTheme.SARA).glowSecondary)
        assertEquals(Color(0xFF4CADFF), paletteFor(AppTheme.SARA).highlight)
        assertEquals(Color(0xFF101312), paletteFor(AppTheme.SARA).background)
        assertEquals(Color(0xFFFFFFFF), paletteFor(AppTheme.AYTAN).glow)
        assertEquals(Color(0xFF0B132B), paletteFor(AppTheme.AYTAN).background)
        assertEquals(Color(0xFF3A506B), paletteFor(AppTheme.AYTAN).backgroundGlow)
    }

    @Test
    fun textIsReadableOnEveryTheme() {
        for (theme in AppTheme.entries) {
            val p = paletteFor(theme)
            assertTrue("$theme text", contrast(p.text, p.background) >= 4.5)
            assertTrue("$theme muted", contrast(p.muted, p.background) >= 4.5)
            assertTrue("$theme button text", contrast(p.onGlow, p.glow) >= 4.5)
        }
    }
}
