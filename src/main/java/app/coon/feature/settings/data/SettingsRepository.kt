package app.coon.feature.settings.data

import android.content.Context
import app.coon.core.data.ForegroundTasks
import app.coon.feature.settings.data.datasource.local.CoonSettingsLocalDataSource
import app.coon.feature.settings.data.datasource.system.AndroidAdbDataSource
import app.coon.feature.settings.data.datasource.system.AndroidLocaleDataSource
import app.coon.feature.settings.data.datasource.system.AndroidSteeringUnlockDataSource
import app.coon.feature.settings.data.datasource.system.AndroidSystemPropertiesDataSource
import app.coon.feature.settings.data.datasource.system.WifiBootJobService
import app.coon.feature.settings.data.datasource.system.WifiRecovery
import app.coon.feature.settings.domain.SteeringAction
import app.coon.feature.settings.domain.SteeringGesture
import app.coon.feature.settings.domain.SteeringGroup
import app.coon.feature.settings.domain.SteeringSlot
import java.util.concurrent.Executor
import java.util.concurrent.Executors

interface WifiBootSettings {
    fun setEnabled(enabled: Boolean): Boolean

    fun startBootEnable()
}

data class SettingsSnapshot(
    val autoStart: Boolean,
    val wifiBoot: Boolean,
    val steeringSlots: List<SteeringSlot>,
)

@Suppress("TooManyFunctions") // Một repository cho 4 nhóm cài đặt: mỗi nhóm một nguồn trạng thái riêng.
interface SettingsRepository {
    val wifiBoot: WifiBootSettings

    fun languageTag(): String

    fun setSystemLanguage(
        tag: String,
        onDone: (String) -> Unit,
    )

    fun autoStartEnabled(onDone: (Boolean) -> Unit)

    fun setAutoStartEnabled(enabled: Boolean): Boolean

    fun loadSettings(onDone: (SettingsSnapshot) -> Unit)

    fun adbWifiEnabled(): Boolean

    fun setAdbWifiEnabled(
        enabled: Boolean,
        onDone: (Boolean) -> Unit,
    )

    fun adbUsbEnabled(): Boolean

    fun setAdbUsbEnabled(
        enabled: Boolean,
        onDone: (Boolean) -> Unit,
    )

    fun steeringSlots(): List<SteeringSlot>

    fun setSteeringSlot(
        group: SteeringGroup,
        gesture: SteeringGesture,
        action: SteeringAction,
    )

    fun resetSteeringSlots()

    fun steeringUnlocked(onDone: (Boolean) -> Unit)
}

class WifiBootController(
    private val persistEnabled: (Boolean) -> Unit,
    private val executor: Executor,
    private val scheduleBoot: () -> Unit,
    private val updateBootEnabled: (Boolean) -> Unit,
) : WifiBootSettings {
    override fun setEnabled(enabled: Boolean): Boolean {
        updateBootEnabled(enabled)
        executor.execute { persistEnabled(enabled) }
        return enabled
    }

    override fun startBootEnable() = scheduleBoot()
}

@Suppress("TooManyFunctions") // Một repository cho 4 nhóm cài đặt: mỗi nhóm một nguồn trạng thái riêng.
class SettingsRepositoryImpl(
    context: Context,
    private val executor: Executor = Executors.newSingleThreadExecutor(),
) : SettingsRepository {
    private val tasks = ForegroundTasks(executor)
    private val local = CoonSettingsLocalDataSource(context)
    private val locale = AndroidLocaleDataSource()
    private val adb =
        AndroidAdbDataSource(
            AndroidSystemPropertiesDataSource(),
        )
    private val steering = AndroidSteeringUnlockDataSource(context)
    private val wifiBootController =
        WifiBootController(
            local::setWifiBootEnabled,
            executor,
            { WifiRecovery.receive(context.applicationContext, WifiRecoverySessionPolicy.Signal.BOOT) },
            { WifiBootJobService.setEnabled(context.applicationContext, it) },
        )

    private val steeringSlotsCache = SteeringSlotsCache()

    override val wifiBoot: WifiBootSettings get() = wifiBootController

    override fun languageTag(): String = locale.currentTag()

    override fun setSystemLanguage(
        tag: String,
        onDone: (String) -> Unit,
    ) {
        tasks.submit(callback = done(onDone)) {
            val applied = locale.setSystemLanguage(tag)
            if (applied) tag else locale.currentTag()
        }
    }

    override fun autoStartEnabled(onDone: (Boolean) -> Unit) {
        tasks.submit(callback = done(onDone)) { local.autoStartEnabled() }
    }

    override fun setAutoStartEnabled(enabled: Boolean): Boolean {
        executor.execute { local.setAutoStartEnabled(enabled) }
        return enabled
    }

    override fun loadSettings(onDone: (SettingsSnapshot) -> Unit) {
        val readSlots = steeringSlotsCache.loadFrom(::steeringSlotsFromStorage)
        tasks.submit(callback = done(onDone)) {
            SettingsSnapshot(local.autoStartEnabled(), local.wifiBootEnabled(), readSlots())
        }
    }

    override fun adbWifiEnabled(): Boolean = adb.wifiEnabled()

    override fun setAdbWifiEnabled(
        enabled: Boolean,
        onDone: (Boolean) -> Unit,
    ) {
        tasks.submit(callback = done(onDone)) { adb.setWifiEnabled(enabled) }
    }

    override fun adbUsbEnabled(): Boolean = adb.usbEnabled()

    override fun setAdbUsbEnabled(
        enabled: Boolean,
        onDone: (Boolean) -> Unit,
    ) {
        tasks.submit(callback = done(onDone)) { adb.setUsbEnabled(enabled) }
    }

    override fun steeringSlots(): List<SteeringSlot> = steeringSlotsCache.slots

    override fun setSteeringSlot(
        group: SteeringGroup,
        gesture: SteeringGesture,
        action: SteeringAction,
    ) {
        steeringSlotsCache.set(group, gesture, action)
        executor.execute { local.setSteeringAction(group.name, gesture.name, action.name) }
    }

    override fun resetSteeringSlots() {
        steeringSlotsCache.reset()
        executor.execute { local.clearSteeringActions() }
    }

    private fun steeringSlotsFromStorage(): List<SteeringSlot> =
        SteeringSlot.DEFAULTS.map { slot ->
            val stored = local.steeringAction(slot.group.name, slot.gesture.name)
            val action = stored?.let { runCatching { SteeringAction.valueOf(it) }.getOrNull() } ?: slot.action
            slot.copy(action = action)
        }

    private fun <T> done(onDone: (T) -> Unit): (Result<T>) -> Unit = { result -> result.getOrNull()?.let(onDone) }

    override fun steeringUnlocked(onDone: (Boolean) -> Unit) {
        tasks.submit(callback = done(onDone)) { steering.unlocked() }
    }
}

internal class SteeringSlotsCache {
    private var revision = 0

    @Volatile var slots = SteeringSlot.DEFAULTS
        private set

    fun loadFrom(read: () -> List<SteeringSlot>): () -> List<SteeringSlot> {
        val version = synchronized(this) { revision }
        return {
            val loaded = read()
            synchronized(this) {
                if (version == revision) slots = loaded
            }
            loaded
        }
    }

    @Synchronized
    fun set(
        group: SteeringGroup,
        gesture: SteeringGesture,
        action: SteeringAction,
    ) {
        revision++
        slots = slots.map { if (it.group == group && it.gesture == gesture) it.copy(action = action) else it }
    }

    @Synchronized
    fun reset() {
        revision++
        slots = SteeringSlot.DEFAULTS
    }
}
