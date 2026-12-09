package app.starshore

/** Format ukuran dan waktu. Tanpa dependensi Android. */
fun fmt(b: Long): String = when {
    b >= 1_000_000_000L -> "%.1f GB".format(b / 1e9)
    b >= 1_000_000L -> "%.0f MB".format(b / 1e6)
    b >= 1_000L -> "%.0f KB".format(b / 1e3)
    else -> "$b B"
}

fun mmss(s: Long): String = "%d:%02d".format(s / 60, s % 60)
