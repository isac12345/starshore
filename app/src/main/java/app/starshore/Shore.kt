package app.starshore

/** Palet tema Shorekeeper: navy malam, es biru, emas kupu-kupu. Semua warna opak (ARGB). */
object Shore {
    const val INK = 0xFF060A16.toInt()
    const val PANEL = 0xFF0C1528.toInt()
    const val LINE = 0xFF1E2E4F.toInt()
    const val ICE = 0xFFE8F2FF.toInt()
    const val MUTE = 0xFF93A9C9.toInt()
    const val STAR = 0xFFE9BC6A.toInt()
    const val STAR_SOFT = 0xFFC9973F.toInt()
    const val MOON = 0xFF7CC4E8.toInt()
    const val OK = 0xFF72E0C4.toInt()
    const val WARN = 0xFFF59E5B.toInt()
    const val DANGER = 0xFFF87171.toInt()

    private fun lin(c: Int): Double {
        val v = c / 255.0
        return if (v <= 0.03928) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
    }

    private fun lum(argb: Int): Double =
        0.2126 * lin((argb shr 16) and 0xFF) + 0.7152 * lin((argb shr 8) and 0xFF) + 0.0722 * lin(argb and 0xFF)

    /** Rasio kontras WCAG. */
    fun contrast(a: Int, b: Int): Double {
        val la = lum(a)
        val lb = lum(b)
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05)
    }
}
