package app.coon.core.permissions.data.datasource.system

import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.os.Process
import android.util.Log
import app.coon.core.permissions.domain.AppOpEntry
import app.coon.core.permissions.domain.AppPermission
import app.coon.core.permissions.domain.AppPermissionPage
import app.coon.core.permissions.domain.PermissionRules

interface PackagePermissionsDataSource {
    fun permissions(packageName: String): AppPermissionPage

    /** Quyền khai báo của tệp APK chưa cài (xapk/apkm modal): chưa có gì được cấp, không có AppOps. */
    fun permissionsOfArchive(path: String): AppPermissionPage

    fun setAccess(
        packageName: String,
        permission: String,
        grant: Boolean,
    )

    /** Đặt mode cho một AppOps theo tên op (opToName); dùng chung máy setMode reflection. */
    fun setAppOpModeCompat(
        packageName: String,
        opCode: Int,
        mode: Int,
    )

    /** Danh sách AppOps đang có của app (getOpsForPackage @hide) kèm tên op qua opToName reflection. */
    fun appOps(packageName: String): List<AppOpEntry>
}

/** Nguồn quyền runtime + AppOps gắn quyền của PackageManager; API @hide trên API 28 đi qua reflection (system app). */
class AndroidPackagePermissionsDataSource(
    context: Context,
) : PackagePermissionsDataSource {
    private val appContext = context.applicationContext
    private val pm = appContext.packageManager
    private val appOpsManager = appContext.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager

    override fun permissions(packageName: String): AppPermissionPage {
        val info = pm.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
        val uid = info.applicationInfo?.uid ?: pm.getPackageUid(packageName, 0)
        return mapPermissions(info, uid, packageName)
    }

    override fun permissionsOfArchive(path: String): AppPermissionPage {
        val info =
            pm.getPackageArchiveInfo(path, PackageManager.GET_PERMISSIONS)
                ?: return AppPermissionPage(emptyList(), 0)
        return mapPermissions(info, uid = null, packageName = info.packageName)
    }

    private fun mapPermissions(
        info: PackageInfo,
        uid: Int?,
        packageName: String,
    ): AppPermissionPage {
        val requested = info.requestedPermissions ?: return AppPermissionPage(emptyList(), 0)
        val flags = info.requestedPermissionsFlags
        return AppPermissionPage(
            PermissionRules.visible(
                requested.mapIndexed { index, name ->
                    val runtimeGranted =
                        flags != null && index < flags.size && flags[index] and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0
                    val dangerous =
                        runCatching { isDangerous(name) }
                            .onFailure { Log.w(TAG, "protectionLevel $name failed: ${it.javaClass.simpleName}") }
                            .getOrDefault(false)
                    val op = permissionToOp(name)
                    val mode =
                        if (uid != null) {
                            op?.let { appOpsManager.checkOpNoThrow(it, uid, packageName) }
                        } else {
                            null
                        }
                    AppPermission(
                        name = name,
                        runtime = dangerous,
                        granted = runtimeGranted,
                        appOp = op,
                        appOpAllowed = op != null && mode == AppOpsManager.MODE_ALLOWED,
                    )
                },
            ),
            declaredCount = requested.size,
        )
    }

    override fun setAccess(
        packageName: String,
        permission: String,
        grant: Boolean,
    ) {
        val dangerous =
            runCatching { isDangerous(permission) }
                .onFailure { Log.w(TAG, "protectionLevel $permission failed: ${it.javaClass.simpleName}") }
                .getOrDefault(false)
        if (dangerous) {
            runtimePermission(packageName, permission, grant)
        }
        val op = permissionToOp(permission)
        if (op != null) {
            val code =
                AppOpsManager::class.java
                    .getDeclaredMethod("strOpToOp", String::class.java)
                    .apply { isAccessible = true }
                    .invoke(null, op) as Int
            runCatching {
                setAppOpModeCompat(packageName, code, if (grant) AppOpsManager.MODE_ALLOWED else AppOpsManager.MODE_IGNORED)
            }.onFailure { Log.w(TAG, "setAppOpMode $op $packageName failed: ${it.javaClass.simpleName}: ${it.cause}") }
        }
    }

    private fun runtimePermission(
        packageName: String,
        permission: String,
        grant: Boolean,
    ) {
        val action = if (grant) "grantRuntimePermission" else "revokeRuntimePermission"
        val method = pm.javaClass.getMethod(action, String::class.java, String::class.java, Process.myUserHandle().javaClass)
        method.invoke(pm, packageName, permission, Process.myUserHandle())
    }

    private fun isDangerous(permission: String): Boolean {
        val protection = pm.getPermissionInfo(permission, 0).protectionLevel
        return protection and PermissionInfo.PROTECTION_MASK_BASE == PermissionInfo.PROTECTION_DANGEROUS
    }

    /** AppOpsManager.permissionToOp là @hide trên API 28 — gọi qua reflection (system app, không bị chặn). */
    private fun permissionToOp(permission: String): String? {
        val method = AppOpsManager::class.java.getMethod("permissionToOp", String::class.java)
        return method.invoke(null, permission) as String?
    }

    private companion object {
        const val TAG = "CoonPermissions"
    }

    override fun setAppOpModeCompat(
        packageName: String,
        opCode: Int,
        mode: Int,
    ) {
        val uid = pm.getPackageUid(packageName, 0)
        val ops = AppOpsManager::class.java
        ops
            .getMethod(
                "setMode",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                String::class.java,
                Int::class.javaPrimitiveType,
            ).invoke(appOpsManager, opCode, uid, packageName, mode)
    }

    override fun appOps(packageName: String): List<AppOpEntry> {
        val uid = pm.getPackageUid(packageName, 0)
        val result = mutableListOf<AppOpEntry>()
        runCatching {
            val packageOpsList =
                appOpsManager.javaClass
                    .getMethod("getOpsForPackage", Int::class.javaPrimitiveType, String::class.java, IntArray::class.java)
                    .invoke(appOpsManager, uid, packageName, null) as List<*>
            for (packageOps in packageOpsList) {
                val pkgOps = packageOps ?: continue
                val ops = pkgOps.javaClass.getMethod("getOps").invoke(pkgOps) as List<*>
                for (op in ops) {
                    val entry = op ?: continue
                    val code = entry.javaClass.getMethod("getOp").invoke(entry) as Int
                    val mode = entry.javaClass.getMethod("getMode").invoke(entry) as Int
                    result += AppOpEntry(code, opToName(code), mode)
                }
            }
        }.onFailure { Log.w(TAG, "appOps $packageName failed: ${it.javaClass.simpleName}: ${it.message}") }
        return result.sortedBy { it.name }
    }

    /** AppOpsManager.opToName là @hide trên API 28 — gọi qua reflection. */
    private fun opToName(code: Int): String {
        val method = AppOpsManager::class.java.getMethod("opToName", Int::class.javaPrimitiveType)
        return method.invoke(null, code) as String
    }
}
