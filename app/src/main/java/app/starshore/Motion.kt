package app.starshore

/** Easing dan mesin animasi murni (tanpa Android) supaya bisa diuji dengan jam palsu. */
object Easing {
    fun linear(t: Float): Float = t.coerceIn(0f, 1f)

    /** Mulai cepat, berhenti halus. */
    fun outCubic(t: Float): Float {
        val x = 1f - t.coerceIn(0f, 1f)
        return 1f - x * x * x
    }

    /** Naik 1.0 -> puncak -> 1.0; dipakai untuk kotak centang dan denyut tombol. */
    fun pulse(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return if (x < 0.5f) outCubic(x * 2f) else outCubic((1f - x) * 2f)
    }

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun lerpLong(a: Long, b: Long, t: Float): Long = a + Math.round((b - a).toDouble() * t.coerceIn(0f, 1f))
}

/**
 * Menjalankan animasi per frame dari jam eksternal (Choreographer di Android, jam palsu di tes).
 * TIDAK memakai ValueAnimator, jadi tidak ikut skala animasi sistem (tetap jalan saat skala 0).
 */
class AnimEngine(private val requestFrame: () -> Unit) {
    private class Job(
        val key: Any?,
        val durNs: Long,
        val delayNs: Long,
        val ease: (Float) -> Float,
        val update: (Float) -> Unit,
        val end: (() -> Unit)?
    ) {
        var start = -1L
    }

    private val jobs = ArrayList<Job>()
    private var scheduled = false

    /** Pengali durasi: 1 normal, kurang dari 1 untuk HP RAM kecil. */
    var durationScale = 1f

    fun isRunning(): Boolean = jobs.isNotEmpty()

    fun add(
        key: Any?,
        durationMs: Long,
        delayMs: Long = 0L,
        ease: (Float) -> Float = Easing::outCubic,
        update: (Float) -> Unit,
        end: (() -> Unit)? = null
    ) {
        if (key != null) cancel(key, true)
        val dur = Math.round(durationMs * durationScale.toDouble()).coerceAtLeast(0L) * 1_000_000L
        jobs.add(Job(key, dur, delayMs.coerceAtLeast(0L) * 1_000_000L, ease, update, end))
        schedule()
    }

    /** Batalkan animasi dengan [key]. Jika [finish], lompat ke keadaan akhir dulu supaya view tidak menggantung. */
    fun cancel(key: Any, finish: Boolean) {
        val it = jobs.iterator()
        val done = ArrayList<Job>()
        while (it.hasNext()) {
            val j = it.next()
            if (j.key == key) {
                it.remove()
                done.add(j)
            }
        }
        if (finish) for (j in done) finishJob(j)
    }

    fun cancelAll(finish: Boolean) {
        val copy = ArrayList(jobs)
        jobs.clear()
        if (finish) for (j in copy) finishJob(j)
    }

    private fun finishJob(j: Job) {
        j.update(j.ease(1f))
        j.end?.invoke()
    }

    private fun schedule() {
        if (scheduled) return
        scheduled = true
        requestFrame()
    }

    /** Panggil dari callback frame dengan waktu frame (nanodetik). */
    fun tick(nowNanos: Long) {
        scheduled = false
        val snapshot = ArrayList(jobs)
        for (j in snapshot) {
            if (!jobs.contains(j)) continue // dibatalkan oleh update job lain
            if (j.start < 0L) j.start = nowNanos
            val elapsed = nowNanos - j.start - j.delayNs
            if (elapsed < 0L) continue
            val t = if (j.durNs <= 0L) 1f else (elapsed.toDouble() / j.durNs.toDouble()).toFloat().coerceIn(0f, 1f)
            j.update(j.ease(t))
            if (t >= 1f) {
                jobs.remove(j)
                j.end?.invoke()
            }
        }
        if (jobs.isNotEmpty()) schedule()
    }
}
