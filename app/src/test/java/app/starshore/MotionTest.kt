package app.starshore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionTest {
    /** Jam palsu: tiap frame maju 16 ms; berhenti bila tidak ada frame diminta. */
    private class Rig {
        var requested = 0
        var now = 1_000_000_000L
        val engine = AnimEngine { requested++ }
        fun run(frames: Int, stepMs: Long = 16) {
            var n = 0
            while (requested > 0 && n < frames) {
                requested--
                engine.tick(now)
                now += stepMs * 1_000_000L
                n++
            }
        }
    }

    @Test
    fun easingBoundsAndShape() {
        assertEquals(0f, Easing.outCubic(0f), 0.0001f)
        assertEquals(1f, Easing.outCubic(1f), 0.0001f)
        assertEquals(0f, Easing.outCubic(-3f), 0.0001f)
        assertEquals(1f, Easing.outCubic(9f), 0.0001f)
        var prev = -1f
        for (i in 0..100) {
            val v = Easing.outCubic(i / 100f)
            assertTrue(v >= prev)
            prev = v
        }
        assertTrue(Easing.outCubic(0.5f) > 0.5f) // ease-out: cepat di awal
    }

    @Test
    fun pulseGoesUpAndBack() {
        assertEquals(0f, Easing.pulse(0f), 0.0001f)
        assertEquals(1f, Easing.pulse(0.5f), 0.0001f)
        assertEquals(0f, Easing.pulse(1f), 0.0001f)
    }

    @Test
    fun lerpLongIsExactAtEnds() {
        assertEquals(10L, Easing.lerpLong(10, 52, 0f))
        assertEquals(52L, Easing.lerpLong(10, 52, 1f))
        assertEquals(31L, Easing.lerpLong(10, 52, 0.5f))
        assertEquals(52L, Easing.lerpLong(10, 52, 7f))
    }

    @Test
    fun animationRunsToOneAndCallsEndOnce() {
        val r = Rig()
        val seen = ArrayList<Float>()
        var ended = 0
        r.engine.add(null, 160, 0, Easing::linear, { seen.add(it) }, { ended++ })
        r.run(100)
        assertEquals(1f, seen.last(), 0.0001f)
        assertEquals(1, ended)
        assertFalse(r.engine.isRunning())
        for (i in 1 until seen.size) assertTrue(seen[i] >= seen[i - 1])
        assertTrue(seen.size in 10..12) // 160 ms / 16 ms per frame + frame awal
    }

    @Test
    fun noFrameIsRequestedWhenIdle() {
        val r = Rig()
        r.engine.add(null, 32, 0, Easing::linear, { }, null)
        r.run(50)
        assertEquals(0, r.requested)
        assertFalse(r.engine.isRunning())
    }

    @Test
    fun zeroDurationFinishesOnFirstFrame() {
        val r = Rig()
        var last = -1f
        r.engine.add(null, 0, 0, Easing::linear, { last = it }, null)
        r.run(1)
        assertEquals(1f, last, 0.0001f)
        assertFalse(r.engine.isRunning())
    }

    @Test
    fun delayHoldsStartThenRuns() {
        val r = Rig()
        val seen = ArrayList<Float>()
        r.engine.add(null, 64, 80, Easing::linear, { seen.add(it) }, null)
        r.run(4) // 0, 16, 32, 48 ms: masih dalam jeda
        assertTrue(seen.isEmpty())
        r.run(30)
        assertEquals(1f, seen.last(), 0.0001f)
    }

    @Test
    fun sameKeyReplacesAndFinishesPrevious() {
        val r = Rig()
        val key = Any()
        var firstLast = -1f
        var firstEnded = 0
        r.engine.add(key, 1000, 0, Easing::linear, { firstLast = it }, { firstEnded++ })
        r.run(2)
        r.engine.add(key, 100, 0, Easing::linear, { }, null)
        assertEquals(1f, firstLast, 0.0001f) // dilompatkan ke akhir, view tidak menggantung
        assertEquals(1, firstEnded)
    }

    @Test
    fun cancelAllWithFinishJumpsToEnd() {
        val r = Rig()
        var a = -1f
        var b = -1f
        r.engine.add("a", 500, 0, Easing::linear, { a = it }, null)
        r.engine.add("b", 500, 0, Easing::linear, { b = it }, null)
        r.run(1)
        r.engine.cancelAll(true)
        assertEquals(1f, a, 0.0001f)
        assertEquals(1f, b, 0.0001f)
        assertFalse(r.engine.isRunning())
    }

    @Test
    fun cancelAllWithoutFinishLeavesViewsAlone() {
        val r = Rig()
        var a = -1f
        r.engine.add("a", 500, 0, Easing::linear, { a = it }, null)
        r.run(2)
        val before = a
        r.engine.cancelAll(false)
        r.run(10)
        assertEquals(before, a, 0.0001f)
    }

    @Test
    fun lowRamScaleShortensDuration() {
        val r = Rig()
        r.engine.durationScale = 0.5f
        val seen = ArrayList<Float>()
        r.engine.add(null, 320, 0, Easing::linear, { seen.add(it) }, null)
        r.run(100)
        assertTrue(seen.size in 9..12) // ~160 ms bukan 320 ms
    }

    @Test
    fun jobAddedInsideUpdateRunsNextFrame() {
        val r = Rig()
        var innerDone = false
        r.engine.add(null, 16, 0, Easing::linear, {
            if (it >= 1f && !innerDone) {
                r.engine.add(null, 16, 0, Easing::linear, { }, { innerDone = true })
            }
        }, null)
        r.run(20)
        assertTrue(innerDone)
    }

    @Test
    fun countUpValuesAreMonotonicAndExact() {
        val r = Rig()
        val vals = ArrayList<Long>()
        r.engine.add(null, 300, 0, Easing::outCubic, { vals.add(Easing.lerpLong(0, 52_000_000, it)) }, null)
        r.run(60)
        for (i in 1 until vals.size) assertTrue(vals[i] >= vals[i - 1])
        assertEquals(52_000_000L, vals.last())
    }

    @Test
    fun animationScaleOfSystemIsIrrelevantToEngine() {
        // Mesin hanya bergantung pada waktu frame; tidak ada pembacaan Settings sama sekali.
        val r = Rig()
        var done = false
        r.engine.add(null, 180, 0, Easing::outCubic, { }, { done = true })
        r.run(50)
        assertTrue(done)
    }

    @Test
    fun newEasingsStayInRangeAndHitEnds() {
        for (f in listOf<(Float) -> Float>(Easing::outQuint, Easing::outBack)) {
            assertEquals(0f, f(0f), 0.0001f)
            assertEquals(1f, f(1f), 0.0001f)
        }
        assertTrue(Easing.outBack(0.7f) > 1f) // melewati target sedikit
        var prev = -1f
        for (i in 0..100) {
            val v = Easing.outQuint(i / 100f)
            assertTrue(v >= prev)
            prev = v
        }
    }

    @Test
    fun waveIsZeroAtEndsAndOneInTheMiddle() {
        assertEquals(0f, Easing.wave(0f), 0.0001f)
        assertEquals(1f, Easing.wave(0.5f), 0.0001f)
        assertEquals(0f, Easing.wave(1f), 0.0001f)
    }

    @Test
    fun repeatingAnimationKeepsRunningUntilCancelled() {
        val r = Rig()
        var cycles = 0
        var last = 0f
        r.engine.add("loop", 64, 0, Easing::linear, { if (it < last) cycles++; last = it }, null, true)
        r.run(60)
        assertTrue(cycles >= 3) // beberapa putaran penuh
        assertTrue(r.engine.isRunning())
        r.engine.cancelRepeating()
        assertFalse(r.engine.isRunning())
        val before = cycles
        r.run(20)
        assertEquals(before, cycles)
    }

    @Test
    fun cancelRepeatingLeavesOneShotAnimations() {
        val r = Rig()
        var done = false
        r.engine.add("loop", 64, 0, Easing::linear, { }, null, true)
        r.engine.add("once", 64, 0, Easing::linear, { }, { done = true })
        r.engine.cancelRepeating()
        r.run(30)
        assertTrue(done)
        assertFalse(r.engine.isRunning())
    }
}
