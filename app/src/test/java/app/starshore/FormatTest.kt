package app.starshore

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.Locale

class FormatTest {
    @Before
    fun locale() {
        Locale.setDefault(Locale.US)
    }

    @Test
    fun sizes() {
        assertEquals("0 B", fmt(0))
        assertEquals("999 B", fmt(999))
        assertEquals("1 KB", fmt(1_000))
        assertEquals("500 MB", fmt(500_000_000))
        assertEquals("1.5 GB", fmt(1_500_000_000))
    }

    @Test
    fun time() {
        assertEquals("0:00", mmss(0))
        assertEquals("1:05", mmss(65))
        assertEquals("12:00", mmss(720))
    }
}
