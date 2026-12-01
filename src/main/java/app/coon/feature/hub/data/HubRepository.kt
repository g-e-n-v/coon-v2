package app.coon.feature.hub.data

import android.content.Context
import app.coon.core.data.ForegroundWork
import app.coon.core.data.datasource.system.PackageInstallerDataSource
import app.coon.core.data.mainDispatch
import app.coon.core.permissions.domain.GrantInstallPermissionsUseCase
import app.coon.feature.hub.domain.HubIconIdentity
import app.coon.feature.hub.domain.HubOperation
import app.coon.feature.hub.domain.HubSnapshot
import java.io.File
import java.util.concurrent.Executor
import java.util.concurrent.Executors

interface HubRepository {
    fun refresh(callback: (Result<HubSnapshot>) -> Unit): ForegroundWork

    fun install(
        packageName: String,
        callback: (Result<HubOperation>) -> Unit,
    ): ForegroundWork

    fun uninstall(
        packageName: String,
        callback: (Result<HubOperation>) -> Unit,
    ): ForegroundWork

    fun loadIcon(
        identity: HubIconIdentity,
        callback: (Result<File>) -> Unit,
    ): ForegroundWork

    fun cancelForegroundWork()

    fun confirmReboot(
        token: String,
        callback: (Result<Unit>) -> Unit,
    )
}

class HubRepositoryImpl(
    context: Context,
    packageInstaller: PackageInstallerDataSource,
    autoGrant: GrantInstallPermissionsUseCase,
    executor: Executor = Executors.newSingleThreadExecutor(),
    dispatch: ((() -> Unit) -> Unit) = mainDispatch,
) : HubRepository by HubRepositoryBackend(context.applicationContext, packageInstaller, autoGrant, executor, dispatch)
