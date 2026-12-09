package app.starshore

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.min

class StorageRing @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    var trackColor: Int = 0
        set(value) { field = value; invalidate() }
    var barColor: Int = 0
        set(value) { field = value; invalidate() }

    var progress: Float = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val rect = RectF()
    private var anim: ValueAnimator? = null

    fun sweep(target: Float, animate: Boolean) {
        anim?.cancel()
        val end = target.coerceIn(0f, 1f)
        if (!animate) {
            progress = end
            return
        }
        anim = ValueAnimator.ofFloat(progress, end).apply {
            duration = 700
            interpolator = DecelerateInterpolator()
            addUpdateListener { progress = it.animatedValue as Float }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        anim?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val size = min(width, height).toFloat()
        if (size <= 0f) return
        val stroke = size * 0.08f
        paint.strokeWidth = stroke
        val half = stroke / 2f
        rect.set(half, half, size - half, size - half)
        val save = canvas.save()
        canvas.translate((width - size) / 2f, (height - size) / 2f)

        paint.color = trackColor
        canvas.drawArc(rect, 0f, 360f, false, paint)
        if (progress > 0f) {
            paint.color = barColor
            canvas.drawArc(rect, -90f, 360f * progress, false, paint)
        }
        canvas.restoreToCount(save)
    }
}
