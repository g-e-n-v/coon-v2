package app.coon.feature.apps.ui

import app.coon.core.permissions.domain.AppOpEntry
import app.coon.core.permissions.domain.AppPermission
import app.coon.feature.apps.data.AppsRepository
import app.coon.feature.apps.domain.VitalApps

@Suppress("TooManyFunctions") // Interface hẹp cho holder: phần còn lại là private bookkeeping của từng slice.
internal class AppsAccessFlow(
    private val repository: AppsRepository,
    private val host: AppsFlowHost,
) {
    private val permissionGuard = FlowGuard(host::flowCurrent)
    private val appOpsGuard = FlowGuard(host::flowCurrent)

    fun stop() = permissionGuard.cancel()

    /** Tải lại toàn bộ meta truy cập cho app vừa chọn; bump trước để kết quả lần chọn trước bị bỏ. */
    fun load(packageName: String) {
        val lifecycle = host.flowGeneration()
        permissionGuard.bump()
        loadPermissions(lifecycle, packageName)
        loadAppOps(lifecycle, packageName)
        loadDetailMeta(lifecycle, packageName)
    }

    /** Cập nhật giao diện ngay (optimistic); repository xác nhận/nhận lại qua reload. */
    fun setPermissionAccess(
        permission: String,
        grant: Boolean,
    ) {
        val content = host.flowContent() ?: return
        val permissions = content.permissions ?: return
        if (!host.flowActive || VitalApps.isVital(permissions.packageName)) return
        val lifecycle = host.flowGeneration()
        val revision = permissionGuard.bump()
        host.flowPublish(
            content.copy(
                permissions =
                    permissions.copy(
                        actionError = false,
                        items = permissions.items?.map { if (it.name == permission) optimisticAccess(it, grant) else it },
                    ),
            ),
        )
        permissionGuard.track(
            repository.setPermissionAccess(permissions.packageName, permission, grant) { result ->
                if (!permissionGuard.live(lifecycle, revision)) return@setPermissionAccess
                reloadPermissions(lifecycle)
                if (result.isFailure) updatePermissions(lifecycle) { it.copy(actionError = true) }
            },
        )
    }

    fun grantMissingPermissions() {
        val content = host.flowContent() ?: return
        val permissions = content.permissions ?: return
        if (!host.flowActive || VitalApps.isVital(permissions.packageName)) return
        val lifecycle = host.flowGeneration()
        val revision = permissionGuard.bump()
        host.flowPublish(content.copy(permissions = permissions.copy(actionError = false, grantedCount = null)))
        permissionGuard.track(
            repository.grantMissingPermissions(permissions.packageName) { result ->
                if (!permissionGuard.live(lifecycle, revision)) return@grantMissingPermissions
                result.fold(
                    onSuccess = { count ->
                        reloadPermissions(lifecycle)
                        updatePermissions(lifecycle) { it.copy(grantedCount = count, actionError = false) }
                    },
                    onFailure = {
                        reloadPermissions(lifecycle)
                        updatePermissions(lifecycle) { it.copy(actionError = true) }
                    },
                )
            },
        )
    }

    fun openOpModeSelector(op: AppOpEntry) {
        if (!host.flowActive) return
        val content = host.flowContent() ?: return
        val appOps = content.appOps ?: return
        if (VitalApps.isVital(appOps.packageName)) return
        host.flowPublish(content.copy(appOps = appOps.copy(selectedOp = op)))
    }

    fun dismissOpModeSelector() {
        if (!host.flowActive) return
        val content = host.flowContent() ?: return
        val appOps = content.appOps ?: return
        if (appOps.selectedOp != null) host.flowPublish(content.copy(appOps = appOps.copy(selectedOp = null)))
    }

    fun setAppOpMode(
        opCode: Int,
        mode: Int,
    ) {
        if (!host.flowActive) return
        val content = host.flowContent() ?: return
        val appOps = content.appOps ?: return
        val pkg = appOps.packageName
        val lifecycle = host.flowGeneration()
        val revision = appOpsGuard.bump()
        host.flowPublish(
            content.copy(
                appOps =
                    appOps.copy(
                        selectedOp = null,
                        items = appOps.items?.map { if (it.code == opCode) it.copy(mode = mode) else it },
                    ),
            ),
        )
        repository.setAppOpMode(pkg, opCode, mode) { result ->
            if (!appOpsGuard.live(lifecycle, revision)) return@setAppOpMode
            if (result.isFailure) loadAppOps(lifecycle, pkg)
        }
    }

    fun setBatteryExempt(exempt: Boolean) {
        if (!host.flowActive) return
        val content = host.flowContent() ?: return
        val appOps = content.appOps ?: return
        if (VitalApps.isVital(appOps.packageName)) return
        val pkg = appOps.packageName
        val lifecycle = host.flowGeneration()
        val revision = appOpsGuard.bump()
        host.flowPublish(content.copy(batteryExempt = exempt))
        repository.setBatteryExempt(pkg, exempt) { result ->
            if (!appOpsGuard.live(lifecycle, revision)) return@setBatteryExempt
            if (result.isFailure) loadDetailMeta(lifecycle, pkg)
        }
    }

    /** Lật trạng thái quyền theo đúng hệ setAccess: runtime dangerous + AppOps gắn quyền. */
    private fun optimisticAccess(
        permission: AppPermission,
        grant: Boolean,
    ): AppPermission =
        permission.copy(
            granted = if (permission.runtime) grant else permission.granted,
            appOpAllowed = permission.appOp?.let { grant } ?: permission.appOpAllowed,
        )

    private fun loadPermissions(
        lifecycle: Int,
        packageName: String,
    ) {
        val revision = permissionGuard.revision
        permissionGuard.track(
            repository.loadPermissions(packageName) { result ->
                if (!permissionGuard.live(lifecycle, revision)) return@loadPermissions
                updatePermissions(lifecycle) { current ->
                    if (current.packageName != packageName) {
                        current
                    } else {
                        result.fold(
                            onSuccess = { page ->
                                current.copy(items = page.items, declaredTotal = page.declaredCount, error = false)
                            },
                            onFailure = { current.copy(items = null, declaredTotal = null, error = true) },
                        )
                    }
                }
            },
        )
    }

    private fun reloadPermissions(lifecycle: Int) {
        val pkg = host.flowContent()?.permissions?.packageName ?: return
        loadPermissions(lifecycle, pkg)
    }

    private fun updatePermissions(
        lifecycle: Int,
        update: (PermissionsState) -> PermissionsState,
    ) {
        val content = host.flowContent() ?: return
        val permissions = content.permissions ?: return
        if (!host.flowCurrent(lifecycle)) return
        host.flowPublish(content.copy(permissions = update(permissions)))
    }

    private fun loadAppOps(
        lifecycle: Int,
        packageName: String,
    ) {
        val revision = appOpsGuard.bump()
        repository.loadAppOps(packageName) { result ->
            if (!appOpsGuard.live(lifecycle, revision)) return@loadAppOps
            updateAppOps(lifecycle) { current ->
                if (current.packageName != packageName) {
                    current
                } else {
                    result.fold(
                        onSuccess = { items -> current.copy(items = items, error = false) },
                        onFailure = { current.copy(items = null, error = true) },
                    )
                }
            }
        }
    }

    private fun updateAppOps(
        lifecycle: Int,
        update: (AppOpsState) -> AppOpsState,
    ) {
        val content = host.flowContent() ?: return
        val appOps = content.appOps ?: return
        if (!host.flowCurrent(lifecycle)) return
        host.flowPublish(content.copy(appOps = update(appOps)))
    }

    private fun loadDetailMeta(
        lifecycle: Int,
        packageName: String,
    ) {
        repository.loadDetailMeta(packageName) { result ->
            if (!host.flowCurrent(lifecycle)) return@loadDetailMeta
            val content = host.flowContent() ?: return@loadDetailMeta
            if (content.selected != packageName) return@loadDetailMeta
            result.onSuccess { meta ->
                host.flowPublish(content.copy(signature = meta.signature, batteryExempt = meta.batteryExempt))
            }
        }
    }
}
