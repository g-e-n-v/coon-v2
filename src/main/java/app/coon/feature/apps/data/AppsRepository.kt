@file:Suppress("TooGenericExceptionCaught") // Biên integration hệ thống: bắt Exception đưa về Result.failure cho UI.

package app.coon.feature.apps.data

import android.content.Intent
import android.graphics.drawable.Drawable
import app.coon.core.data.ForegroundTasks
import app.coon.core.data.ForegroundWork
import app.coon.core.data.datasource.system.PackageInstallerDataSource
import app.coon.core.data.mainDispatch
import app.coon.core.permissions.data.datasource.system.PackagePermissionsDataSource
import app.coon.core.permissions.domain.AppOpEntry
import app.coon.core.permissions.domain.AppPermissionPage
import app.coon.core.permissions.domain.GrantInstallPermissionsUseCase
import app.coon.feature.apps.data.datasource.system.AppsDataSource
import app.coon.feature.apps.domain.AppAction
import app.coon.feature.apps.domain.AppDetailMeta
import app.coon.feature.apps.domain.AppKind
import app.coon.feature.apps.domain.InstalledApp
import app.coon.feature.apps.domain.VitalApps
import java.util.concurrent.Executor
import java.util.concurrent.Executors

@Suppress("TooManyFunctions")
interface AppsRepository {
    fun loadApps(callback: (Result<List<InstalledApp>>) -> Unit): ForegroundWork

    fun icon(packageName: String): Drawable?

    fun launchIntent(packageName: String): Intent?

    fun runOperation(
        packageName: String,
        action: AppAction,
        callback: (Result<Unit>) -> Unit,
    ): ForegroundWork

    fun loadPermissions(
        packageName: String,
        callback: (Result<AppPermissionPage>) -> Unit,
    ): ForegroundWork

    fun setPermissionAccess(
        packageName: String,
        permission: String,
        grant: Boolean,
        callback: (Result<Unit>) -> Unit,
    ): ForegroundWork

    fun grantMissingPermissions(
        packageName: String,
        callback: (Result<Int>) -> Unit,
    ): ForegroundWork

    fun loadAppOps(
        packageName: String,
        callback: (Result<List<AppOpEntry>>) -> Unit,
    ): ForegroundWork

    fun setAppOpMode(
        packageName: String,
        opCode: Int,
        mode: Int,
        callback: (Result<Unit>) -> Unit,
    ): ForegroundWork

    fun setBatteryExempt(
        packageName: String,
        exempt: Boolean,
        callback: (Result<Unit>) -> Unit,
    ): ForegroundWork

    /** Đọc chữ ký + trạng thái miễn trừ pin của app trên executor — binder I/O, không gọi trên main. */
    fun loadDetailMeta(
        packageName: String,
        callback: (Result<AppDetailMeta>) -> Unit,
    ): ForegroundWork

    fun cancelForegroundWork()
}

