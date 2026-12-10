package app.starshore

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.Locale

class SpaceTextTest {
    @Before
    fun locale() {
        Locale.setDefault(Locale.US)
    }

    @Test
    fun normalCase() {
        val s = SpaceInfo(128_000_000_000L, 23_400_000_000L)
        assertEquals("23.4 GB", SpaceText.free(s))
        assertEquals("dari 128.0 GB, terpakai 82%", SpaceText.detail(s))
        assertEquals("23.4 GB bebas", SpaceText.tileSubtitle(s))
    }

    @Test
    fun unreadableStorageNeverShowsGarbage() {
        val s = SpaceInfo(0, 0)
        assertEquals("-", SpaceText.free(s))
        assertEquals("Tidak bisa membaca ruang", SpaceText.detail(s))
        assertEquals("Pindai", SpaceText.tileSubtitle(s))
    }

    @Test
    fun fullStorage() {
        val s = SpaceInfo(64_000_000_000L, 0)
        assertEquals("0 B", SpaceText.free(s))
        assertEquals("dari 64.0 GB, terpakai 100%", SpaceText.detail(s))
    }
}
