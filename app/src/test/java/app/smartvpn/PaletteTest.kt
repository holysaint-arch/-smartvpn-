package app.smartvpn

import androidx.compose.ui.graphics.Color
import app.smartvpn.ui.eternalPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The single glass palette keeps its exact colors and stays readable. */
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
    fun exactColors() {
        val p = eternalPalette()
        assertEquals(Color(0xFF050507), p.background)
        assertEquals(Color(0xFF14161F), p.surface)
        assertEquals(Color(0xFF1C1F2B), p.surfaceHigh)
        assertEquals(Color(0xFF7DD3FC), p.glow)
        assertEquals(Color(0xFFFDBA74), p.glowSecondary)
        assertEquals(Color(0xFF0B0B0F), p.onGlow)
    }

    @Test
    fun textIsReadableOnEverySurface() {
        val p = eternalPalette()
        for (bg in listOf(p.background, p.surface, p.surfaceHigh)) {
            for ((name, fg) in listOf("text" to p.text, "muted" to p.muted, "ok" to p.ok, "warn" to p.warn, "danger" to p.danger)) {
                assertTrue("$name on $bg is ${contrast(fg, bg)}", contrast(fg, bg) >= 4.5)
            }
        }
    }

    @Test
    fun buttonTextAndAccent() {
        val p = eternalPalette()
        assertTrue("onGlow on glow ${contrast(p.onGlow, p.glow)}", contrast(p.onGlow, p.glow) >= 4.5)
        assertTrue("glow on background ${contrast(p.glow, p.background)}", contrast(p.glow, p.background) >= 3.0)
    }
}
