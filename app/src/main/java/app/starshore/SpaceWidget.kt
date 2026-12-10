package app.starshore

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Widget layar utama: ruang bebas dan tombol buka aplikasi. Tidak menghapus apa pun. */
class SpaceWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        val v = views(ctx)
        for (id in ids) mgr.updateAppWidget(id, v)
    }

    companion object {
        fun views(ctx: Context): RemoteViews {
            val s = StorageReader.read()
            val v = RemoteViews(ctx.packageName, R.layout.widget_space)
            v.setTextViewText(R.id.w_free, SpaceText.free(s))
            v.setTextViewText(R.id.w_detail, SpaceText.detail(s))
            v.setProgressBar(R.id.w_bar, 100, s.usedPercent, false)
            val open = PendingIntent.getActivity(
                ctx, 0,
                Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            v.setOnClickPendingIntent(R.id.w_root, open)
            v.setOnClickPendingIntent(R.id.w_open, open)
            return v
        }

        /** Segarkan semua widget terpasang (dipanggil setelah bersih, pulihkan, atau kosongkan sampah). */
        fun refreshAll(ctx: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(ctx)
                val ids = mgr.getAppWidgetIds(ComponentName(ctx, SpaceWidget::class.java))
                if (ids.isEmpty()) return
                val v = views(ctx)
                for (id in ids) mgr.updateAppWidget(id, v)
            } catch (e: Exception) {
                // widget tidak boleh membuat aplikasi gagal
            }
        }
    }
}
