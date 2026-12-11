package app.starshore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShoreTest {
    @Test
    fun textIsReadableOnInkAndPanel() {
        for (bg in listOf(Shore.INK, Shore.PANEL)) {
            for ((n, c) in listOf(
                "ICE" to Shore.ICE, "MUTE" to Shore.MUTE, "STAR" to Shore.STAR,
                "MOON" to Shore.MOON, "OK" to Shore.OK, "WARN" to Shore.WARN, "DANGER" to Shore.DANGER
            )) {
                assertTrue("$n di atas ${Integer.toHexString(bg)}: ${Shore.contrast(c, bg)}", Shore.contrast(c, bg) >= 4.5)
            }
        }
    }

    @Test
    fun inkTextOnGoldButtonIsReadable() {
        assertTrue(Shore.contrast(Shore.INK, Shore.STAR) >= 7.0)
    }

    @Test
    fun allColorsOpaqueAndNoPurple() {
        for (c in listOf(Shore.INK, Shore.PANEL, Shore.LINE, Shore.ICE, Shore.MUTE, Shore.STAR, Shore.STAR_SOFT, Shore.MOON, Shore.OK, Shore.WARN)) {
            assertEquals(0xFF, (c ushr 24) and 0xFF)
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            // ungu = merah dan biru sama-sama jauh di atas hijau
            assertTrue("bukan ungu: ${Integer.toHexString(c)}", !(r > g + 30 && b > g + 30))
        }
    }

    @Test
    fun goldIsTheAccent() {
        // emas: merah paling tinggi, biru paling rendah
        val c = Shore.STAR
        assertTrue(((c shr 16) and 0xFF) > ((c shr 8) and 0xFF) && ((c shr 8) and 0xFF) > (c and 0xFF))
    }
}
