@file:Suppress("MagicNumber")

package app.coon.feature.hub.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.PowerManager
import app.coon.feature.hub.domain.HubApp
import app.coon.feature.hub.domain.HubInstalled
import java.io.File

internal class HubPackages(
    private val context: Context,
) {
    private val pm = context.packageManager

    fun installed(pkg: String): HubInstalled? {
        val info =
            try {
                pm.getPackageInfo(pkg, 0)
            } catch (_: PackageManager.NameNotFoundException) {
                return null
            }
        val application = info.applicationInfo ?: error("Missing application info")
        val system = application.flags and ApplicationInfo.FLAG_SYSTEM != 0
        val updated = application.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0
        return HubInstalled(info.longVersionCode, system, updated)
    }

    fun present(packages: Collection<String>): Set<String> =
        packages
            .filter { pkg ->
                try {
                    pm.getPackageInfo(pkg, 0)
                    true
                } catch (_: PackageManager.NameNotFoundException) {
                    false
                }
            }.toSet()

    fun validateArchive(
        file: File,
        app: HubApp,
    ) {
        val archive = pm.getPackageArchiveInfo(file.path, 0) ?: error("Invalid APK archive")
        require(archive.packageName == app.packageName && archive.longVersionCode == app.latest?.artifact?.versionCode) {
            "APK package/version mismatch"
        }
        require(archive.applicationInfo?.splitSourceDirs.isNullOrEmpty()) { "Split APK not supported" }
    }

    fun hooks(hooks: List<String>): List<String> =
        hooks.filterNot { it == "reboot" }.mapNotNull { hook ->
            runCatching {
                val component = ComponentName.unflattenFromString(hook.removePrefix("start-service:")) ?: error("Invalid service")
                require(context.startForegroundService(Intent().setComponent(component)) != null) { "Service not found" }
            }.exceptionOrNull()?.let { "$hook: ${it.message}" }
        }

    fun reboot() {
        (context.getSystemService(Context.POWER_SERVICE) as PowerManager).reboot(null)
    }
}
