package app.coon.app

import android.content.Context
import app.coon.core.ui.ModalHost
import app.coon.core.ui.SessionLifecycle
import app.coon.feature.settings.data.SettingsRepository
import app.coon.feature.settings.data.datasource.system.AndroidSteeringUnlockDataSource
import app.coon.feature.settings.domain.SteeringAction
import app.coon.feature.settings.domain.SteeringGesture
import app.coon.feature.settings.domain.SteeringGroup
import app.coon.feature.settings.ui.SettingsCategory
import app.coon.feature.settings.ui.SettingsEvent
import app.coon.feature.settings.ui.SettingsScreen
import app.coon.feature.settings.ui.SettingsStateHolder

class SettingsSession(
    context: Context,
    repository: SettingsRepository,
    private val onOpenHubPackage: (String) -> Unit,
    modalHost: ModalHost,
) : Session {
    private val holder = SettingsStateHolder(repository)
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
        SettingsScreen(
            context,
            object : SettingsScreen.Callbacks {
                override fun onCategory(category: SettingsCategory) = holder.select(category)

                override fun onLanguage(tag: String) = holder.setLanguage(tag)

                override fun onAutoStart(enabled: Boolean) = holder.setAutoStart(enabled)

                override fun onWifiBoot(enabled: Boolean) = holder.setWifiBoot(enabled)

                override fun onAdbWifi(enabled: Boolean) = holder.setAdbWifi(enabled)

                override fun onAdbUsb(enabled: Boolean) = holder.setAdbUsb(enabled)

                override fun onSteeringAction(
                    group: SteeringGroup,
                    gesture: SteeringGesture,
                    action: SteeringAction,
                ) = holder.onSteeringSlotSelected(group, gesture, action)

                override fun onSteeringReset() = holder.onSteeringReset()

                override fun onOpenHub() = holder.openHub()
            },
            modalHost,
        )

    override fun start() = lifecycle.start()

    override fun stop() = lifecycle.stop()

    override fun destroy() = lifecycle.destroy()

    fun refresh() = holder.refresh()

    override fun handleBack(): Boolean = screen.handleBack()

    fun handleLocaleChange() {
        screen.handleLocaleChange()
        holder.refresh()
    }

    private fun drainEvents() = holder.drainEvents(::handleEvent)

    private fun handleEvent(event: SettingsEvent) {
        when (event) {
            SettingsEvent.OpenHub -> onOpenHubPackage(AndroidSteeringUnlockDataSource.KEYSERVER_PACKAGE)
        }
    }
}
