package app.starshore

/** Ringkasan pengaturan kompres satu baris. Tanpa dependensi Android. */
object Summary {
    fun compress(codec: Int, res: Int, fps: Int, mode: Int, pct: Int, targetMb: Int, br: Float, aud: Int): String {
        val c = if (codec == 0) "Hemat ruang" else "Paling kompatibel"
        val r = if (res <= 0) "resolusi asli" else "${res}p"
        val f = if (fps <= 0) "FPS asli" else "$fps fps"
        val m = when (mode) {
            1 -> "target $targetMb MB"
            2 -> "manual " + "%.1f".format(br) + " Mbps"
            else -> "otomatis $pct%"
        }
        val a = when (aud) {
            1 -> "audio 64k"
            2 -> "tanpa audio"
            else -> "audio asli"
        }
        return listOf(c, r, f, m, a).joinToString(" \u00B7 ")
    }
}
