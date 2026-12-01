package app.coon.app

import android.content.Context
import app.coon.R
import app.coon.core.ui.ModalHost
import app.coon.core.ui.SessionLifecycle
import app.coon.feature.hub.data.HubRepository
import app.coon.feature.hub.ui.HubCallbacks
import app.coon.feature.hub.ui.HubIcons
import app.coon.feature.hub.ui.HubScreen
import app.coon.feature.hub.ui.HubStateHolder

class HubSession(
    context: Context,
    private val repository: HubRepository,
    modalHost: ModalHost,
) : Session {
    private val strings =
        mapOf(
            "all" to R.string.hub_all,
            "catalog_error" to R.string.hub_catalog_error,
            "operation_error" to R.string.hub_operation_error,
            "missing_dependency" to R.string.hub_missing_dependency,
            "hook_error" to R.string.hub_hook_error,
            "reboot_error" to R.string.hub_reboot_error,
            "permission_error" to R.string.hub_permission_error,
        )
    private val holder = HubStateHolder(repository, { key -> context.getString(strings.getValue(key)) })
    private val icons = HubIcons(repository)
    private val lifecycle =
        SessionLifecycle(
            listOf(
                {
                    icons.start()
                    holder.start()
                } to {
                    icons.stop()
                    holder.stop()
                    screen.closeModal()
                },
            ),
        )
    override val screen =
        HubScreen(
            context,
            HubCallbacks(
                onQuery = holder::query,
                onTag = holder::tag,
                onReset = holder::reset,
                onRetry = holder::refresh,
                onCardAction = holder::action,
                onConfirm = holder::confirm,
                onCancel = holder::cancel,
                onDismiss = holder::dismiss,
                onReboot = holder::reboot,
                onRemoveUpdates = holder::removeUpdates,
            ),
            modalHost,
            icons,
        )

    init {
        holder.observe(screen::render)
    }

    override fun start() = lifecycle.start()

    override fun stop() = lifecycle.stop()

    override fun destroy() {
        lifecycle.destroy()
        holder.destroy()
        icons.destroy()
    }

    fun openPackage(packageName: String) = holder.openPackage(packageName)

    override fun handleBack(): Boolean = screen.handleBack()
}
