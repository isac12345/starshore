package app.starshore

/** Teks ruang penyimpanan untuk widget dan tombol cepat. Tanpa dependensi Android. */
object SpaceText {
    fun free(s: SpaceInfo): String = if (s.total <= 0L) "-" else fmt(s.free)

    fun detail(s: SpaceInfo): String =
        if (s.total <= 0L) "Tidak bisa membaca ruang" else "dari ${fmt(s.total)}, terpakai ${s.usedPercent}%"

    fun tileSubtitle(s: SpaceInfo): String = if (s.total <= 0L) "Pindai" else "${fmt(s.free)} bebas"
}
