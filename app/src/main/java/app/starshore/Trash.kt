package app.starshore

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest

class TrashEntry(
    val id: String,
    val originalPath: String,
    val size: Long,
    val deletedAt: Long
)

class TrashFailure(val path: String, val reason: String)

class TrashResult(val moved: List<TrashEntry>, val failed: List<TrashFailure>) {
    val bytes: Long get() = moved.sumOf { it.size }
}

class RestoreResult(val restored: List<String>, val failed: List<TrashFailure>)

/**
 * Sampah dengan undo. File dipindah (rename) ke folder sampah aplikasi, disimpan [retentionMs],
 * lalu dibersihkan otomatis. Tidak ada operasi yang menghapus di luar folder sampah ini.
 *
 * Aturan keamanan:
 * - Hanya file biasa (bukan folder) yang berada di dalam akar [guard] dan bukan symlink.
 * - Salinan (bila rename gagal karena beda volume) diverifikasi ukuran dan SHA-256 sebelum asli dihapus.
 * - Restore tidak pernah menimpa file yang sudah ada; nama diberi akhiran (1), (2), ...
 * - Entri dicatat di index SEBELUM file dipindah, jadi crash di tengah jalan tidak menghilangkan file.
 *
 * Tanpa dependensi Android supaya bisa diuji di JVM. Panggil dari thread background.
 */
