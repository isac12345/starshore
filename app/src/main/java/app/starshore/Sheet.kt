package app.starshore

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Dialog buatan sendiri bertema Shorekeeper. Tidak memakai Dialog sistem, jadi animasinya
 * tetap jalan walau skala animasi HP 0. API mirip AlertDialog.Builder.
 */
class Sheet private constructor(private val act: Activity) {
    fun interface Click {
        fun onClick(sheet: Sheet, which: Int)
    }

    class Builder(private val act: Activity) {
        private var title: CharSequence? = null
        private var message: CharSequence? = null
        private var content: View? = null
        private var items: Array<String>? = null
        private var itemClick: Click? = null
        private var pos: String? = null
        private var posClick: Click? = null
        private var neg: String? = null
        private var negClick: Click? = null

        fun setTitle(t: CharSequence): Builder { title = t; return this }
        fun setMessage(m: CharSequence): Builder { message = m; return this }
        fun setView(v: View): Builder { content = v; return this }
        fun setItems(i: Array<String>, c: Click): Builder { items = i; itemClick = c; return this }
        fun setPositiveButton(t: String, c: Click?): Builder { pos = t; posClick = c; return this }
        fun setNegativeButton(t: String, c: Click?): Builder { neg = t; negClick = c; return this }

        fun show(): Sheet {
            val s = Sheet(act)
            s.build(title, message, content, items, itemClick, pos, posClick, neg, negClick)
            return s
        }
    }

    private val density = act.resources.displayMetrics.density
    private var overlay: FrameLayout? = null
    private var scrim: View? = null
    private var card: View? = null
    private var closing = false

    private fun dp(v: Int): Int = Math.round(v * density)

    private fun round(color: Int, radiusDp: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = dp(radiusDp).toFloat()
        return g
    }

    private class MaxScroll(ctx: android.content.Context, private val maxH: Int) : ScrollView(ctx) {
        override fun onMeasure(w: Int, h: Int) {
            super.onMeasure(w, MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST))
        }
    }

    private fun text(t: CharSequence, sp: Float, color: Int, bold: Boolean): TextView {
        val v = TextView(act)
        v.text = t
        v.textSize = sp
        v.setTextColor(color)
        if (bold) v.setTypeface(v.typeface, android.graphics.Typeface.BOLD)
        return v
    }

    private fun button(label: String, primary: Boolean, onClick: () -> Unit): Button {
        val b = Button(act)
        b.text = label
        b.isAllCaps = false
        b.textSize = 14f
        b.minimumHeight = dp(44)
        b.minHeight = dp(44)
        b.setPadding(dp(20), dp(10), dp(20), dp(10))
        if (primary) {
            b.setTextColor(Shore.INK)
            b.background = round(Shore.STAR, 12)
            b.setTypeface(b.typeface, android.graphics.Typeface.BOLD)
        } else {
            b.setTextColor(Shore.ICE)
            val g = round(Color.TRANSPARENT, 12)
            g.setStroke(dp(1), Shore.LINE)
            b.background = g
        }
        b.setOnClickListener {
            Anim.press(b)
            onClick()
        }
        return b
    }

    private fun build(
        title: CharSequence?, message: CharSequence?, content: View?, items: Array<String>?, itemClick: Click?,
        pos: String?, posClick: Click?, neg: String?, negClick: Click?
    ) {
        current?.removeNow()
        val host = act.findViewById<ViewGroup>(android.R.id.content)
        val dm = act.resources.displayMetrics
        val ov = FrameLayout(act)
        ov.isClickable = true // menelan sentuhan; layar di bawah tidak ikut bereaksi
        val sc = View(act)
        sc.setBackgroundColor(Color.BLACK)
        sc.alpha = 0f
        sc.setOnClickListener { dismiss() }
        ov.addView(sc, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        val c = LinearLayout(act)
        c.orientation = LinearLayout.VERTICAL
        val bg = round(Shore.PANEL, 22)
        bg.setStroke(dp(1), Shore.LINE)
        c.background = bg
        c.setPadding(dp(20), dp(20), dp(20), dp(14))
        c.elevation = dp(8).toFloat()
        c.isClickable = true // sentuhan di kartu tidak menutup dialog

        if (title != null) {
            val t = text(title, 20f, Shore.ICE, true)
            c.addView(t, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).also { it.bottomMargin = dp(10) })
        }

        val body = LinearLayout(act)
        body.orientation = LinearLayout.VERTICAL
        if (message != null) {
            val m = text(message, 15f, Shore.ICE, false)
            m.setLineSpacing(0f, 1.15f)
            body.addView(m)
        }
        if (content != null) {
            (content.parent as? ViewGroup)?.removeView(content)
            body.addView(content)
        }
        if (items != null) {
            for ((i, label) in items.withIndex()) {
                val row = text(label, 16f, Shore.ICE, false)
                row.minimumHeight = dp(48)
                row.gravity = Gravity.CENTER_VERTICAL
                row.setPadding(dp(4), dp(12), dp(4), dp(12))
                row.setOnClickListener {
                    Anim.press(row)
                    dismiss()
                    itemClick?.onClick(this, i)
                }
                body.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
                if (i < items.size - 1) {
                    val line = View(act)
                    line.setBackgroundColor(Shore.LINE)
                    body.addView(line, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1))
                }
            }
        }
        val scroll = MaxScroll(act, (dm.heightPixels * 0.55f).toInt())
        scroll.addView(body, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        c.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        if (pos != null || neg != null) {
            val row = LinearLayout(act)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.END
            if (neg != null) {
                row.addView(button(neg, false) {
                    dismiss()
                    negClick?.onClick(this, -2)
                })
            }
            if (pos != null) {
                row.addView(button(pos, true) {
                    dismiss()
                    posClick?.onClick(this, -1)
                }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).also {
                    if (neg != null) it.leftMargin = dp(10)
                })
            }
            c.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).also { it.topMargin = dp(14) })
        }

        val w = Math.min(dm.widthPixels - dp(40), dp(440))
        ov.addView(c, FrameLayout.LayoutParams(w, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        host.addView(ov, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        overlay = ov
        scrim = sc
        card = c
        current = this

        Anim.run(sc, 200, Easing::outCubic, { p -> sc.alpha = SCRIM * p }, { sc.alpha = SCRIM })
        Anim.popIn(c, 0.94f, dp(18).toFloat(), 260)
    }

    /** Tutup dengan animasi singkat. */
    fun dismiss() {
        val ov = overlay ?: return
        if (closing) return
        closing = true
        val sc = scrim
        val c = card
        if (sc != null) Anim.run(sc, 160, Easing::outCubic, { p -> sc.alpha = SCRIM * (1f - p) }, { sc.alpha = 0f })
        if (c != null) {
            Anim.fadeOut(c, dp(10).toFloat(), 160) { detach(ov) }
        } else {
            detach(ov)
        }
    }

    private fun removeNow() {
        val ov = overlay ?: return
        if (c0() != null) Anim.cancel(c0()!!)
        detach(ov)
    }

    private fun c0(): View? = card

    private fun detach(ov: View) {
        (ov.parent as? ViewGroup)?.removeView(ov)
        overlay = null
        if (current === this) current = null
    }

    companion object {
        private const val SCRIM = 0.62f
        private var current: Sheet? = null

        /** Untuk tombol Kembali: menutup dialog bila ada. True jika ada yang ditutup. */
        fun dismissCurrent(): Boolean {
            val c = current ?: return false
            c.dismiss()
            return true
        }
    }
}
