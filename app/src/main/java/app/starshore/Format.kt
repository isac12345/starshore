package app.starshore

/** Format ukuran dan waktu. Tanpa dependensi Android. */
fun fmt(b: Long): String = when {
    b >= 1_000_000_000L -> "%.1f GB".format(b / 1e9)
    b >= 1_000_000L -> "%.0f MB".format(b / 1e6)
    b >= 1_000L -> "%.0f KB".format(b / 1e3)
    else -> "$b B"
}

fun mmss(s: Long): String = "%d:%02d".format(s / 60, s % 60)

/** Matematika gambar murni (tanpa Android). */
object ImageMath {
    /** inSampleSize terbesar (pangkat dua) yang hasilnya tetap minimal selebar [reqW] dan setinggi [reqH]. */
    fun sampleSize(w: Int, h: Int, reqW: Int, reqH: Int): Int {
        if (w <= 0 || h <= 0 || reqW <= 0 || reqH <= 0) return 1
        var size = 1
        while (w / (size * 2) >= reqW && h / (size * 2) >= reqH) size *= 2
        return size
    }
}
