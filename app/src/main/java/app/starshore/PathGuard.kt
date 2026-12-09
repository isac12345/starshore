package app.starshore

import java.io.File

/**
 * Penjaga path untuk semua aksi destruktif.
 * Sebuah path dianggap aman bila tidak lewat symlink dan berada di dalam salah satu akar yang diizinkan.
 * Tanpa dependensi Android supaya bisa diuji di JVM.
 */
class PathGuard(roots: List<String>) {
    private val roots: List<String> = roots.distinct()

    /** Path berada di akar atau di bawahnya (akar itu sendiri ikut dihitung). */
    fun inRoots(path: String): Boolean = roots.any { path == it || path.startsWith("$it/") }

    /**
     * Aman dihapus: tanpa symlink (canonical sama dengan absolute) dan di dalam akar.
     * Symlink dicek tanpa java.nio.file supaya tetap jalan di Android 7.0 (API 24).
     */
    fun isSafe(f: File): Boolean {
        val c = try { f.canonicalPath } catch (e: Exception) { return false }
        if (c != f.absolutePath) return false
        return inRoots(c)
    }

    /** Seperti [isSafe], tetapi akar itu sendiri ditolak: hanya isi di dalam akar. */
    fun isSafeChild(f: File): Boolean {
        if (!isSafe(f)) return false
        val c = try { f.canonicalPath } catch (e: Exception) { return false }
        return roots.none { c == it }
    }
}
