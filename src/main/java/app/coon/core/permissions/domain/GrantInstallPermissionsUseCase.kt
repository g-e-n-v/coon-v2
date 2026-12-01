@file:Suppress("TooGenericExceptionCaught") // Mỗi quyền bắt riêng Exception để không phá thao tác cài đã commit.

package app.coon.core.permissions.domain

import app.coon.core.permissions.data.datasource.system.PackagePermissionsDataSource

data class GrantPermissionsResult(
    val skipped: Boolean,
    val granted: List<String>,
    val failed: Map<String, String>,
) {
    val complete: Boolean get() = !skipped && failed.isEmpty()

    val errors: List<String> get() = failed.map { (permission, message) -> "$permission: $message" }

    companion object {
        fun skipped(): GrantPermissionsResult = GrantPermissionsResult(true, emptyList(), emptyMap())
    }
}

/**
 * Cấp toàn bộ quyền còn thiếu của một package ngay sau cài mới. Cập nhật phiên bản không đụng trạng
 * thái quyền (skipped). Thất bại từng quyền không ném exception — liệt kê trong [GrantPermissionsResult.failed]
 * để người dùng sửa tay trong trang quyền; thao tác cài đã commit không bị ảnh hưởng.
 */
class GrantInstallPermissionsUseCase(
    private val permissions: PackagePermissionsDataSource,
) {
    operator fun invoke(
        packageName: String,
        freshInstall: Boolean,
    ): GrantPermissionsResult {
        if (!freshInstall) return GrantPermissionsResult.skipped()
        val granted = mutableListOf<String>()
        val failed = mutableMapOf<String, String>()
        PermissionRules.missing(permissions.permissions(packageName).items).forEach { permission ->
            try {
                permissions.setAccess(packageName, permission.name, true)
                granted += permission.name
            } catch (error: Exception) {
                failed[permission.name] = error.message ?: error.javaClass.simpleName
            }
        }
        return GrantPermissionsResult(skipped = false, granted = granted, failed = failed)
    }
}
