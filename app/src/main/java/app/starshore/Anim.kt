package app.starshore

import android.app.ActivityManager
import android.content.Context
import android.view.Choreographer
import android.view.View
import android.widget.TextView

/**
 * Animasi Starshore. Digerakkan Choreographer, jadi tetap jalan walau skala animasi HP 0.
 * Hanya mengubah alpha, translasi, dan skala (tanpa re-layout). Panggil hanya dari thread UI.
 */
object Anim {
    private val callback: Choreographer.FrameCallback = Choreographer.FrameCallback { t -> engine.tick(t) }
    private val engine: AnimEngine = AnimEngine { Choreographer.getInstance().postFrameCallback(callback) }

    /** HP RAM kecil: durasi dipersingkat, animasi tetap ada. */
    fun init(ctx: Context) {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        engine.durationScale = if (am != null && am.isLowRamDevice) 0.65f else 1f
    }

    /** Hentikan semua animasi (panggil di onPause); view dilompatkan ke keadaan akhir. */
    fun stopAll() = engine.cancelAll(true)

    fun cancel(v: View) = engine.cancel(v, true)

    /** Muncul: transparan -> penuh sambil naik [risePx]. */
    fun fadeUp(v: View, risePx: Float, durationMs: Long = 180, delayMs: Long = 0) {
        v.alpha = 0f
        v.translationY = risePx
        v.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        engine.add(v, durationMs, delayMs, Easing::outCubic, { p ->
            v.alpha = p
            v.translationY = risePx * (1f - p)
        }, {
            v.alpha = 1f
            v.translationY = 0f
            v.setLayerType(View.LAYER_TYPE_NONE, null)
        })
    }

    /** Menghilang: penuh -> transparan sambil turun [fallPx]; [end] dipanggil setelah selesai. */
    fun fadeOut(v: View, fallPx: Float = 0f, durationMs: Long = 160, end: (() -> Unit)? = null) {
        v.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        engine.add(v, durationMs, 0L, Easing::outCubic, { p ->
            v.alpha = 1f - p
            v.translationY = fallPx * p
        }, {
            v.setLayerType(View.LAYER_TYPE_NONE, null)
            end?.invoke()
        })
    }

    /** Tekan tombol: mengecil ke [to] lalu kembali. */
    fun press(v: View, to: Float = 0.96f, durationMs: Long = 140) {
        engine.add(v, durationMs, 0L, Easing::linear, { p ->
            val s = 1f - (1f - to) * Easing.pulse(p)
            v.scaleX = s
            v.scaleY = s
        }, {
            v.scaleX = 1f
            v.scaleY = 1f
        })
    }

    /** Membesar sebentar lalu kembali (kotak centang). */
    fun pop(v: View, peak: Float = 1.15f, durationMs: Long = 120) {
        engine.add(v, durationMs, 0L, Easing::linear, { p ->
            val s = 1f + (peak - 1f) * Easing.pulse(p)
            v.scaleX = s
            v.scaleY = s
        }, {
            v.scaleX = 1f
            v.scaleY = 1f
        })
    }

    /** Angka naik dari [from] ke [to]. [format] mengubah angka jadi teks. */
    fun countUp(tv: TextView, from: Long, to: Long, durationMs: Long = 600, format: (Long) -> String) {
        tv.text = format(from)
        engine.add(tv, durationMs, 0L, Easing::outCubic, { p ->
            tv.text = format(Easing.lerpLong(from, to, p))
        }, {
            tv.text = format(to)
        })
    }
}
