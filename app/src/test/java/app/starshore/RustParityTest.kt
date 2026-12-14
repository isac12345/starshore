package app.starshore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Membandingkan jalur Rust (lewat JNI sungguhan) dengan jalur Kotlin. Hanya berjalan bila library host
 * dimuat (java.library.path berisi libstarshore_core.so); selain itu dilewati dan tes emas tetap menjaga paritas.
 */
class RustParityTest {
    private class Lcg(var s: Long) {
        fun next(): Int {
            s = s * 6364136223846793005L + 1442695040888963407L
            return ((s ushr 33) and 0x7fffffff).toInt()
        }
    }

    private fun same(a: List<VideoEntry>, b: List<VideoEntry>): Boolean =
        a.size == b.size && a.indices.all { a[it] === b[it] }

    @Test
    fun nativeLibraryIsLoadedWhenCiRequiresIt() {
        // CI mengisi STARSHORE_REQUIRE_NATIVE=1 dan menyediakan library host; tanpa ini tes paritas diam-diam terlewat.
        if (System.getenv("STARSHORE_REQUIRE_NATIVE") == "1") {
            assertTrue("library Rust tidak termuat padahal CI mewajibkannya", RustVideoList.available)
        }
    }

    @Test
    fun nativeAndKotlinAgreeOnTheGoldenData() {
        if (!RustVideoList.available) return
        for (d in GoldenGen.datasets()) {
            val folderOptions: List<String?> = listOf(null) + d.entries.map { it.folder }.distinct()
            for (q in GoldenGen.queries) {
                for (f in folderOptions) {
                    for (s in VideoSort.values()) {
                        val viaRust = RustVideoList.search(d.entries, VideoList.tokens(q), f, s)
                        assertNotNull("Rust tidak dipakai (null) untuk dataset ${d.id}", viaRust)
                        val kt = VideoList.sortKt(VideoList.filterKt(d.entries, q, f), s)
                        val rs = viaRust!!.map { d.entries[it] }
                        assertTrue("beda: dataset ${d.id}, kueri '$q', folder $f, urut $s", same(kt, rs))
                    }
                }
            }
            val ktChips = VideoList.chipCountsKt(d.entries)
            assertEquals(ktChips, RustVideoList.chipCounts(d.entries))
        }
    }

    @Test
    fun nativeAndKotlinAgreeOnRandomData() {
        if (!RustVideoList.available) return
        val g = Lcg(777L)
        val alphabet = listOf("a", "B", "k", "\u00E9", "\u00C9", "\u4E2D", "\uD83C\uDFAC", " ", "-", "1", "\u03A3", "\u00DF", "x", "\u00A0")
        fun word(n: Int): String = (0 until n).joinToString("") { alphabet[g.next() % alphabet.size] }
        repeat(6) { round ->
            val entries = (0 until 400).map { i ->
                VideoEntry("/p/$i", word(1 + g.next() % 8) + ".mp4", word(g.next() % 6), (g.next() % 100).toLong(), (g.next() % 30).toLong())
            }
            repeat(40) {
                val q = word(g.next() % 4)
                val folder: String? = if (g.next() % 3 == 0) entries[g.next() % entries.size].folder else null
                for (s in VideoSort.values()) {
                    val kt = VideoList.sortKt(VideoList.filterKt(entries, q, folder), s)
                    val viaRust = RustVideoList.search(entries, VideoList.tokens(q), folder, s)
                    assertNotNull(viaRust)
                    assertTrue("beda pada acak ronde $round kueri '$q'", same(kt, viaRust!!.map { entries[it] }))
                }
            }
            assertEquals(VideoList.chipCountsKt(entries), RustVideoList.chipCounts(entries))
        }
    }

    @Test
    fun publicApiGivesTheSameAnswerWithAndWithoutRust() {
        val data = GoldenGen.datasets().first { it.id == "random" }.entries
        for (q in listOf("", "camera", "libur", "kuliah x")) {
            for (s in VideoSort.values()) {
                RustVideoList.enabled = true
                val withRust = VideoList.search(data, q, null, s)
                RustVideoList.enabled = false
                val without = VideoList.search(data, q, null, s)
                RustVideoList.enabled = true
                assertTrue(same(withRust, without))
            }
        }
        RustVideoList.enabled = false
        val a = VideoList.chips(data)
        RustVideoList.enabled = true
        val b = VideoList.chips(data)
        assertEquals(a.map { it.label }, b.map { it.label })
        assertEquals(a.map { it.folder }, b.map { it.folder })
    }

    @Test
    fun badInputFallsBackInsteadOfCrashing() {
        if (!RustVideoList.available) return
        // Array berbeda panjang -> Rust mengembalikan null (bukan crash)
        val r = RustVideoList.nativeSearch(arrayOf("a", "b"), arrayOf("a", "b"), arrayOf("x"), longArrayOf(1, 2), longArrayOf(1, 2), arrayOf(), false, "", 0)
        assertEquals(null, r)
        val bad = RustVideoList.nativeSearch(arrayOf("a"), arrayOf("a"), arrayOf("x"), longArrayOf(1), longArrayOf(1), arrayOf(), false, "", 9)
        assertEquals(null, bad) // kode urut tidak dikenal
        assertEquals(RustVideoList.EXPECTED_ABI, RustVideoList.nativeVersion())
    }

    @Test
    fun manyEntriesDoNotExhaustLocalReferences() {
        if (!RustVideoList.available) return
        // ART hanya mengizinkan sekitar 512 local ref sekaligus; 5000 entri membuktikan referensi dibersihkan per elemen.
        val entries = (0 until 5000).map { VideoEntry("/p/$it", "video$it.mp4", "dir${it % 7}", it.toLong(), it.toLong()) }
        val r = RustVideoList.search(entries, listOf("video"), null, VideoSort.NAME)
        assertNotNull(r)
        assertEquals(5000, r!!.size)
        assertEquals(7, RustVideoList.chipCounts(entries)!!.size) // dir0..dir6
    }
}