class Trash(
    private val dir: File,
    private val guard: PathGuard,
    private val now: () -> Long = { System.currentTimeMillis() },
    val retentionMs: Long = 7L * 24 * 3600 * 1000,
    private val mover: (File, File) -> Boolean = { a, b -> a.renameTo(b) },
    private val copier: (File, File) -> Unit = { a, b -> copyFile(a, b) }
) {
    private val filesDir = File(dir, "files")
    private val index = File(dir, "index.tsv")
    private var seq = 0L

    // ---------- baca ----------

    @Synchronized
    fun entries(): List<TrashEntry> = load().sortedByDescending { it.deletedAt }

    @Synchronized
    fun usedBytes(): Long = load().sumOf { it.size }

    @Synchronized
    fun count(): Int = load().size

    /** Sisa hari sebelum [e] dihapus otomatis (dibulatkan ke atas, tidak pernah negatif). */
    fun daysLeft(e: TrashEntry): Int {
        val left = retentionMs - (now() - e.deletedAt)
        if (left <= 0L) return 0
        val day = 24L * 3600 * 1000
        return ((left + day - 1) / day).toInt()
    }

    // ---------- pindah ke sampah ----------

    @Synchronized
    fun moveToTrash(files: List<File>): TrashResult {
        ensureDirs()
        val moved = ArrayList<TrashEntry>()
        val failed = ArrayList<TrashFailure>()
        val known = load().map { it.id }.toHashSet()
        val valid = ArrayList<Pair<File, TrashEntry>>()
        for (f in files) {
            val reason = rejectReason(f)
            if (reason != null) {
                failed.add(TrashFailure(f.path, reason))
                continue
            }
            valid.add(Pair(f, TrashEntry(newId(known), f.absolutePath, f.length(), now())))
        }
        // Per kelompok: catat ke index dulu (satu tulisan), baru pindahkan filenya.
        for (chunk in valid.chunked(CHUNK)) {
            index.appendText(chunk.joinToString("") { line(it.second) })
            val bad = HashSet<String>()
            for ((f, entry) in chunk) {
                val dest = File(filesDir, entry.id)
                val ok = try { transfer(f, dest) } catch (e: Exception) { false }
                if (ok) {
                    moved.add(entry)
                } else {
                    dest.delete()
                    bad.add(entry.id)
                    failed.add(TrashFailure(f.path, "gagal dipindah ke sampah"))
                }
            }
            if (bad.isNotEmpty()) removeFromIndex(bad)
        }
        return TrashResult(moved, failed)
    }

    private fun rejectReason(f: File): String? {
        if (!f.exists()) return "file tidak ada"
        if (!f.isFile) return "bukan file biasa"
        if (!guard.isSafeChild(f)) return "di luar area yang aman"
        return null
    }

    /** Pindahkan file; rename dulu, kalau gagal salin lalu verifikasi sebelum menghapus asli. */
    private fun transfer(src: File, dest: File): Boolean {
        if (mover(src, dest)) return true
        return try {
            copier(src, dest)
            if (dest.length() != src.length() || sha256(dest) != sha256(src)) {
                dest.delete()
                return false
            }
            if (src.delete()) {
                true
            } else {
                dest.delete() // asli tidak bisa dihapus: jangan tinggalkan dua salinan
                false
            }
        } catch (e: Exception) {
            dest.delete()
            false
        }
    }

    // ---------- pulihkan ----------

    @Synchronized
    fun restore(id: String): RestoreResult = restoreAll(setOf(id))

    @Synchronized
    fun restoreAll(ids: Set<String>? = null): RestoreResult {
        val restored = ArrayList<String>()
        val failed = ArrayList<TrashFailure>()
        val done = HashSet<String>()
        for (e in load()) {
            if (ids != null && e.id !in ids) continue
            val stored = File(filesDir, e.id)
            if (!stored.isFile) {
                failed.add(TrashFailure(e.originalPath, "file di sampah hilang"))
                done.add(e.id)
                continue
            }
            val wanted = File(e.originalPath)
            if (!guard.isSafeChild(wanted)) {
                failed.add(TrashFailure(e.originalPath, "lokasi asal di luar area yang aman"))
                continue
            }
            val target = freeName(wanted)
            try {
                target.parentFile?.mkdirs()
                if (transfer(stored, target)) {
                    restored.add(target.path)
                    done.add(e.id)
                } else {
                    failed.add(TrashFailure(e.originalPath, "gagal dipulihkan"))
                }
            } catch (ex: Exception) {
                failed.add(TrashFailure(e.originalPath, "gagal dipulihkan"))
            }
        }
        if (done.isNotEmpty()) removeFromIndex(done)
        return RestoreResult(restored, failed)
    }

    /** Nama yang belum dipakai: foto.jpg, foto (1).jpg, foto (2).jpg, ... */
    private fun freeName(f: File): File {
        if (!f.exists()) return f
        val base = f.nameWithoutExtension
        val ext = f.extension
        for (i in 1..999) {
            val name = if (ext.isEmpty()) "$base ($i)" else "$base ($i).$ext"
            val c = File(f.parentFile, name)
            if (!c.exists()) return c
        }
        return File(f.parentFile, "${base}_${now()}" + if (ext.isEmpty()) "" else ".$ext")
    }

    // ---------- bersihkan ----------

    /** Hapus entri yang lewat masa simpan. Tidak menyentuh file lain. Mengembalikan byte yang dibebaskan. */
    @Synchronized
    fun purgeExpired(): Long {
        val t = now()
        return purge(load().filter { t - it.deletedAt >= retentionMs }.map { it.id }.toSet())
    }

    /** Hapus permanen satu entri atau semua (null = semua). */
    @Synchronized
    fun purge(ids: Set<String>? = null): Long {
        var freed = 0L
        val gone = HashSet<String>()
        for (e in load()) {
            if (ids != null && e.id !in ids) continue
            val f = File(filesDir, e.id)
            if (!f.exists() || f.delete()) {
                freed += e.size
                gone.add(e.id)
            }
        }
        if (gone.isNotEmpty()) removeFromIndex(gone)
        if (ids == null) {
            // sisa file tanpa catatan (mis. crash) ikut dibersihkan; hanya di folder sampah ini
            filesDir.listFiles()?.forEach { if (it.isFile) it.delete() }
        }
        return freed
    }

    // ---------- index ----------

    private fun ensureDirs() {
        filesDir.mkdirs()
        val nomedia = File(dir, ".nomedia")
        if (!nomedia.exists()) try { nomedia.createNewFile() } catch (e: Exception) { }
    }

    private fun newId(known: MutableSet<String>): String {
        while (true) {
            val id = "${now()}-${seq++}"
            if (known.add(id) && !File(filesDir, id).exists()) return id
        }
    }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
    private fun dec(s: String): String = URLDecoder.decode(s, "UTF-8")

    private fun line(e: TrashEntry) = "${e.id}\t${e.deletedAt}\t${e.size}\t${enc(e.originalPath)}\n"

    /** Baca index; baris rusak dan entri yang file-nya sudah tidak ada dilewati. */
    private fun load(): List<TrashEntry> {
        if (!index.isFile) return emptyList()
        val out = ArrayList<TrashEntry>()
        val seen = HashSet<String>()
        for (l in index.readLines()) {
            val p = l.split('\t')
            if (p.size != 4) continue
            val at = p[1].toLongOrNull() ?: continue
            val size = p[2].toLongOrNull() ?: continue
            val path = try { dec(p[3]) } catch (e: Exception) { continue }
            if (p[0].isEmpty() || !seen.add(p[0])) continue
            if (!File(filesDir, p[0]).isFile) continue
            out.add(TrashEntry(p[0], path, size, at))
        }
        return out
    }

    private fun removeFromIndex(ids: Set<String>) {
        val keep = StringBuilder()
        if (index.isFile) {
            for (l in index.readLines()) {
                val id = l.substringBefore('\t')
                if (id !in ids) keep.append(l).append('\n')
            }
        }
        val tmp = File(dir, "index.tmp")
        tmp.writeText(keep.toString())
        if (!tmp.renameTo(index)) {
            index.delete()
            tmp.renameTo(index)
        }
    }

    companion object {
        private const val CHUNK = 200

        fun copyFile(a: File, b: File) {
            FileInputStream(a).use { ins ->
                FileOutputStream(b).use { out ->
                    val buf = ByteArray(65536)
                    while (true) {
                        val n = ins.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                    }
                    out.fd.sync()
                }
            }
        }

        fun sha256(f: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            FileInputStream(f).use { ins ->
                val buf = ByteArray(65536)
                while (true) {
                    val n = ins.read(buf)
                    if (n <= 0) break
                    md.update(buf, 0, n)
                }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
