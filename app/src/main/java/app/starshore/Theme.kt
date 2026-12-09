package app.starshore

/** Tiga tema: Terang, Gelap, AMOLED. Warna rata, tanpa gradasi, tanpa neon. Nilai ARGB. */
enum class Theme(
    val background: Int,
    val surface: Int,
    val text: Int,
    val textSecondary: Int,
    val accent: Int,
    val safe: Int,
    val check: Int,
    val danger: Int,
    /** Warna teks di atas tombol beraksen. */
    val onAccent: Int
) {
    LIGHT(
        0xFFF7F7F4.toInt(), 0xFFFFFFFF.toInt(), 0xFF17181B.toInt(), 0xFF5F6368.toInt(),
        0xFF0F766E.toInt(), 0xFF15803D.toInt(), 0xFFB45309.toInt(), 0xFFB91C1C.toInt(), 0xFFFFFFFF.toInt()
    ),
    DARK(
        0xFF121316.toInt(), 0xFF1B1D21.toInt(), 0xFFECEDEF.toInt(), 0xFFA1A6AE.toInt(),
        0xFF5EEAD4.toInt(), 0xFF4ADE80.toInt(), 0xFFFBBF24.toInt(), 0xFFF87171.toInt(), 0xFF121316.toInt()
    ),
    AMOLED(
        0xFF000000.toInt(), 0xFF0E0F11.toInt(), 0xFFF2F2F2.toInt(), 0xFFA1A6AE.toInt(),
        0xFF5EEAD4.toInt(), 0xFF4ADE80.toInt(), 0xFFFBBF24.toInt(), 0xFFF87171.toInt(), 0xFF000000.toInt()
    );

    companion object {
        /** Pilihan tersimpan: 0 ikut sistem, 1 terang, 2 gelap, 3 AMOLED. Nilai di luar itu = ikut sistem. */
        const val FOLLOW_SYSTEM = 0

        fun resolve(pref: Int, systemDark: Boolean): Theme = when (pref) {
            1 -> LIGHT
            2 -> DARK
            3 -> AMOLED
            else -> if (systemDark) DARK else LIGHT
        }

        private fun lin(c: Int): Double {
            val v = c / 255.0
            return if (v <= 0.03928) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
        }

        fun luminance(argb: Int): Double =
            0.2126 * lin((argb shr 16) and 0xFF) + 0.7152 * lin((argb shr 8) and 0xFF) + 0.0722 * lin(argb and 0xFF)

        /** Rasio kontras WCAG antara dua warna. */
        fun contrast(a: Int, b: Int): Double {
            val la = luminance(a)
            val lb = luminance(b)
            return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05)
        }
    }
}
