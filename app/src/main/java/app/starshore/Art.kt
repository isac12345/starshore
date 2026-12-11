package app.starshore

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory

/** Memuat gambar resource dengan ukuran secukupnya (bukan resolusi penuh) supaya hemat RAM. */
object Art {
    fun decode(res: Resources, id: Int, reqW: Int, reqH: Int): Bitmap? {
        val o = BitmapFactory.Options()
        o.inJustDecodeBounds = true
        BitmapFactory.decodeResource(res, id, o)
        o.inSampleSize = ImageMath.sampleSize(o.outWidth, o.outHeight, reqW, reqH)
        o.inJustDecodeBounds = false
        o.inPreferredConfig = Bitmap.Config.RGB_565
        return try {
            BitmapFactory.decodeResource(res, id, o)
        } catch (e: OutOfMemoryError) {
            null
        }
    }
}
