package app.coon.feature.settings.ui

import app.coon.core.ui.EventQueue
import app.coon.core.ui.StateHolderCore
import app.coon.feature.settings.data.SettingsRepository
import app.coon.feature.settings.domain.SteeringAction
import app.coon.feature.settings.domain.SteeringGesture
import app.coon.feature.settings.domain.SteeringGroup
import app.coon.feature.settings.domain.SteeringSlot

enum class SettingsCategory {
    SYSTEM,
    DISPLAY,
    STEERING,
    DEVELOPER,
}

data class SettingsUiState(
    val category: SettingsCategory = SettingsCategory.SYSTEM,
    val languageTag: String? = null,
    val autoStart: Boolean = true,
    val wifiBoot: Boolean = false,
    val adbWifi: Boolean = false,
    val adbUsb: Boolean = false,
    val steeringUnlocked: Boolean = false,
    val steeringSlots: List<SteeringSlot> = SteeringSlot.DEFAULTS,
)

@Suppress("TooManyFunctions") // Bốn nhóm cài đặt (ngôn ngữ, hệ thống, vô lăng, nhà phát triển) + hàng đợi event trên một state core.
class SettingsStateHolder(
    private val repository: SettingsRepository,
) : StateHolderCore<SettingsUiState>(defaultState = { SettingsUiState() }) {
    private val queue = EventQueue<SettingsEvent>(canObserve = { !destroyed }, canEmit = { isActive })
    private var languageRevision = 0
    private var adbWifiRevision = 0
    private var adbUsbRevision = 0
    private var autoStartRevision = 0
    private var wifiBootRevision = 0
    private var steeringRevision = 0
    private var loadToken = 0

    override fun register(token: Int) {
        load(token)
        if (isCurrent(token)) queue.poke()
    }

    fun observeEvents(listener: () -> Unit) = queue.observeEvents(listener)

    fun nextEvent(): SettingsEvent? = queue.next()

    fun acknowledgeEvent() = queue.acknowledge()

    fun drainEvents(onEvent: (SettingsEvent) -> Unit) = queue.drain(onEvent)

    fun refresh() {
        if (isActive) load(generation)
    }

    fun select(category: SettingsCategory) {
        if (isActive) publish(state.copy(category = category))
    }

    fun setLanguage(tag: String) {
        if (!isActive) return
        val lifecycle = generation
        val token = ++languageRevision
        publish(state.copy(languageTag = tag))
        if (!isCurrent(lifecycle) || token != languageRevision) return
        repository.setSystemLanguage(tag) { actual ->
            if (isCurrent(lifecycle) && token == languageRevision && actual != state.languageTag) {
                publish(state.copy(languageTag = actual))
            }
        }
    }

    fun setAutoStart(enabled: Boolean) {
        if (!isActive) return
        autoStartRevision++
        publish(state.copy(autoStart = repository.setAutoStartEnabled(enabled)))
    }

    fun setWifiBoot(enabled: Boolean) {
        if (!isActive) return
        wifiBootRevision++
        publish(state.copy(wifiBoot = repository.wifiBoot.setEnabled(enabled)))
    }

    fun setAdbWifi(enabled: Boolean) {
        if (!isActive) return
        val lifecycle = generation
        val token = ++adbWifiRevision
        repository.setAdbWifiEnabled(enabled) { actual ->
            if (isCurrent(lifecycle) && token == adbWifiRevision) publish(state.copy(adbWifi = actual))
        }
    }

    fun setAdbUsb(enabled: Boolean) {
        if (!isActive) return
        val lifecycle = generation
        val token = ++adbUsbRevision
        repository.setAdbUsbEnabled(enabled) { actual ->
            if (isCurrent(lifecycle) && token == adbUsbRevision) publish(state.copy(adbUsb = actual))
        }
    }

    fun onSteeringSlotSelected(
        group: SteeringGroup,
        gesture: SteeringGesture,
        action: SteeringAction,
    ) {
        if (!isActive || !state.steeringUnlocked) return
        steeringRevision++
        repository.setSteeringSlot(group, gesture, action)
        publish(state.copy(steeringSlots = repository.steeringSlots()))
    }

    fun onSteeringReset() {
        if (!isActive || !state.steeringUnlocked) return
        steeringRevision++
        repository.resetSteeringSlots()
        publish(state.copy(steeringSlots = repository.steeringSlots()))
    }

    fun openHub() {
        if (isActive) queue.enqueue(SettingsEvent.OpenHub)
    }

    override fun onStop() {
        queue.detach()
    }

    override fun onDestroy() {
        queue.clear()
    }

    private fun load(lifecycle: Int) {
        val token = ++loadToken
        val autoStartVersion = autoStartRevision
        val wifiBootVersion = wifiBootRevision
        val steeringVersion = steeringRevision
        val languageTag =
            try {
                repository.languageTag()
            } catch (_: Exception) {
                null
            }
        publish(
            state.copy(
                languageTag = languageTag,
                adbWifi = repository.adbWifiEnabled(),
                adbUsb = repository.adbUsbEnabled(),
            ),
        )
        if (!isCurrent(lifecycle) || token != loadToken) return
        repository.loadSettings { snapshot ->
            if (isCurrent(lifecycle) && token == loadToken) {
                publish(
                    state.copy(
                        autoStart = if (autoStartVersion == autoStartRevision) snapshot.autoStart else state.autoStart,
                        wifiBoot = if (wifiBootVersion == wifiBootRevision) snapshot.wifiBoot else state.wifiBoot,
                        steeringSlots = if (steeringVersion == steeringRevision) snapshot.steeringSlots else state.steeringSlots,
                    ),
                )
            }
        }
        if (!isCurrent(lifecycle) || token != loadToken) return
        repository.steeringUnlocked { unlocked ->
            if (isCurrent(lifecycle) && token == loadToken && unlocked != state.steeringUnlocked) {
                publish(state.copy(steeringUnlocked = unlocked))
            }
        }
    }
}

sealed interface SettingsEvent {
    data object OpenHub : SettingsEvent
}
