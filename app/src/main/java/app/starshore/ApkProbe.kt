package app.starshore

import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File

/** Membaca nama paket dan versi sebuah APK, serta versi aplikasi yang terpasang. */
@Suppress("DEPRECATION")
class ApkProbe(private val pm: PackageManager) {
    fun inspect(f: File): ApkInfo? {
        val pi = pm.getPackageArchiveInfo(f.path, 0) ?: return null
        val name = pi.packageName ?: return null
        return ApkInfo(name, versionOf(pi))
    }

    fun installedVersion(pkg: String): Long? = try {
        versionOf(pm.getPackageInfo(pkg, 0))
    } catch (e: PackageManager.NameNotFoundException) {
        null
    }

    @Suppress("DEPRECATION")
    private fun versionOf(pi: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else pi.versionCode.toLong()
}
