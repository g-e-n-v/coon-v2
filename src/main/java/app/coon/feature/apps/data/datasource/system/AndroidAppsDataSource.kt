package app.coon.feature.apps.data.datasource.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import app.coon.feature.apps.domain.AppRules
import app.coon.feature.apps.domain.InstalledApp

@Suppress("TooManyFunctions")
interface AppsDataSource {
    fun loadApps(): List<InstalledApp>

    fun packageState(packageName: String): InstalledApp?

    fun icon(packageName: String): Drawable?

    fun launchIntent(packageName: String): Intent?

    fun forceStop(packageName: String)

    fun setEnabled(
        packageName: String,
        enabled: Boolean,
    )

    fun clearData(packageName: String): Boolean

    fun clearCache(packageName: String)

    fun isBatteryExempt(packageName: String): Boolean

    fun setBatteryExempt(
        packageName: String,
        exempt: Boolean,
    )

    fun signature(packageName: String): Pair<String, String>?
}

/** Nguồn PackageManager của Ứng dụng: đọc danh sách khi mở màn, thao tác qua quyền UID 1000 đã khai. */
@Suppress("TooManyFunctions")
internal class AndroidAppsDataSource(
    context: Context,
) : AppsDataSource {
    private val appContext = context.applicationContext
    private val pm = appContext.packageManager

    override fun loadApps(): List<InstalledApp> {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val launchable =
            pm
                .queryIntentActivities(launcherIntent, 0)
                .mapNotNull { it.activityInfo?.packageName }
                .toSet()
        return AppRules.sorted(pm.getInstalledPackages(0).mapNotNull { installedApp(it, it.packageName in launchable) })
    }

    override fun icon(packageName: String): Drawable? =
        try {
            pm.getApplicationIcon(packageName)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }

    override fun packageState(packageName: String): InstalledApp? =
        try {
            installedApp(pm.getPackageInfo(packageName, 0), pm.getLaunchIntentForPackage(packageName) != null)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }

    /** Mapping PackageInfo → InstalledApp dùng chung cho loadApps và packageState. */
    private fun installedApp(
        info: PackageInfo,
        launchable: Boolean,
    ): InstalledApp? {
        val application = info.applicationInfo ?: return null
        return InstalledApp(
            packageName = info.packageName,
            label = application.loadLabel(pm).toString(),
            versionName = info.versionName,
            versionCode = info.longVersionCode,
            kind = AppRules.kind(application.flags),
            enabled = application.enabled,
            launchable = launchable,
        )
    }

    override fun launchIntent(packageName: String): Intent? = pm.getLaunchIntentForPackage(packageName)

    override fun forceStop(packageName: String) {
        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val method = am.javaClass.getMethod("forceStopPackage", String::class.java)
        method.invoke(am, packageName)
    }

    override fun setEnabled(
        packageName: String,
        enabled: Boolean,
    ) {
        pm.setApplicationEnabledSetting(
            packageName,
            if (enabled) {
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
            },
            0,
        )
    }

    override fun clearData(packageName: String): Boolean {
        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val observer = dataObserverClass()
        val method = am.javaClass.getMethod("clearApplicationUserData", String::class.java, observer)
        return method.invoke(am, packageName, null) as Boolean
    }

    override fun clearCache(packageName: String) {
        val method = pm.javaClass.getMethod("deleteApplicationCacheFiles", String::class.java, dataObserverClass())
        method.invoke(pm, packageName, null)
    }

    private fun dataObserverClass(): Class<*> = Class.forName("android.content.pm.IPackageDataObserver")

    override fun isBatteryExempt(packageName: String): Boolean =
        (appContext.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager)
            .isIgnoringBatteryOptimizations(packageName)

    /** Miễn trừ tối ưu pin qua DeviceIdleController whitelist (UID 1000 có quyền gọi trực tiếp binder). */
    override fun setBatteryExempt(
        packageName: String,
        exempt: Boolean,
    ) {
        val controller =
            runCatching {
                val serviceManager = Class.forName("android.os.ServiceManager")
                val binder =
                    serviceManager
                        .getMethod("getService", String::class.java)
                        .invoke(null, "deviceidle") as android.os.IBinder
                val stub = Class.forName("android.os.IDeviceIdleController\$Stub")
                stub
                    .getMethod("asInterface", android.os.IBinder::class.java)
                    .invoke(null, binder)
            }.getOrNull() ?: error("DeviceIdleController unavailable")
        BatteryWhitelist.method(controller, exempt).invoke(controller, packageName)
    }

    /** Trả về (loại chữ ký, tên signer) kiểu Stagelight: Platform/Custom + CN của chứng chỉ. */
    override fun signature(packageName: String): Pair<String, String>? {
        val info =
            runCatching {
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            }.getOrNull()
                ?: return null
        val signature = info.signatures?.firstOrNull() ?: return null
        val fingerprint = SignatureDigest.sha256Hex(signature.toByteArray())
        val type = if (fingerprint == platformFingerprint()) "Platform" else "Custom"
        return type to (certificateCN(signature) ?: "Unknown")
    }

    private fun certificateCN(signature: android.content.pm.Signature): String? =
        SignatureDigest.certificate(signature.toByteArray())?.let(SignatureDigest::cn)

    private fun platformFingerprint(): String? =
        runCatching {
            val info = pm.getPackageInfo("android", PackageManager.GET_SIGNATURES)
            info.signatures?.firstOrNull()?.let { SignatureDigest.sha256Hex(it.toByteArray()) }
        }.getOrNull()
}

/** Firmware API 28 dùng add/removePowerSaveWhitelistApp; hậu tố "Name" chỉ có từ API 29. */
internal object BatteryWhitelist {
    fun method(
        controller: Any,
        exempt: Boolean,
    ): java.lang.reflect.Method {
        val prefix = if (exempt) "addPowerSaveWhitelistApp" else "removePowerSaveWhitelistApp"
        val oneString = arrayOf(String::class.java)
        return controller.javaClass.methods
            .firstOrNull { it.name == "${prefix}Name" && it.parameterTypes.contentEquals(oneString) }
            ?: controller.javaClass.methods
                .firstOrNull { it.name == prefix && it.parameterTypes.contentEquals(oneString) }
            ?: error("No $prefix(String) on ${controller.javaClass}")
    }
}
