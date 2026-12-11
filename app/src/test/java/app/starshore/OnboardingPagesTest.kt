package app.starshore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingPagesTest {
    @Test
    fun threeShortPages() {
        assertEquals(3, OnboardingPages.pages.size)
        for (p in OnboardingPages.pages) {
            assertTrue(p.title.isNotEmpty() && p.title.length <= 12)
            assertTrue(p.body.length in 20..120)
        }
        assertEquals(listOf("Bersihkan", "Kompres", "Aman"), OnboardingPages.pages.map { it.title })
    }

    @Test
    fun noTechnicalJargon() {
        val banned = listOf("hevc", "h.264", "bitrate", "fstrim", "trim", "shizuku", "root", "codec", "apk")
        for (p in OnboardingPages.pages) {
            val text = (p.title + " " + p.body).lowercase()
            for (w in banned) assertFalse("$w di '${p.title}'", text.contains(w))
        }
    }

    @Test
    fun lastPageDetection() {
        assertFalse(OnboardingPages.isLast(0))
        assertFalse(OnboardingPages.isLast(1))
        assertTrue(OnboardingPages.isLast(2))
        assertTrue(OnboardingPages.isLast(9))
    }
}
