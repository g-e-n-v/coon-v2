package app.coon.feature.settings.data.datasource.system

import android.content.Context
import android.content.pm.PackageManager
import java.io.File
import java.util.zip.ZipFile

class AndroidSteeringUnlockDataSource(
    context: Context,
) {
    private val packageManager = context.applicationContext.packageManager
    private var cache: Pair<String, Boolean>? = null

    fun unlocked(): Boolean {
        val info =
            try {
                packageManager.getPackageInfo(KEYSERVER_PACKAGE, 0)
            } catch (_: PackageManager.NameNotFoundException) {
                return false
            }
        if (info.longVersionCode < PATCHED_MIN_VERSION_CODE) return false
        val sourceDir = info.applicationInfo?.sourceDir ?: return false
        val key = "$sourceDir:${File(sourceDir).lastModified()}"
        cache?.takeIf { it.first == key }?.let { return it.second }
        val result = forwardsToApp(sourceDir)
        cache = key to result
        return result
    }

    private fun forwardsToApp(sourceDir: String): Boolean =
        try {
            ZipFile(File(sourceDir)).use { zip ->
                zip.entries().asSequence().any { entry ->
                    DEX_ENTRY.matches(entry.name) &&
                        zip.getInputStream(entry).use { stream ->
                            val dex = stream.readBytes()
                            indexOf(dex, MARKER) >= 0
                        }
                }
            }
        } catch (_: Exception) {
            false
        }

    private fun indexOf(
        data: ByteArray,
        marker: ByteArray,
    ): Int {
        if (data.size < marker.size) return -1
        outer@ for (i in 0..data.size - marker.size) {
            for (j in marker.indices) {
                if (data[i + j] != marker[j]) continue@outer
            }
            return i
        }
        return -1
    }

    companion object {
        const val KEYSERVER_PACKAGE = "com.flyme.auto.keyserver"

        // Bản vá Hub dùng versionCode YYYYMMDDnn (10 chữ số); factory chỉ 8 chữ số (26020313).
        private const val PATCHED_MIN_VERSION_CODE = 1_000_000_000L

        // Chỉ bản vá forward phím tới package này (setPackage trong smali) mới mở khóa;
        // bản vá hiện tại nhắm package cũ nên panel giữ trạng thái khóa.
        val MARKER = "app.coon".toByteArray()
        val DEX_ENTRY = Regex("classes\\d*\\.dex")
    }
}
