package app.starshore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Berkas emas dipakai bersama tes Rust. Tes ini menjaga agar berkasnya tetap sesuai kode Kotlin. */
class VideoListGoldenTest {
    companion object {
        fun goldenFile(): File {
            var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
            while (dir != null) {
                val f = File(dir, "rust/starshore-core/tests/golden/videolist.tsv")
                if (f.isFile) return f
                dir = dir.parentFile
            }
            throw AssertionError("rust/starshore-core/tests/golden/videolist.tsv tidak ditemukan dari ${System.getProperty("user.dir")}")
        }
    }

    @Test
    fun goldenFileMatchesTheKotlinReference() {
        val onDisk = goldenFile().readText().replace("\r\n", "\n")
        assertEquals(
            "Berkas emas tidak sesuai kode Kotlin. Jalankan GoldenGen untuk membuat ulang, lalu periksa tes Rust.",
            GoldenGen.generate(), onDisk
        )
    }

    @Test
    fun goldenCoversTheInterestingCases() {
        val text = goldenFile().readText()
        assertTrue(text.lines().count { it.startsWith("Q\t") } > 1000)
        for (marker in listOf("DATASET\tunicode", "DATASET\tties", "DATASET\trandom", "\uD83C\uDFAC", "\u03A3IGMA", "nbsp")) {
            assertTrue("kasus hilang: $marker", text.contains(marker))
        }
    }

    @Test
    fun sortCodesMatchTheRustSide() {
        // Rust memetakan 0 terbaru, 1 terbesar, 2 nama. Urutan enum Kotlin tidak boleh berubah tanpa mengubah Rust.
        assertEquals(0, VideoSort.NEWEST.ordinal)
        assertEquals(1, VideoSort.LARGEST.ordinal)
        assertEquals(2, VideoSort.NAME.ordinal)
    }
}
