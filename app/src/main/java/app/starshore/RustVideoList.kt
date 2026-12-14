package app.starshore

/**
 * Jembatan ke library Rust (libstarshore_core.so): cari, urut, dan chip folder untuk daftar video.
 *
 * Library hanya dipasang untuk arm64-v8a. Bila library tidak ada, versinya tidak cocok, atau sebuah panggilan
 * gagal, fungsi di sini mengembalikan null dan [VideoList] memakai kode Kotlin yang lama. Hasilnya sama persis
 * (dijaga tes emas dan tes paritas), jadi pengguna tidak melihat perbedaan.
 */
object RustVideoList {
    const val EXPECTED_ABI = 1

    /** Untuk tes dan pemecahan masalah: false = selalu pakai jalur Kotlin. */
    @Volatile
    var enabled = true

    @Volatile
    var available = false
        private set

    init {
        available = try {
            System.loadLibrary("starshore_core")
            nativeVersion() == EXPECTED_ABI
        } catch (t: Throwable) {
            false
        }
    }

    @JvmStatic
    external fun nativeVersion(): Int

    @JvmStatic
    external fun nativeSearch(
        hay: Array<String>, keys: Array<String>, folders: Array<String>, sizes: LongArray, modified: LongArray,
        tokens: Array<String>, hasFolder: Boolean, folder: String, sort: Int
    ): IntArray?

    @JvmStatic
    external fun nativeChips(folders: Array<String>): Array<String>?

    // Array disiapkan sekali per daftar (daftar video tidak berubah antar ketikan pencarian).
    private var cacheKey: List<VideoEntry>? = null
    // Huruf kecil dihitung di Kotlin (aturan Android), bukan di Rust, supaya hasilnya identik dengan jalur Kotlin.
    private var cHay: Array<String> = emptyArray()
    private var cKeys: Array<String> = emptyArray()
    private var cFolders: Array<String> = emptyArray()
    private var cSizes = LongArray(0)
    private var cMods = LongArray(0)

    @Synchronized
    private fun prepare(all: List<VideoEntry>) {
        if (cacheKey === all) return
        cHay = Array(all.size) { (all[it].name + " " + all[it].folder).lowercase() }
        cKeys = Array(all.size) { all[it].name.lowercase() }
        cFolders = Array(all.size) { all[it].folder }
        cSizes = LongArray(all.size) { all[it].size }
        cMods = LongArray(all.size) { all[it].modified }
        cacheKey = all
    }

    /** Indeks entri hasil cari + urut, atau null bila Rust tidak dipakai atau gagal (pakai jalur Kotlin). */
    @Synchronized
    fun search(all: List<VideoEntry>, tokens: List<String>, folder: String?, sort: VideoSort): IntArray? {
        if (!enabled || !available || all.isEmpty()) return null
        return try {
            prepare(all)
            val r = nativeSearch(
                cHay, cKeys, cFolders, cSizes, cMods, tokens.toTypedArray(),
                folder != null, folder ?: "", sort.ordinal
            ) ?: return null
            for (i in r) if (i < 0 || i >= all.size) return null
            r
        } catch (t: Throwable) {
            available = false // jangan coba lagi di sesi ini
            null
        }
    }

    /** Pasangan (folder, jumlah) terurut, atau null bila Rust tidak dipakai atau gagal. */
    @Synchronized
    fun chipCounts(all: List<VideoEntry>): List<Pair<String, Int>>? {
        if (!enabled || !available || all.isEmpty()) return null
        return try {
            prepare(all)
            val raw = nativeChips(cFolders) ?: return null
            if (raw.size % 2 != 0) return null
            val out = ArrayList<Pair<String, Int>>(raw.size / 2)
            var total = 0
            var i = 0
            while (i < raw.size) {
                val c = raw[i + 1].toIntOrNull() ?: return null
                out.add(Pair(raw[i], c))
                total += c
                i += 2
            }
            if (total != all.size) null else out
        } catch (t: Throwable) {
            available = false
            null
        }
    }
}
