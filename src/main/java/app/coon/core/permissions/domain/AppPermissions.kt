package app.coon.core.permissions.domain

/** Trạng thái truy cập hiển thị của một quyền runtime. */
enum class PermissionAccess {
    GRANTED,
    APPOP,
    DENIED,
}

/**
 * Một quyền của app: `runtime` = quyền dangerous cấp qua PackageManager; `appOp` = AppOps gắn quyền
 * (permissionToOp), `appOpAllowed` = mode ALLOWED; null khi quyền không có AppOps.
 */
data class AppPermission(
    val name: String,
    val runtime: Boolean,
    val granted: Boolean,
    val appOp: String?,
    val appOpAllowed: Boolean?,
)

/** Trang quyền của một package: [items] đã lọc để hiển thị, [declaredCount] là tổng quyền khai báo trong manifest. */
data class AppPermissionPage(
    val items: List<AppPermission>,
    val declaredCount: Int,
)

object PermissionRules {
    fun access(permission: AppPermission): PermissionAccess =
        when {
            permission.granted -> PermissionAccess.GRANTED
            permission.appOpAllowed == true -> PermissionAccess.APPOP
            else -> PermissionAccess.DENIED
        }

    fun visible(permissions: List<AppPermission>): List<AppPermission> = permissions.filter { it.runtime || it.appOp != null }

    fun missing(permissions: List<AppPermission>): List<AppPermission> = permissions.filter { access(it) == PermissionAccess.DENIED }

    fun sufficient(permissions: List<AppPermission>): Boolean = missing(permissions).isEmpty()

    fun shortName(permission: String): String = permission.substringAfterLast('.')
}
