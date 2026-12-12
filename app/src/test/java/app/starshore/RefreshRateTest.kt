package app.starshore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RefreshRateTest {
    private fun m(id: Int, w: Int, h: Int, hz: Float) = ModeInfo(id, w, h, hz)

    @Test
    fun picksHighestRateAtSameResolution() {
        val modes = listOf(m(1, 720, 1612, 60f), m(2, 720, 1612, 90f), m(3, 720, 1612, 120f))
        assertEquals(3, RefreshRate.pick(modes[0], modes))
        assertEquals(3, RefreshRate.pick(modes[1], modes))
    }

    @Test
    fun alreadyBestMeansNoChange() {
        val modes = listOf(m(1, 720, 1612, 60f), m(2, 720, 1612, 90f))
        assertNull(RefreshRate.pick(modes[1], modes))
    }

    @Test
    fun sixtyHertzOnlyPanelStays() {
        val modes = listOf(m(1, 720, 1612, 60f))
        assertNull(RefreshRate.pick(modes[0], modes))
    }

    @Test
    fun differentResolutionIsIgnored() {
        val modes = listOf(m(1, 720, 1612, 60f), m(2, 1080, 2400, 120f))
        assertNull(RefreshRate.pick(modes[0], modes))
    }

    @Test
    fun ratesAbove120AreCapped() {
        val modes = listOf(m(1, 1080, 2400, 60f), m(2, 1080, 2400, 144f), m(3, 1080, 2400, 120f))
        assertEquals(3, RefreshRate.pick(modes[0], modes))
    }

    @Test
    fun fractionalRatesCountAsEqual() {
        val modes = listOf(m(1, 720, 1612, 59.94f), m(2, 720, 1612, 60f))
        assertNull(RefreshRate.pick(modes[0], modes))
    }

    @Test
    fun emptyListIsSafe() {
        assertNull(RefreshRate.pick(m(1, 720, 1612, 60f), emptyList()))
    }
}
