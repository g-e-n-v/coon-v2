package app.coon.app

import android.content.Context
import app.coon.core.ui.ModalHost
import app.coon.core.ui.SessionLifecycle
import app.coon.feature.apps.data.ApkInstaller
import app.coon.feature.apps.data.AppsRepository
import app.coon.feature.apps.ui.AppIcons
import app.coon.feature.apps.ui.AppsCallbacks
import app.coon.feature.apps.ui.AppsEvent
import app.coon.feature.apps.ui.AppsScreen
import app.coon.feature.apps.ui.AppsStateHolder

class AppsSession(
    private val context: Context,
    private val repository: AppsRepository,
    apkInstaller: ApkInstaller,
    modalHost: ModalHost,
) : Session {
    private val holder = AppsStateHolder(repository, apkInstaller)
    private val icons = AppIcons(repository::icon)
    private val lifecycle =
        SessionLifecycle(
            listOf(
                {
                    holder.observeState(screen::render)
                    holder.observeEvents { drainEvents() }
                    holder.start()
                    drainEvents()
                } to {
                    screen.closeModal()
                    holder.stop()
                },
            ),
        )
    override val screen =
        AppsScreen(
            context,
            icons,
            AppsCallbacks(
                onRetry = holder::refresh,
                onOpen = holder::openApp,
                onAction = holder::requestAction,
                onSelect = holder::select,
                onConfirm = holder::confirmOperation,
                onClose = holder::onModalClose,
                onPermissionToggle = holder::setPermissionAccess,
                onGrantMissing = holder::grantMissingPermissions,
                onApkInstall = holder::confirmApkInstall,
                onOpEdit = holder::openOpModeSelector,
                onAppOpMode = holder::setAppOpMode,
                onBatteryExempt = holder::setBatteryExempt,
            ),
            modalHost,
        )

    override fun start() = lifecycle.start()

    override fun stop() = lifecycle.stop()

    override fun destroy() {
        lifecycle.destroy()
        holder.destroy()
        icons.destroy()
    }

    override fun handleBack(): Boolean = screen.handleBack()

    fun openApk(uri: String) = holder.openApk(uri)

    private fun drainEvents() = holder.drainEvents(::handleEvent)

    private fun handleEvent(event: AppsEvent) {
        when (event) {
            is AppsEvent.OpenApp -> repository.launchIntent(event.packageName)?.let { context.startActivity(it) }
        }
    }
}
