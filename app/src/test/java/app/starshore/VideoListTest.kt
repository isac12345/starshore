package app.starshore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class VideoListTest {
    @Before
    fun env() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    private fun e(name: String, folder: String, size: Long, modified: Long) =
        VideoEntry("/r/$folder/$name", name, folder, size, modified)

    private val all = listOf(
        e("liburan.mp4", "DCIM/Camera", 50_000_000, 300),
        e("test.mp4", "Download", 5_000_000, 100),
        e("Rekaman Kelas.MP4", "Movies/Kuliah", 900_000_000, 200),
        e("ulang tahun.mp4", "DCIM/Camera", 20_000_000, 400),
        e("akar.mp4", "", 2_000_000, 50)
    )

    @Test
    fun searchMatchesNameAndFolderCaseInsensitive() {
        assertEquals(listOf("test.mp4"), VideoList.filter(all, "TEST", null).map { it.name })
        assertEquals(listOf("liburan.mp4", "ulang tahun.mp4"), VideoList.filter(all, "camera", null).map { it.name })
        assertEquals(listOf("Rekaman Kelas.MP4"), VideoList.filter(all, "kuliah", null).map { it.name })
    }

    @Test
    fun searchRequiresAllWords() {
        assertEquals(listOf("liburan.mp4"), VideoList.filter(all, "camera libur", null).map { it.name })
        assertTrue(VideoList.filter(all, "camera test", null).isEmpty())
        assertEquals(5, VideoList.filter(all, "   ", null).size)
    }

    @Test
    fun folderFilterIsExact() {
        assertEquals(2, VideoList.filter(all, "", "DCIM/Camera").size)
        assertEquals(0, VideoList.filter(all, "", "DCIM").size)
        assertEquals(listOf("akar.mp4"), VideoList.filter(all, "", "").map { it.name })
        assertEquals(listOf("liburan.mp4"), VideoList.filter(all, "libur", "DCIM/Camera").map { it.name })
    }

    @Test
    fun sorting() {
        assertEquals(
            listOf("ulang tahun.mp4", "liburan.mp4", "Rekaman Kelas.MP4", "test.mp4", "akar.mp4"),
            VideoList.sort(all, VideoSort.NEWEST).map { it.name }
        )
        assertEquals(
            listOf("Rekaman Kelas.MP4", "liburan.mp4", "ulang tahun.mp4", "test.mp4", "akar.mp4"),
            VideoList.sort(all, VideoSort.LARGEST).map { it.name }
        )
        assertEquals(
            listOf("akar.mp4", "liburan.mp4", "Rekaman Kelas.MP4", "test.mp4", "ulang tahun.mp4"),
            VideoList.sort(all, VideoSort.NAME).map { it.name }
        )
    }

    @Test
    fun chipsAreCountedAndOrdered() {
        val c = VideoList.chips(all)
        assertEquals("Semua (5)", c[0].label)
        assertEquals(null, c[0].folder)
        assertEquals("DCIM/Camera (2)", c[1].label)
        // sisanya masing-masing 1, urut nama folder: "", Download, Movies/Kuliah
        assertEquals(listOf("Penyimpanan (1)", "Download (1)", "Movies/Kuliah (1)"), c.drop(2).map { it.label })
        assertEquals(5, c.size) // Semua + 4 folder berbeda
    }

    @Test
    fun chipsOfEmptyListHasOnlyAll() {
        val c = VideoList.chips(emptyList())
        assertEquals(1, c.size)
        assertEquals("Semua (0)", c[0].label)
    }

    @Test
    fun entryFolderIsRelativeToRoot() {
        val root = "/storage/emulated/0"
        assertEquals("DCIM/Camera", VideoList.entry(File("$root/DCIM/Camera/a.mp4"), root).folder)
        assertEquals("", VideoList.entry(File("$root/a.mp4"), root).folder)
        assertEquals("/sdcard2/x", VideoList.entry(File("/sdcard2/x/a.mp4"), root).folder)
        assertEquals("$root-lain", VideoList.entry(File("$root-lain/a.mp4"), root).folder) // bukan anak akar
    }

    @Test
    fun visibleIsClamped() {
        assertEquals(50, VideoList.visible(300, 50))
        assertEquals(7, VideoList.visible(7, 50))
        assertEquals(0, VideoList.visible(0, 50))
        assertEquals(0, VideoList.visible(10, -5))
    }

    @Test
    fun datesAreIndonesianAndYearOnlyWhenDifferent() {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(2026, Calendar.DECEMBER, 10, 12, 0)
        val dec10 = cal.timeInMillis
        cal.clear()
        cal.set(2025, Calendar.MAY, 3, 12, 0)
        val may3 = cal.timeInMillis
        assertEquals("10 Des", VideoList.dateLabel(dec10, dec10 + 1000))
        assertEquals("3 Mei 2025", VideoList.dateLabel(may3, dec10))
        assertEquals("", VideoList.dateLabel(0, dec10))
    }

    @Test
    fun caption() {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(2026, Calendar.DECEMBER, 10, 12, 0)
        val t = cal.timeInMillis
        assertEquals("DCIM/Camera \u00B7 12 MB \u00B7 10 Des", VideoList.caption(e("a.mp4", "DCIM/Camera", 12_000_000, t), t))
        assertEquals("Penyimpanan \u00B7 2 MB", VideoList.caption(e("a.mp4", "", 2_000_000, 0), t))
    }
}
