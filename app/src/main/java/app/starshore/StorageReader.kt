package app.starshore

import android.os.Environment
import android.os.StatFs

/** Membaca ruang penyimpanan utama. Tidak butuh izin. */
object StorageReader {
    fun read(): SpaceInfo = try {
        val st = StatFs(Environment.getExternalStorageDirectory().path)
        SpaceInfo(st.totalBytes, st.availableBytes)
    } catch (e: Exception) {
        SpaceInfo(0L, 0L)
    }
}
