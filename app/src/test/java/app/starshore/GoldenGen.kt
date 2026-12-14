package app.starshore

import java.io.File

/**
 * Pembuat berkas emas untuk daftar video. Hasilnya dipakai tes Kotlin DAN tes Rust, jadi keduanya
 * dipaksa memberi hasil sama. Dibuat dari implementasi Kotlin (acuan).
 *
 * Membuat ulang (dari folder repo):
 *   kotlinc ... GoldenGen.kt VideoList.kt ... && java app.starshore.GoldenGen rust/starshore-core/tests/golden/videolist.tsv
 */
object GoldenGen {
    private const val US = "\u001f"

    class Dataset(val id: String, val entries: List<VideoEntry>)

    private fun e(name: String, folder: String, size: Long, modified: Long) =
        VideoEntry("/r/$folder/$name", name, folder, size, modified)

    private class Lcg(var s: Long) {
        fun next(): Int {
            s = s * 6364136223846793005L + 1442695040888963407L
            return ((s ushr 33) and 0x7fffffff).toInt()
        }
    }

    fun datasets(): List<Dataset> {
        val basic = Dataset(
            "basic",
            listOf(
                e("liburan.mp4", "DCIM/Camera", 50_000_000, 300),
                e("test.mp4", "Download", 5_000_000, 100),
                e("Rekaman Kelas.MP4", "Movies/Kuliah", 900_000_000, 200),
                e("ulang tahun.mp4", "DCIM/Camera", 20_000_000, 400),
                e("akar.mp4", "", 2_000_000, 50)
            )
        )
        val unicode = Dataset(
            "unicode",
            listOf(
                e("\u00C9clair.mp4", "Rekaman", 10, 5),
                e("\u00E9clair.mp4", "rekaman", 10, 5),
                e("\uFF21BC.mp4", "", 7, 5), // huruf lebar penuh (BMP tinggi)
                e("\uD83C\uDFAC film.mp4", "", 7, 5), // emoji (pasangan surrogat)
                e("\u4E2D\u6587.mp4", "\u4E2D", 3, 9),
                e("Stra\u00DFe.mp4", "Fotos", 3, 9),
                e("STRASSE.mp4", "Fotos", 3, 9),
                e("\u03A3IGMA\u03A3.mp4", "Yunani", 1, 1), // sigma akhir
                e("nbsp\u00A0spasi.mp4", "", 1, 1),
                e("A.mp4", "x", 1, 1),
                e("a.mp4", "x", 1, 1),
                e("a.mp4", "x", 1, 1)
            )
        )
        val ties = Dataset(
            "ties",
            listOf(
                e("sama.mp4", "zeta", 5, 5),
                e("sama.mp4", "alfa", 5, 5),
                e("Sama.mp4", "beta", 5, 5),
                e("sama.mp4", "alfa", 5, 5),
                e("lain.mp4", "alfa", 5, 6)
            )
        )
        val g = Lcg(20261214L)
        val words = listOf("liburan", "Kelas", "ULANG", "tahun", "test", "\u00E9clair", "\uD83C\uDFACfilm", "a", "B", "Camera", "kuliah", "rekaman")
        val folders = listOf("", "DCIM/Camera", "Download", "Movies/Kuliah", "Pictures", "WhatsApp/Media/Videos", "\u4E2D/baru")
        val random = ArrayList<VideoEntry>()
        for (i in 0 until 240) {
            val n = words[g.next() % words.size] + " " + words[g.next() % words.size] + ".mp4"
            random.add(e(n, folders[g.next() % folders.size], (g.next() % 500).toLong(), (g.next() % 40).toLong()))
        }
        return listOf(basic, unicode, ties, Dataset("random", random))
    }

    val queries: List<String> = listOf(
        "", "   ", "a", "TEST", "camera", "camera libur", "kuliah", "kelas", "\u00E9clair", "\u00C9CLAIR",
        "film", "\u4E2D", "strasse", "stra\u00DFe", "sigma", "\u03C3", "nbsp", "zzz", "sama", "  libur   an ", "mp4", "x"
    )

    private fun toks(q: String) = VideoList.tokens(q).joinToString(US)

    fun generate(): String {
        val sb = StringBuilder()
        sb.append("# Berkas emas daftar video. Dibuat oleh GoldenGen (Kotlin). Jangan diubah tangan.\n")
        for (d in datasets()) {
            sb.append("DATASET\t${d.id}\n")
            // E, nama, folder, ukuran, waktu, hay dan key (huruf kecil dari Kotlin; Rust tidak mengubah huruf)
            for (en in d.entries) {
                val hay = (en.name + " " + en.folder).lowercase()
                sb.append("E\t${en.name}\t${en.folder}\t${en.size}\t${en.modified}\t$hay\t${en.name.lowercase()}\n")
            }
            val chips = VideoList.chipCountsKt(d.entries)
            sb.append("CHIPS")
            for ((f, c) in chips) sb.append("\t$f\t$c")
            sb.append("\n")
            val folderOptions: List<String?> = listOf(null) + d.entries.map { it.folder }.distinct().take(3)
            for (q in queries) {
                for (f in folderOptions) {
                    for (s in VideoSort.values()) {
                        val res = VideoList.sortKt(VideoList.filterKt(d.entries, q, f), s)
                        val idx = res.map { r -> d.entries.indexOfFirst { it === r } }
                        sb.append("Q\t$q\t${toks(q)}\t${if (f == null) "*" else "=$f"}\t${s.ordinal}\t${idx.joinToString(",")}\n")
                    }
                }
            }
            sb.append("END\n")
        }
        return sb.toString()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val text = generate()
        if (args.isNotEmpty()) File(args[0]).writeText(text) else print(text)
    }
}