@Suppress("TooManyFunctions")
class AppsRepositoryImpl(
    private val source: AppsDataSource,
    private val permissionsSource: PackagePermissionsDataSource,
    private val installer: PackageInstallerDataSource? = null,
    private val executor: Executor = Executors.newSingleThreadExecutor(),
    private val dispatch: ((() -> Unit) -> Unit) = mainDispatch,
    private val grantInstallPermissions: GrantInstallPermissionsUseCase = GrantInstallPermissionsUseCase(permissionsSource),
) : AppsRepository {
    private val tasks = ForegroundTasks(executor, dispatch)

    override fun loadApps(callback: (Result<List<InstalledApp>>) -> Unit): ForegroundWork = tasks.submit(callback) { source.loadApps() }

    override fun icon(packageName: String): Drawable? = source.icon(packageName)

    override fun launchIntent(packageName: String): Intent? = source.launchIntent(packageName)

    override fun runOperation(
        packageName: String,
        action: AppAction,
        callback: (Result<Unit>) -> Unit,
    ): ForegroundWork {
        val work = tasks.spawn()
        executor.execute {
            try {
                work.check()
                require(VitalApps.canModify(packageName)) { "Vital app is read-only" }
                when (action) {
                    AppAction.FORCE_STOP -> source.forceStop(packageName)
                    AppAction.DISABLE -> source.setEnabled(packageName, false)
                    AppAction.ENABLE -> source.setEnabled(packageName, true)
                    AppAction.REMOVE_UPDATES -> {
                        require(source.packageState(packageName)?.kind == AppKind.UPDATED_SYSTEM) {
                            "Remove updates requires an updated system app"
                        }
                        uninstallAsync(packageName, work, callback)
                        return@execute
                    }
                    AppAction.UNINSTALL -> {
                        require(source.packageState(packageName)?.kind == AppKind.USER) {
                            "Uninstall requires a user app"
                        }
                        uninstallAsync(packageName, work, callback)
                        return@execute
                    }
                    AppAction.CLEAR_DATA -> require(source.clearData(packageName)) { "Clear data rejected by system" }
                    AppAction.CLEAR_CACHE -> source.clearCache(packageName)
                }
                tasks.deliver(work, callback, Result.success(Unit))
            } catch (error: Exception) {
                tasks.deliver(work, callback, Result.failure(error))
            }
        }
        return work
    }

    /** Gỡ qua core PackageInstaller: commit trả sớm, kết quả thật về qua receiver rồi mới finish. */
    private fun uninstallAsync(
        packageName: String,
        work: ForegroundWork,
        callback: (Result<Unit>) -> Unit,
    ) {
        val installer =
            requireNotNull(installer) { "Package installer unavailable" }
        installer.uninstall(packageName, work) { result -> tasks.deliver(work, callback, result) }
    }

    override fun cancelForegroundWork() {
        tasks.cancelAll()
    }

    override fun loadPermissions(
        packageName: String,
        callback: (Result<AppPermissionPage>) -> Unit,
    ): ForegroundWork = tasks.submit(callback) { permissionsSource.permissions(packageName) }

    override fun setPermissionAccess(
        packageName: String,
        permission: String,
        grant: Boolean,
        callback: (Result<Unit>) -> Unit,
    ): ForegroundWork =
        tasks.submit(callback) {
            require(!VitalApps.isVital(packageName)) { "Vital app permissions are read-only" }
            permissionsSource.setAccess(packageName, permission, grant)
        }

    override fun grantMissingPermissions(
        packageName: String,
        callback: (Result<Int>) -> Unit,
    ): ForegroundWork =
        tasks.submit(callback) {
            require(!VitalApps.isVital(packageName)) { "Vital app permissions are read-only" }
            val result = grantInstallPermissions(packageName, freshInstall = true)
            require(result.failed.isEmpty()) {
                "Grant failed for ${result.failed.size} permission(s): ${result.failed.keys.joinToString()}"
            }
            result.granted.size
        }

    override fun loadAppOps(
        packageName: String,
        callback: (Result<List<AppOpEntry>>) -> Unit,
    ): ForegroundWork = tasks.submit(callback) { permissionsSource.appOps(packageName) }

    override fun setAppOpMode(
        packageName: String,
        opCode: Int,
        mode: Int,
        callback: (Result<Unit>) -> Unit,
    ): ForegroundWork =
        tasks.submit(callback) {
            require(!VitalApps.isVital(packageName)) { "Vital app ops are read-only" }
            permissionsSource.setAppOpModeCompat(packageName, opCode, mode)
        }

    override fun setBatteryExempt(
        packageName: String,
        exempt: Boolean,
        callback: (Result<Unit>) -> Unit,
    ): ForegroundWork =
        tasks.submit(callback) {
            require(!VitalApps.isVital(packageName)) { "Vital app battery state is read-only" }
            source.setBatteryExempt(packageName, exempt)
        }

    override fun loadDetailMeta(
        packageName: String,
        callback: (Result<AppDetailMeta>) -> Unit,
    ): ForegroundWork =
        tasks.submit(callback) {
            AppDetailMeta(source.signature(packageName), source.isBatteryExempt(packageName))
        }
}
