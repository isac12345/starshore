package app.starshore

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.Locale

class SummaryTest {
    @Before
    fun locale() {
        Locale.setDefault(Locale.US)
    }

    @Test
    fun balancedPreset() {
        assertEquals(
            "Hemat ruang \u00B7 720p \u00B7 FPS asli \u00B7 otomatis 55% \u00B7 audio asli",
            Summary.compress(0, 720, 0, 0, 55, 25, 3.5f, 0)
        )
    }

    @Test
    fun targetSizeAndManualAndAudio() {
        assertEquals(
            "Paling kompatibel \u00B7 resolusi asli \u00B7 30 fps \u00B7 target 25 MB \u00B7 audio 64k",
            Summary.compress(1, 0, 30, 1, 55, 25, 3.5f, 1)
        )
        assertEquals(
            "Paling kompatibel \u00B7 1080p \u00B7 60 fps \u00B7 manual 3.5 Mbps \u00B7 tanpa audio",
            Summary.compress(1, 1080, 60, 2, 55, 25, 3.5f, 2)
        )
    }
}
