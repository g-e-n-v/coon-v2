package app.coon.feature.settings.ui

import app.coon.feature.settings.data.SettingsRepository
import app.coon.feature.settings.data.SettingsSnapshot
import app.coon.feature.settings.data.WifiBootSettings
import app.coon.feature.settings.domain.SteeringAction
import app.coon.feature.settings.domain.SteeringGesture
import app.coon.feature.settings.domain.SteeringGroup
import app.coon.feature.settings.domain.SteeringSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsStateHolderTest {
    private class FakeSettingsRepository : SettingsRepository {
        var tag = "vi"
        var autoStart = true
        var wifiBootEnabledValue = false
        var adbWifi = false
        var adbUsb = false
        var steeringUnlocked = false
        var slots: List<SteeringSlot> = SteeringSlot.DEFAULTS
        val autoStartWrites = mutableListOf<Boolean>()
        val wifiBootWrites = mutableListOf<Boolean>()
        val adbWifiWrites = mutableListOf<Boolean>()
        val adbUsbWrites = mutableListOf<Boolean>()
        val slotWrites = mutableListOf<Triple<SteeringGroup, SteeringGesture, SteeringAction>>()
        var resetWrites = 0
        val languageRequests = mutableListOf<String>()
        var wifiBootStarts = 0
        val pending = mutableListOf<() -> Unit>()
        val workers = mutableListOf<() -> Unit>()
        var inline = false
        var unlockReads = 0

        fun capture() {
            val tasks = workers.toList()
            workers.clear()
            tasks.forEach { it() }
        }

        private fun work(action: () -> Unit) {
            if (inline) action() else workers += action
        }

        private fun deliver(action: () -> Unit) {
            if (inline) action() else pending += action
        }

        fun flush() {
            capture()
            val callbacks = pending.toList()
            pending.clear()
            callbacks.forEach { it() }
        }

        override val wifiBoot: WifiBootSettings =
            object : WifiBootSettings {
                override fun setEnabled(enabled: Boolean): Boolean {
                    wifiBootWrites += enabled
                    wifiBootEnabledValue = enabled
                    return wifiBootEnabledValue
                }

                override fun startBootEnable() {
                    wifiBootStarts++
                }
            }

        override fun languageTag() = tag

        override fun setSystemLanguage(
            tag: String,
            onDone: (String) -> Unit,
        ) {
            languageRequests += tag
            work {
                val actual = this.tag
                deliver { onDone(actual) }
            }
        }

        override fun autoStartEnabled(onDone: (Boolean) -> Unit) {
            work {
                val actual = autoStart
                deliver { onDone(actual) }
            }
        }

        override fun setAutoStartEnabled(enabled: Boolean): Boolean {
            autoStartWrites += enabled
            autoStart = enabled
            return autoStart
        }

        override fun loadSettings(onDone: (SettingsSnapshot) -> Unit) {
            work {
                val snapshot = SettingsSnapshot(autoStart, wifiBootEnabledValue, slots)
                deliver { onDone(snapshot) }
            }
        }

        override fun adbWifiEnabled() = adbWifi

        override fun setAdbWifiEnabled(
            enabled: Boolean,
            onDone: (Boolean) -> Unit,
        ) {
            adbWifiWrites += enabled
            work {
                adbWifi = enabled
                deliver { onDone(enabled) }
            }
        }

        override fun adbUsbEnabled() = adbUsb

        override fun setAdbUsbEnabled(
            enabled: Boolean,
            onDone: (Boolean) -> Unit,
        ) {
            adbUsbWrites += enabled
            work {
                adbUsb = enabled
                deliver { onDone(enabled) }
            }
        }

        override fun steeringSlots(): List<SteeringSlot> = slots

        override fun setSteeringSlot(
            group: SteeringGroup,
            gesture: SteeringGesture,
            action: SteeringAction,
        ) {
            slotWrites += Triple(group, gesture, action)
            slots =
                slots.map { slot ->
                    if (slot.group == group && slot.gesture == gesture) slot.copy(action = action) else slot
                }
        }

        override fun resetSteeringSlots() {
            resetWrites++
            slots = SteeringSlot.DEFAULTS
        }

        override fun steeringUnlocked(onDone: (Boolean) -> Unit) {
            unlockReads++
            work {
                val unlocked = steeringUnlocked
                deliver { onDone(unlocked) }
            }
        }
    }

    @Test
    fun independentReadbacksDoNotCancelEachOther() {
        for (wifiFirst in listOf(true, false)) {
            val repository = FakeSettingsRepository()
            val holder = SettingsStateHolder(repository)
            holder.start()
            repository.flush()
            holder.setLanguage("en")
            if (wifiFirst) {
                holder.setAdbWifi(true)
                holder.setAdbUsb(true)
            } else {
                holder.setAdbUsb(true)
                holder.setAdbWifi(true)
            }
            repository.flush()
            assertEquals("vi", holder.state.languageTag)
            assertEquals(true, holder.state.adbWifi)
            assertEquals(true, holder.state.adbUsb)
        }
    }

    @Test
    fun sameFieldReadbacksKeepLatestRequestWhenDeliveredInReverse() {
        val repository = FakeSettingsRepository()
        val holder = SettingsStateHolder(repository)
        holder.start()
        repository.flush()
        holder.setLanguage("en")
        repository.tag = "en"
        repository.capture()
        holder.setLanguage("zh")
        repository.tag = "zh"
        holder.setAdbWifi(true)
        holder.setAdbWifi(false)
        holder.setAdbUsb(true)
        holder.setAdbUsb(false)
        repository.capture()
        repository.pending.reverse()
        repository.flush()
        assertEquals("zh", holder.state.languageTag)
        assertEquals(false, holder.state.adbWifi)
        assertEquals(false, holder.state.adbUsb)
    }

    @Test
    fun previousLifecycleReadbacksCannotOverwriteRestartReads() {
        val repository = FakeSettingsRepository()
        val holder = SettingsStateHolder(repository)
        holder.start()
        repository.flush()
        holder.setLanguage("en")
        holder.setAdbWifi(true)
        holder.setAdbUsb(true)
        repository.capture()
        holder.stop()
        repository.tag = "zh"
        repository.adbWifi = false
        repository.adbUsb = false
        holder.start()
        repository.flush()
        assertEquals("zh", holder.state.languageTag)
        assertEquals(false, holder.state.adbWifi)
        assertEquals(false, holder.state.adbUsb)
    }

    @Test
    fun destroyedHolderIgnoresAllCapturedResults() {
        val repository = FakeSettingsRepository()
        repository.steeringUnlocked = true
        repository.autoStart = false
        val holder = SettingsStateHolder(repository)
        holder.start()
        holder.setLanguage("en")
        holder.setAdbWifi(true)
        holder.setAdbUsb(true)
        repository.capture()
        holder.destroy()
        repository.flush()
        assertEquals(SettingsUiState(), holder.state)
    }

    @Test
    fun capturedLoadPreservesWritesAndStillInitializesUntouchedFields() {
        for (writeAutoStart in listOf(true, false)) {
            val repository = FakeSettingsRepository()
            repository.autoStart = false
            repository.wifiBootEnabledValue = true
            val holder = SettingsStateHolder(repository)
            holder.start()
            holder.refresh()
            repository.capture()
            if (writeAutoStart) holder.setAutoStart(true) else holder.setWifiBoot(false)
            repository.flush()
            assertEquals(writeAutoStart, holder.state.autoStart)
            assertEquals(writeAutoStart, holder.state.wifiBoot)
        }
    }

    @Test
    fun capturedLoadCannotUndoSteeringSelectionOrReset() {
        for (reset in listOf(true, false)) {
            val repository = FakeSettingsRepository()
            repository.steeringUnlocked = true
            val holder = SettingsStateHolder(repository)
            holder.start()
            repository.flush()
            holder.onSteeringSlotSelected(SteeringGroup.MODE, SteeringGesture.LONG, SteeringAction.OPEN_COON)
            repository.autoStart = false
            repository.wifiBootEnabledValue = true
            holder.refresh()
            repository.capture()
            if (reset) {
                holder.onSteeringReset()
            } else {
                holder.onSteeringSlotSelected(SteeringGroup.GELLY, SteeringGesture.DOUBLE, SteeringAction.CAMERA_360)
            }
            val expected = holder.state.steeringSlots
            repository.flush()
            assertEquals(expected, holder.state.steeringSlots)
            assertEquals(false, holder.state.autoStart)
            assertEquals(true, holder.state.wifiBoot)
        }
    }

    @Test
    fun supersededLoadAndUnlockResultsAreIgnored() {
        val repository = FakeSettingsRepository()
        val holder = SettingsStateHolder(repository)
        holder.start()
        repository.capture()
        repository.autoStart = false
        repository.wifiBootEnabledValue = true
        repository.steeringUnlocked = true
        holder.refresh()
        repository.capture()
        repository.pending.reverse()
        repository.flush()
        assertEquals(false, holder.state.autoStart)
        assertEquals(true, holder.state.wifiBoot)
        assertEquals(true, holder.state.steeringUnlocked)
    }

    @Test
    fun reentrantLanguageChangeDoesNotSubmitSupersededWrite() {
        val repository = FakeSettingsRepository()
        val holder = SettingsStateHolder(repository)
        holder.start()
        repository.flush()
        holder.observeState {
            if (it.languageTag == "en") holder.setLanguage("zh")
        }
        holder.setLanguage("en")
        assertEquals(listOf("zh"), repository.languageRequests)
        assertEquals("zh", holder.state.languageTag)
    }

    @Test
    fun languagePublishCannotSubmitWriteAfterStopOrDestroy() {
        for (destroy in listOf(true, false)) {
            val repository = FakeSettingsRepository()
            val holder = SettingsStateHolder(repository)
            holder.start()
            repository.flush()
            holder.observeState {
                if (it.languageTag == "en") {
                    if (destroy) holder.destroy() else holder.stop()
                }
            }
            holder.setLanguage("en")
            assertEquals(emptyList<String>(), repository.languageRequests)
        }
    }

    @Test
    fun reentrantRefreshOwnsLoadAndUnlockRequests() {
        for (inline in listOf(true, false)) {
            val repository = FakeSettingsRepository()
            repository.inline = inline
            val holder = SettingsStateHolder(repository)
            holder.observeState {
                if (it.languageTag == "vi") {
                    repository.tag = "zh"
                    repository.autoStart = false
                    repository.steeringUnlocked = true
                    holder.refresh()
                }
            }
            holder.start()
            assertEquals(if (inline) 0 else 2, repository.workers.size)
            repository.flush()
            assertEquals("zh", holder.state.languageTag)
            assertEquals(false, holder.state.autoStart)
            assertEquals(true, holder.state.steeringUnlocked)
        }
    }

    @Test
    fun reentrantRestartDoesNotScheduleOldLoad() {
        val repository = FakeSettingsRepository()
        val holder = SettingsStateHolder(repository)
        holder.observeState {
            if (it.languageTag == "vi") {
                holder.stop()
                repository.tag = "zh"
                holder.start()
            }
        }
        holder.start()
        assertEquals(2, repository.workers.size)
        repository.flush()
        assertEquals("zh", holder.state.languageTag)
    }

    @Test
    fun inlineLoadCallbackCannotScheduleUnlockAfterDestroy() {
        val repository = FakeSettingsRepository()
        repository.inline = true
        repository.autoStart = false
        val holder = SettingsStateHolder(repository)
        holder.observeState {
            if (!it.autoStart) holder.destroy()
        }
        holder.start()
        assertEquals(SettingsUiState(), holder.state)
        assertEquals(0, repository.unlockReads)
        repository.inline = false
        holder.refresh()
        assertEquals(0, repository.workers.size)
    }

    @Test
    fun refreshReadsSourceWhileLanguagePendingButDoesNotCancelItsReadback() {
        val repository = FakeSettingsRepository()
        val holder = SettingsStateHolder(repository)
        holder.start()
        repository.flush()
        holder.setLanguage("en")
        holder.refresh()
        assertEquals("vi", holder.state.languageTag)
        repository.tag = "en"
        repository.flush()
        assertEquals("en", holder.state.languageTag)
    }

    @Test
    fun startPublishesStateFromRepositoryAfterLoad() {
        val repository = FakeSettingsRepository()
        val holder = SettingsStateHolder(repository)
        holder.start()
        assertEquals("vi", holder.state.languageTag)
        assertEquals(false, holder.state.wifiBoot)
        assertEquals(false, holder.state.steeringUnlocked)
        assertEquals(SteeringSlot.DEFAULTS, holder.state.steeringSlots)
        repository.flush()
        assertEquals(true, holder.state.autoStart)
        assertEquals(false, holder.state.wifiBoot)
        assertEquals(false, holder.state.adbWifi)
        assertEquals(false, holder.state.adbUsb)
        assertEquals(false, holder.state.steeringUnlocked)
        holder.stop()
    }

    @Test
    fun selectChangesCategoryOnly() {
        val holder = SettingsStateHolder(FakeSettingsRepository())
        holder.start()
        holder.select(SettingsCategory.STEERING)
        assertEquals(SettingsCategory.STEERING, holder.state.category)
        holder.stop()
    }

    @Test
    fun togglesBeforeStartDoNotWrite() {
        val repository = FakeSettingsRepository()
        val holder = SettingsStateHolder(repository)
        holder.setAutoStart(false)
        holder.setWifiBoot(false)
        assertEquals(0, repository.autoStartWrites.size)
        assertEquals(0, repository.wifiBootWrites.size)
    }

    @Test
    fun autoStartWritePublishesReadback() {
        val repository = FakeSettingsRepository()
        val holder = SettingsStateHolder(repository)
        holder.start()
        repository.flush()
        holder.setAutoStart(false)
        assertEquals(listOf(false), repository.autoStartWrites)
        assertEquals(false, holder.state.autoStart)
        holder.stop()
    }

    @Test
    fun wifiBootWritePublishesReadback() {
        val repository = FakeSettingsRepository()
        val holder = SettingsStateHolder(repository)
        holder.start()
        repository.flush()
        holder.setWifiBoot(true)
        assertEquals(listOf(true), repository.wifiBootWrites)
        assertEquals(true, holder.state.wifiBoot)
        holder.stop()
    }

    @Test
    fun adbWifiPublishesOnlyAfterReadback() {
        val repository = FakeSettingsRepository()
        val holder = SettingsStateHolder(repository)
        holder.start()
        repository.flush()
        holder.setAdbWifi(true)
        assertEquals(listOf(true), repository.adbWifiWrites)
        assertEquals(false, holder.state.adbWifi)
        repository.flush()
        assertEquals(true, holder.state.adbWifi)
        holder.stop()
    }

    @Test
    fun adbUsbPublishesOnlyAfterReadback() {
        val repository = FakeSettingsRepository()
        val holder = SettingsStateHolder(repository)
        holder.start()
        repository.flush()
        holder.setAdbUsb(true)
        assertEquals(listOf(true), repository.adbUsbWrites)
        assertEquals(false, holder.state.adbUsb)
        repository.flush()
        assertEquals(true, holder.state.adbUsb)
        holder.stop()
    }

    @Test
    fun togglesAfterStopDoNotWrite() {
        val repository = FakeSettingsRepository()
        val holder = SettingsStateHolder(repository)
        holder.start()
        repository.flush()
        holder.stop()
        holder.setAdbWifi(true)
        assertEquals(0, repository.adbWifiWrites.size)
    }

    @Test
    fun languageIsOptimisticThenConvergesToReadback() {
        val repository = FakeSettingsRepository()
        val holder = SettingsStateHolder(repository)
        holder.start()
        holder.setLanguage("en")
        assertEquals("en", holder.state.languageTag)
        repository.tag = "en"
        repository.flush()
        assertEquals("en", holder.state.languageTag)
        holder.stop()
    }

    @Test
    fun failedLanguageChangeFallsBackToRealTag() {
        val repository = FakeSettingsRepository()
        val holder = SettingsStateHolder(repository)
        holder.start()
        holder.setLanguage("zh")
        assertEquals("zh", holder.state.languageTag)
        repository.tag = "vi"
        repository.flush()
        assertEquals("vi", holder.state.languageTag)
        holder.stop()
    }

    @Test
    fun lateLanguageResultIsIgnored() {
        val repository = FakeSettingsRepository()
        val holder = SettingsStateHolder(repository)
        holder.start()
        holder.setLanguage("en")
        holder.stop()
        repository.tag = "en"
        repository.flush()
        holder.start()
        assertEquals("en", holder.state.languageTag)
        repository.flush()
        assertEquals("en", holder.state.languageTag)
        holder.stop()
    }

    @Test
    fun steeringSlotSelectionIsLockedUntilPatch() {
        val repository = FakeSettingsRepository()
        val holder = SettingsStateHolder(repository)
        holder.start()
        repository.flush()
        holder.onSteeringSlotSelected(SteeringGroup.GELLY, SteeringGesture.SINGLE, SteeringAction.CAMERA_360)
        assertEquals(0, repository.slotWrites.size)
        assertEquals(
            SteeringAction.GO_HOME,
            holder.state.steeringSlots
                .first { it.gesture == SteeringGesture.SINGLE }
                .action,
        )
        repository.steeringUnlocked = true
        holder.refresh()
        repository.flush()
        holder.onSteeringSlotSelected(SteeringGroup.GELLY, SteeringGesture.SINGLE, SteeringAction.CAMERA_360)
        assertEquals(
            SteeringAction.CAMERA_360,
            holder.state.steeringSlots
                .first { it.gesture == SteeringGesture.SINGLE }
                .action,
        )
        assertEquals(
            listOf(Triple(SteeringGroup.GELLY, SteeringGesture.SINGLE, SteeringAction.CAMERA_360)),
            repository.slotWrites,
        )
        holder.stop()
    }

    @Test
    fun steeringSelectionPersistsAcrossReload() {
        val repository = FakeSettingsRepository()
        repository.steeringUnlocked = true
        val holder = SettingsStateHolder(repository)
        holder.start()
        repository.flush()
        holder.onSteeringSlotSelected(SteeringGroup.GELLY, SteeringGesture.DOUBLE, SteeringAction.CAMERA_360)
        holder.refresh()
        repository.flush()
        assertEquals(
            SteeringAction.CAMERA_360,
            holder.state.steeringSlots
                .first { it.group == SteeringGroup.GELLY && it.gesture == SteeringGesture.DOUBLE }
                .action,
        )
        holder.stop()
    }

    @Test
    fun steeringResetRestoresDefaultsWhenUnlocked() {
        val repository = FakeSettingsRepository()
        repository.steeringUnlocked = true
        val holder = SettingsStateHolder(repository)
        holder.start()
        repository.flush()
        holder.onSteeringSlotSelected(SteeringGroup.MODE, SteeringGesture.LONG, SteeringAction.OPEN_COON)
        holder.onSteeringReset()
        assertEquals(SteeringSlot.DEFAULTS, holder.state.steeringSlots)
        assertEquals(1, repository.resetWrites)
        holder.stop()
    }

    @Test
    fun steeringUnlockArrivesOnlyAfterReadback() {
        val repository = FakeSettingsRepository()
        repository.steeringUnlocked = true
        val holder = SettingsStateHolder(repository)
        holder.start()
        assertEquals(false, holder.state.steeringUnlocked)
        repository.flush()
        assertEquals(true, holder.state.steeringUnlocked)
        holder.stop()
    }

    @Test
    fun steeringDefaultsMatchFactoryBehavior() {
        val defaults = SteeringSlot.DEFAULTS
        assertEquals(6, defaults.size)
        assertEquals(
            SteeringAction.GO_HOME,
            defaults.first { it.group == SteeringGroup.GELLY && it.gesture == SteeringGesture.SINGLE }.action,
        )
        assertEquals(
            SteeringAction.MEDIA_SOURCE,
            defaults.first { it.group == SteeringGroup.MODE && it.gesture == SteeringGesture.SINGLE }.action,
        )
        defaults
            .filter { it.gesture != SteeringGesture.SINGLE }
            .forEach { assertEquals(SteeringAction.NONE, it.action) }
    }

    @Test
    fun openHubEventDrainsOnceAndSurvivesStopStart() {
        val holder = SettingsStateHolder(FakeSettingsRepository())
        val drained = mutableListOf<SettingsEvent>()
        holder.observeEvents {
            holder.nextEvent()?.let {
                drained += it
                holder.acknowledgeEvent()
            }
        }
        holder.openHub()
        assertEquals(0, drained.size)
        holder.start()
        holder.openHub()
        assertEquals(listOf<SettingsEvent>(SettingsEvent.OpenHub), drained)
        assertNull(holder.nextEvent())
        holder.stop()
        holder.openHub()
        assertEquals(1, drained.size)
        holder.start()
        assertEquals(1, drained.size)
        holder.stop()
    }
}
