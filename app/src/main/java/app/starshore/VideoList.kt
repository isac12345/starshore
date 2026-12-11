package app.starshore

import java.io.File
import java.util.Calendar

enum class VideoSort(val label: String) {
    NEWEST("Terbaru"),
    LARGEST("Terbesar"),
    NAME("Nama")
}

/** Satu video di daftar. [folder] relatif terhadap akar penyimpanan, kosong bila langsung di akar. */
class VideoEntry(val path: String, val name: String, val folder: String, val size: Long, val modified: Long)

/** Chip folder. [folder] null = semua folder. */
class FolderChip(val folder: String?, val label: String, val count: Int)

/** Logika cari, urut, dan filter folder untuk daftar video. Tanpa dependensi Android. */
object VideoList {
    const val ALL_LABEL = "Semua"
    const val ROOT_LABEL = "Penyimpanan"
    const val PAGE = 50

    private val MONTHS = arrayOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")

    fun entry(f: File, rootPath: String): VideoEntry {
        val parent = f.parentFile?.path ?: ""
        val rel = when {
            parent == rootPath -> ""
            parent.startsWith("$rootPath/") -> parent.substring(rootPath.length + 1)
            else -> parent
        }
        return VideoEntry(f.path, f.name, rel, f.length(), f.lastModified())
    }

    fun folderLabel(folder: String): String = if (folder.isEmpty()) ROOT_LABEL else folder

    /**
     * Cocokkan setiap kata pencarian dengan nama file DAN nama folder (huruf besar kecil diabaikan).
     * [folder] null = semua folder; selain itu harus sama persis.
     */
    fun filter(all: List<VideoEntry>, query: String, folder: String?): List<VideoEntry> {
        val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return all.filter { e ->
            if (folder != null && e.folder != folder) return@filter false
            if (tokens.isEmpty()) return@filter true
            val hay = (e.name + " " + e.folder).lowercase()
            tokens.all { hay.contains(it) }
        }
    }

    fun sort(list: List<VideoEntry>, by: VideoSort): List<VideoEntry> = when (by) {
        VideoSort.NEWEST -> list.sortedWith(compareByDescending<VideoEntry> { it.modified }.thenBy { it.name.lowercase() })
        VideoSort.LARGEST -> list.sortedWith(compareByDescending<VideoEntry> { it.size }.thenBy { it.name.lowercase() })
        VideoSort.NAME -> list.sortedWith(compareBy<VideoEntry> { it.name.lowercase() }.thenBy { it.folder })
    }

    /** "Semua (N)" lalu folder dengan video terbanyak lebih dulu. */
    fun chips(all: List<VideoEntry>): List<FolderChip> {
        val counts = HashMap<String, Int>()
        for (e in all) counts[e.folder] = (counts[e.folder] ?: 0) + 1
        val out = ArrayList<FolderChip>()
        out.add(FolderChip(null, "$ALL_LABEL (${all.size})", all.size))
        counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .forEach { out.add(FolderChip(it.key, "${folderLabel(it.key)} (${it.value})", it.value)) }
        return out
    }

    /** Jumlah baris yang ditampilkan: [shown] dibatasi total. */
    fun visible(total: Int, shown: Int): Int = shown.coerceIn(0, total)

    fun dateLabel(modified: Long, now: Long): String {
        if (modified <= 0L) return ""
        val m = Calendar.getInstance().also { it.timeInMillis = modified }
        val n = Calendar.getInstance().also { it.timeInMillis = now }
        val base = "${m.get(Calendar.DAY_OF_MONTH)} ${MONTHS[m.get(Calendar.MONTH)]}"
        return if (m.get(Calendar.YEAR) == n.get(Calendar.YEAR)) base else "$base ${m.get(Calendar.YEAR)}"
    }

    /** Baris kecil di bawah nama: "DCIM/Camera · 12 MB · 10 Des". */
    fun caption(e: VideoEntry, now: Long): String {
        val d = dateLabel(e.modified, now)
        return folderLabel(e.folder) + " \u00B7 " + fmt(e.size) + (if (d.isEmpty()) "" else " \u00B7 $d")
    }
}
