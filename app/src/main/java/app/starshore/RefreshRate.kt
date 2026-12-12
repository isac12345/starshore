package app.starshore

/** Satu mode layar: id, ukuran, dan laju segar (Hz). */
class ModeInfo(val id: Int, val width: Int, val height: Int, val hz: Float)

/** Memilih laju segar tertinggi (maks. 120 Hz) pada resolusi yang sama. Tanpa dependensi Android. */
object RefreshRate {
    const val MAX_HZ = 120f

    /** Id mode yang sebaiknya dipakai, atau null bila mode sekarang sudah yang terbaik. */
    fun pick(current: ModeInfo, modes: List<ModeInfo>): Int? {
        val best = modes
            .filter { it.width == current.width && it.height == current.height && it.hz <= MAX_HZ + 0.5f }
            .maxByOrNull { it.hz } ?: return null
        return if (best.hz > current.hz + 0.5f) best.id else null
    }
}
