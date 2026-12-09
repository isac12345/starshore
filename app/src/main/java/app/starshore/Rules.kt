package app.starshore

import java.io.File

/** Tingkat risiko sebuah kategori. Status selalu ditampilkan dengan tanda dan teks, bukan hanya warna. */
enum class Risk(val mark: String, val label: String) {
    /** Aman: boleh ikut "Bersihkan aman". */
    GREEN("\u2713", "Aman"),

    /** Periksa dulu: tidak pernah dipilih otomatis. */
    YELLOW("!", "Periksa dulu"),

    /** Jangan otomatis: tidak pernah masuk daftar hapus. */
    RED("\u00D7", "Jangan dihapus otomatis")
}

object Rules {
    /**
     * Risiko per kunci kategori. Kunci yang tidak dikenal dianggap KUNING (tidak pernah otomatis).
     * - cache, junk, empty, apk (APK yang sudah terpasang): hijau
     * - corpse (sisa aplikasi), dup (file kembar), apknew (APK belum terpasang), log, trim: kuning
     */
    fun riskOf(key: String): Risk = when (key) {
        "cache", "junk", "empty", "apk" -> Risk.GREEN
        else -> Risk.YELLOW
    }

    fun hasWork(item: Item): Boolean = item.bytes > 0 || item.files.isNotEmpty()

    /** Pilihan awal di daftar "Periksa dulu": hanya yang hijau dan tersedia. */
    fun defaultChecked(key: String, available: Boolean): Boolean = available && riskOf(key) == Risk.GREEN

    /** Item untuk "Bersihkan aman": hijau, tidak terkunci, dan ada yang dikerjakan. */
    fun safeSelection(items: List<Item>): List<Item> =
        items.filter { riskOf(it.key) == Risk.GREEN && !it.locked && hasWork(it) }

    /** Angka "bisa dibersihkan": jumlah byte item yang akan dipilih "Bersihkan aman". */
    fun cleanable(items: List<Item>): Long = safeSelection(items).sumOf { it.bytes }
}

/** Isi sebuah APK: nama paket dan versi (versionCode). */
class ApkInfo(val packageName: String, val versionCode: Long)

object ApkRules {
    /**
     * APK dianggap sisa hanya bila aplikasinya sudah terpasang dengan versi yang sama atau lebih baru.
     * APK yang tidak bisa dibaca, belum terpasang, atau lebih baru dari yang terpasang BUKAN sisa.
     */
    fun isLeftover(archive: ApkInfo?, installedVersion: Long?): Boolean =
        archive != null && installedVersion != null && installedVersion >= archive.versionCode

    /** Pisahkan daftar APK jadi (sisa, bukan sisa). */
    fun split(
        apks: List<File>,
        inspect: (File) -> ApkInfo?,
        installedVersion: (String) -> Long?
    ): Pair<List<File>, List<File>> {
        val leftover = ArrayList<File>()
        val other = ArrayList<File>()
        for (f in apks) {
            val info = try { inspect(f) } catch (e: Exception) { null }
            val inst = if (info == null) null else try { installedVersion(info.packageName) } catch (e: Exception) { null }
            if (ApkRules.isLeftover(info, inst)) leftover.add(f) else other.add(f)
        }
        return Pair(leftover, other)
    }
}

/** Angka ruang penyimpanan (dari StatFs). Tidak pernah negatif. */
class SpaceInfo(totalBytes: Long, freeBytes: Long) {
    val total: Long = totalBytes.coerceAtLeast(0L)
    val free: Long = freeBytes.coerceIn(0L, this.total)
    val used: Long get() = total - free
    val usedFraction: Float get() = if (total <= 0L) 0f else (used.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    val usedPercent: Int get() = Math.round(usedFraction * 100f)

    /** Ruang bebas setelah [freed] byte dibebaskan. */
    fun afterFreeing(freed: Long): SpaceInfo = SpaceInfo(total, free + freed.coerceAtLeast(0L))
}
