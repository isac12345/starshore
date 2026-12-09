package app.starshore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {
    @Test
    fun textAndStatusColorsReach4_5OnSurfaceAndBackground() {
        for (t in Theme.values()) {
            for ((name, c) in listOf(
                "text" to t.text, "textSecondary" to t.textSecondary, "accent" to t.accent,
                "safe" to t.safe, "check" to t.check, "danger" to t.danger
            )) {
                assertTrue("$t $name/surface ${Theme.contrast(c, t.surface)}", Theme.contrast(c, t.surface) >= 4.5)
                assertTrue("$t $name/background ${Theme.contrast(c, t.background)}", Theme.contrast(c, t.background) >= 4.5)
            }
        }
    }

    @Test
    fun textOnAccentButtonIsReadable() {
        for (t in Theme.values()) {
            assertTrue("$t ${Theme.contrast(t.onAccent, t.accent)}", Theme.contrast(t.onAccent, t.accent) >= 4.5)
        }
    }

    @Test
    fun amoledIsTrueBlack() {
        assertEquals(0xFF000000.toInt(), Theme.AMOLED.background)
    }

    @Test
    fun noGradientSupportedAndColorsAreOpaque() {
        for (t in Theme.values()) {
            for (c in listOf(t.background, t.surface, t.text, t.accent, t.safe, t.check, t.danger)) {
                assertEquals(0xFF, (c ushr 24) and 0xFF)
            }
        }
    }

    @Test
    fun noPurpleAccent() {
        for (t in Theme.values()) {
            val r = (t.accent shr 16) and 0xFF
            val g = (t.accent shr 8) and 0xFF
            val b = t.accent and 0xFF
            assertTrue("$t aksen tidak boleh ungu", !(r > g + 30 && b > g + 30))
        }
    }

    @Test
    fun resolveFollowsSystemOrExplicitChoice() {
        assertEquals(Theme.DARK, Theme.resolve(Theme.FOLLOW_SYSTEM, true))
        assertEquals(Theme.LIGHT, Theme.resolve(Theme.FOLLOW_SYSTEM, false))
        assertEquals(Theme.LIGHT, Theme.resolve(1, true))
        assertEquals(Theme.DARK, Theme.resolve(2, false))
        assertEquals(Theme.AMOLED, Theme.resolve(3, false))
        assertEquals(Theme.DARK, Theme.resolve(99, true)) // nilai asing = ikut sistem
        assertEquals(Theme.LIGHT, Theme.resolve(-1, false))
    }

    @Test
    fun contrastKnownValues() {
        assertEquals(21.0, Theme.contrast(0xFF000000.toInt(), 0xFFFFFFFF.toInt()), 0.01)
        assertEquals(1.0, Theme.contrast(0xFF123456.toInt(), 0xFF123456.toInt()), 0.0001)
    }
}
