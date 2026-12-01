package app.coon.feature.home.data.datasource.system

import app.coon.core.data.datasource.system.SessionRuntime
import app.coon.core.vehicle.VehicleLink
import app.coon.core.vehicle.VehiclePropertySpec
import app.coon.core.vehicle.VehicleReading
import app.coon.core.vehicle.VehicleSessionOwner
import app.coon.core.vehicle.VehicleSessionResources
import app.coon.feature.home.domain.ThemeMode
import app.coon.feature.home.domain.VehicleStatusState
import app.coon.feature.home.domain.VehicleStatusVerification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleForegroundSourcesTest {
    @Test
    fun queuedIdleRefreshCannotUnlockAdmittedRequestOrReplaceConfirmedMode() {
        val harness = ForegroundSourcesHarness()
        val states = mutableListOf<SystemThemeState>()
        harness.owner.start()
        harness.theme.observe(states::add)
        harness.drain()
        val current = harness.generations.single()
        current.link.connect()
        harness.drain()
        current.link.themeValue = THEME_AUTO
        current.link.capture(THEME_PROPERTY).reading(VehicleReading(THEME_PROPERTY, THEME_AREA, THEME_AUTO, 0, 9_000))
        harness.drainWorkers()
        harness.theme.cycleMode()
        harness.drainMain()
        assertEquals(SystemThemeState(ThemeMode.LIGHT, true), states.last())
        harness.theme.cycleMode()
        harness.drainWorkers()
        assertEquals(listOf(Triple(THEME_PROPERTY, THEME_AREA, THEME_LIGHT)), current.link.writes)
        current.fireDelayed()
        harness.drain()
        assertEquals(SystemThemeState(ThemeMode.LIGHT), states.last())
        assertEquals(1, current.link.writes.size)
        harness.stop()
    }

    @Test
    fun admissionPublishesBusyImmediatelyAndRailReplaysItWithoutAnotherRequest() {
        val harness = ForegroundSourcesHarness()
        val states = mutableListOf<SystemThemeState>()
        harness.owner.start()
        val detach = harness.theme.observe(states::add)
        harness.drain()
        val current = harness.generations.single()
        current.link.connect()
        harness.drain()

        harness.theme.cycleMode()
        harness.theme.cycleMode()
        assertEquals(SystemThemeState(ThemeMode.LIGHT, true), states.last())
        assertTrue(current.link.writes.isEmpty())
        detach()
        val returning = mutableListOf<SystemThemeState>()
        harness.theme.observe(returning::add)
        assertEquals(listOf(SystemThemeState(ThemeMode.LIGHT, true)), returning)
        harness.theme.cycleMode()
        harness.drainWorkers()
        assertEquals(listOf(Triple(THEME_PROPERTY, THEME_AREA, THEME_DARK)), current.link.writes)
        assertEquals(SystemThemeState(ThemeMode.LIGHT, true), returning.last())
        current.fireDelayed()
        harness.drain()
        assertEquals(SystemThemeState(ThemeMode.DARK, false), returning.last())
        assertEquals(1, current.link.writes.size)
        harness.stop()
        assertEquals(SystemThemeState(), returning.last())
    }

    @Test
    fun sourcesAcquiredBeforeStartReplayUnknownWithoutCreatingResources() {
        val harness = ForegroundSourcesHarness()
        val modes = mutableListOf<ThemeMode?>()
        val states = mutableListOf<VehicleStatusState>()
        harness.theme.observe { modes += it.mode }
        harness.vehicle.observe(states::add)
        harness.theme.cycleMode()
        harness.drain()

        assertEquals(listOf<ThemeMode?>(null), modes)
        assertEquals(listOf(VehicleStatusState()), states)
        assertTrue(harness.generations.isEmpty())

        harness.owner.start()
        harness.drain()
        val current = harness.generations.single()
        assertNull(modes.last())
        assertEquals(VehicleStatusState(), states.last())
        assertTrue(current.link.reads.isEmpty())

        current.link.connect()
        current.link.emit(temperature(31f, 9_000))
        harness.drain()

        assertEquals(ThemeMode.LIGHT, modes.last())
        assertEquals(31f, states.last().status.outsideTemperatureC)
        harness.stop()
    }

    @Test
    fun sameSourcesRestartOnFreshLinkAndAcceptOlderTimestampFromNewGeneration() {
        val harness = ForegroundSourcesHarness()
        val theme = harness.theme
        val vehicle = harness.vehicle
        val modes = mutableListOf<ThemeMode?>()
        val states = mutableListOf<VehicleStatusState>()
        harness.owner.start()
        theme.observe { modes += it.mode }
        vehicle.observe(states::add)
        harness.drain()
        val first = harness.generations.single()
        first.link.connect()
        first.link.emit(temperature(37f, 9_000))
        harness.drain()
        assertEquals(ThemeMode.LIGHT, modes.last())
        assertEquals(37f, states.last().status.outsideTemperatureC)

        val modeCount = modes.size
        val stateCount = states.size
        harness.owner.stop()
        assertNull(modes.last())
        assertEquals(VehicleStatusState(), states.last())
        harness.nowNanos = 20_000
        harness.owner.start()
        harness.drain()

        assertSame(theme, harness.theme)
        assertSame(vehicle, harness.vehicle)
        assertEquals(2, harness.generations.size)
        assertEquals(1, first.link.releases)
        assertEquals(1, first.shutdowns)
        assertTrue(modes.drop(modeCount).all { it == null })
        assertTrue(states.drop(stateCount).all { it == VehicleStatusState() })

        val second = harness.generations.last()
        second.link.themeValue = THEME_DARK
        second.link.connect()
        second.link.emit(temperature(24f, 1_000))
        harness.drain()
        assertEquals(ThemeMode.DARK, modes.last())
        assertEquals(24f, states.last().status.outsideTemperatureC)

        val oldTheme = first.link.capture(THEME_PROPERTY)
        val oldVehicle = first.link.capture(OUTSIDE_TEMPERATURE)
        val currentModeCount = modes.size
        val currentStateCount = states.size
        assertEquals(1, oldTheme.generation)
        assertEquals(2, second.link.capture(THEME_PROPERTY).generation)
        first.link.themeValue = THEME_AUTO
        oldTheme.connected()
        oldTheme.reading(VehicleReading(THEME_PROPERTY, THEME_AREA, THEME_AUTO, 0, 19_000))
        oldTheme.disconnected()
        oldTheme.failed(IllegalStateException("Old theme callback"))
        oldVehicle.reading(temperature(52f, 19_000))
        oldVehicle.disconnected()
        harness.drain()

        assertEquals(currentModeCount, modes.size)
        assertEquals(currentStateCount, states.size)
        assertEquals(ThemeMode.DARK, modes.last())
        assertEquals(24f, states.last().status.outsideTemperatureC)
        harness.stop()
    }

    @Test
    fun stopDropsOldGenerationResultsAlreadyQueuedForMainDelivery() {
        val harness = ForegroundSourcesHarness()
        val modes = mutableListOf<ThemeMode?>()
        val states = mutableListOf<VehicleStatusState>()
        harness.owner.start()
        harness.theme.observe { modes += it.mode }
        harness.vehicle.observe(states::add)
        harness.drain()
        val first = harness.generations.single()
        first.link.connect()
        first.link.emit(temperature(33f, 8_000))
        harness.drain()
        first.link.themeValue = THEME_DARK
        first.link.capture(THEME_PROPERTY).reading(VehicleReading(THEME_PROPERTY, THEME_AREA, THEME_DARK, 0, 9_000))
        first.link.capture(OUTSIDE_TEMPERATURE).reading(temperature(34f, 9_000))
        assertEquals(ThemeMode.LIGHT, modes.last())
        assertEquals(33f, states.last().status.outsideTemperatureC)
        val modeCount = modes.size
        val stateCount = states.size

        harness.owner.stop()
        harness.owner.start()
        harness.drain()
        assertTrue(modes.drop(modeCount).all { it == null })
        assertTrue(states.drop(stateCount).all { it == VehicleStatusState() })
        val second = harness.generations.last()
        second.link.themeValue = THEME_AUTO
        second.link.connect()
        second.link.emit(temperature(21f, 1_000))
        harness.drain()
        assertEquals(ThemeMode.AUTO, modes.last())
        assertEquals(21f, states.last().status.outsideTemperatureC)
        harness.stop()
    }

    @Test
    fun railWithNoObserversKeepsResourcesAndCacheButStopInvalidatesInactiveSources() {
        val harness = ForegroundSourcesHarness()
        val modes = mutableListOf<ThemeMode?>()
        val states = mutableListOf<VehicleStatusState>()
        harness.owner.start()
        val detachTheme = harness.theme.observe { modes += it.mode }
        val detachVehicle = harness.vehicle.observe(states::add)
        harness.drain()
        val first = harness.generations.single()
        first.link.connect()
        first.link.emit(temperature(29f, 8_000))
        harness.drain()
        detachTheme()
        detachVehicle()
        val modeCount = modes.size
        val stateCount = states.size

        first.link.themeValue = THEME_AUTO
        first.link.emit(VehicleReading(THEME_PROPERTY, THEME_AREA, THEME_AUTO, 0, 9_000))
        first.link.emit(temperature(30f, 9_000))
        harness.drain()
        assertEquals(modeCount, modes.size)
        assertEquals(stateCount, states.size)
        assertEquals(0, first.link.releases)
        assertEquals(0, first.shutdowns)

        val returningModes = mutableListOf<ThemeMode?>()
        val returningStates = mutableListOf<VehicleStatusState>()
        val detachReturningTheme = harness.theme.observe { returningModes += it.mode }
        val detachReturningVehicle = harness.vehicle.observe(returningStates::add)
        assertEquals(listOf(ThemeMode.AUTO), returningModes)
        assertEquals(30f, returningStates.single().status.outsideTemperatureC)
        harness.drain()
        assertEquals(1, harness.generations.size)
        assertEquals(2, first.link.callbacks.size)
        detachReturningTheme()
        detachReturningVehicle()
        harness.stop()
        assertTrue(first.link.callbacks.all { it.detached })
        assertEquals(1, first.link.releases)
        assertEquals(1, first.shutdowns)

        harness.owner.start()
        harness.drain()
        assertEquals(1, harness.generations.size)
        val nextModes = mutableListOf<ThemeMode?>()
        val nextStates = mutableListOf<VehicleStatusState>()
        harness.theme.observe { nextModes += it.mode }
        harness.vehicle.observe(nextStates::add)
        assertTrue(nextModes.isNotEmpty() && nextModes.all { it == null })
        assertTrue(nextStates.isNotEmpty() && nextStates.all { it == VehicleStatusState() })
        harness.drain()
        assertEquals(2, harness.generations.size)
        val second = harness.generations.last()
        second.link.themeValue = THEME_DARK
        second.link.connect()
        second.link.emit(temperature(18f, 1_000))
        harness.drain()
        assertEquals(ThemeMode.DARK, nextModes.last())
        assertEquals(18f, nextStates.last().status.outsideTemperatureC)
        harness.stop()
    }

    @Test
    fun homeAndStatusBarObserversDetachIndependentlyWithoutClosingSharedSource() {
        val harness = ForegroundSourcesHarness()
        val home = mutableListOf<VehicleStatusState>()
        val statusBar = mutableListOf<VehicleStatusState>()
        harness.owner.start()
        val detachHome = harness.vehicle.observe(home::add)
        val detachStatusBar = harness.vehicle.observe(statusBar::add)
        harness.drain()
        val current = harness.generations.single()
        current.link.emit(temperature(26f, 7_000))
        harness.drain()
        assertEquals(26f, home.last().status.outsideTemperatureC)
        assertEquals(26f, statusBar.last().status.outsideTemperatureC)

        detachHome()
        detachHome()
        val homeCount = home.size
        current.link.emit(temperature(27f, 8_000))
        harness.drain()
        assertEquals(homeCount, home.size)
        assertEquals(27f, statusBar.last().status.outsideTemperatureC)
        assertEquals(1, current.link.callbacks.size)
        assertEquals(0, current.link.releases)

        detachStatusBar()
        val statusBarCount = statusBar.size
        current.link.emit(temperature(28f, 9_000))
        harness.drain()
        assertEquals(homeCount, home.size)
        assertEquals(statusBarCount, statusBar.size)
        val returningHome = mutableListOf<VehicleStatusState>()
        val detachReturningHome = harness.vehicle.observe(returningHome::add)
        assertEquals(28f, returningHome.single().status.outsideTemperatureC)
        detachReturningHome()
        harness.stop()
        assertEquals(homeCount, home.size)
        assertEquals(statusBarCount, statusBar.size)
        harness.owner.start()
        harness.drain()
        assertEquals(1, harness.generations.size)
        assertEquals(1, current.link.releases)
    }

    @Test
    fun themeCycleWaitsForActualReadAndOnlyPublishesConfirmedMode() {
        val harness = ForegroundSourcesHarness()
        val modes = mutableListOf<ThemeMode?>()
        harness.owner.start()
        harness.theme.observe { modes += it.mode }
        harness.theme.cycleMode()
        harness.drainWorkers()
        val current = harness.generations.single()
        harness.theme.cycleMode()
        current.link.themeValue = THEME_DARK
        current.link.connect()
        harness.theme.cycleMode()
        harness.drain()
        assertTrue(current.link.writes.isEmpty())
        assertEquals(ThemeMode.DARK, modes.last())

        harness.theme.cycleMode()
        harness.drainWorkers()
        assertEquals(listOf(Triple(THEME_PROPERTY, THEME_AREA, THEME_AUTO)), current.link.writes)
        assertEquals(ThemeMode.DARK, modes.last())
        current.fireDelayed()
        harness.drain()
        assertEquals(ThemeMode.AUTO, modes.last())
        harness.stop()
    }

    @Test
    fun stopAbandonsQueuedThemeWritesInsteadOfReplayingThemOnNextForeground() {
        val harness = ForegroundSourcesHarness()
        val modes = mutableListOf<ThemeMode?>()
        harness.owner.start()
        harness.theme.observe { modes += it.mode }
        harness.drain()
        val first = harness.generations.single()
        first.link.connect()
        harness.drain()
        assertEquals(ThemeMode.LIGHT, modes.last())

        harness.theme.cycleMode()
        harness.theme.cycleMode()
        harness.owner.stop()
        harness.theme.cycleMode()
        harness.owner.start()
        harness.drain()
        assertTrue(first.link.writes.isEmpty())
        assertNull(modes.last())

        val second = harness.generations.last()
        second.link.themeValue = THEME_DARK
        second.link.connect()
        harness.drain()
        second.fireDelayed()
        harness.drain()
        assertTrue(second.link.writes.isEmpty())
        assertEquals(ThemeMode.DARK, modes.last())
        harness.theme.cycleMode()
        harness.drainWorkers()
        assertEquals(listOf(Triple(THEME_PROPERTY, THEME_AREA, THEME_AUTO)), second.link.writes)
        second.fireDelayed()
        harness.drain()
        assertEquals(ThemeMode.AUTO, modes.last())
        harness.stop()
    }

    @Test
    fun stopDropsThemeConfirmationAndPendingCyclesFromPreviousGeneration() {
        val harness = ForegroundSourcesHarness()
        val modes = mutableListOf<ThemeMode?>()
        harness.owner.start()
        harness.theme.observe { modes += it.mode }
        harness.drain()
        val first = harness.generations.single()
        first.link.connect()
        harness.drain()
        harness.theme.cycleMode()
        harness.theme.cycleMode()
        harness.drainWorkers()
        assertEquals(listOf(Triple(THEME_PROPERTY, THEME_AREA, THEME_DARK)), first.link.writes)
        assertEquals(ThemeMode.LIGHT, modes.last())

        harness.owner.stop()
        first.fireDelayed()
        harness.owner.start()
        harness.drain()
        assertNull(modes.last())
        val second = harness.generations.last()
        second.link.themeValue = THEME_AUTO
        second.link.connect()
        harness.drain()
        second.fireDelayed()
        harness.drain()
        assertEquals(listOf(Triple(THEME_PROPERTY, THEME_AREA, THEME_DARK)), first.link.writes)
        assertTrue(second.link.writes.isEmpty())
        assertEquals(ThemeMode.AUTO, modes.last())
        harness.stop()
    }

    @Test
    fun themeMulticastStopsWhenFirstListenerInvalidatesForeground() {
        val harness = ForegroundSourcesHarness()
        val firstModes = mutableListOf<ThemeMode?>()
        val secondModes = mutableListOf<ThemeMode?>()
        harness.owner.start()
        harness.theme.observe { mode ->
            firstModes += mode.mode
            if (mode.mode != null) harness.owner.stop()
        }
        harness.theme.observe { secondModes += it.mode }
        harness.drain()
        val current = harness.generations.single()
        secondModes.clear()

        current.link.connect()
        harness.drain()

        assertEquals(listOf(ThemeMode.LIGHT), firstModes.filterNotNull())
        assertEquals(listOf<ThemeMode?>(null), secondModes)
    }

    @Test
    fun vehicleMulticastStopsWhenFirstListenerInvalidatesForeground() {
        val harness = ForegroundSourcesHarness()
        val firstStates = mutableListOf<VehicleStatusState>()
        val secondStates = mutableListOf<VehicleStatusState>()
        harness.owner.start()
        harness.vehicle.observe { state ->
            firstStates += state
            if (state.status.outsideTemperatureC != null) harness.owner.stop()
        }
        harness.vehicle.observe(secondStates::add)
        harness.drain()
        val current = harness.generations.single()
        secondStates.clear()

        current.link.emit(temperature(28f, 9_000))
        harness.drain()

        assertEquals(listOf(28f), firstStates.mapNotNull { it.status.outsideTemperatureC })
        assertEquals(listOf(VehicleStatusState()), secondStates)
    }

    @Test
    fun ownerStopDoesNotInstantiateUnusedLazySourcesOrResources() {
        val harness = ForegroundSourcesHarness()
        harness.owner.stop()
        harness.owner.start()
        harness.stop()
        assertEquals(0, harness.themeCreations)
        assertEquals(0, harness.vehicleCreations)
        assertTrue(harness.generations.isEmpty())

        val theme = harness.theme
        harness.owner.start()
        harness.stop()
        assertEquals(1, harness.themeCreations)
        assertEquals(0, harness.vehicleCreations)
        assertTrue(harness.generations.isEmpty())

        harness.owner.start()
        theme.observe {}
        harness.drain()
        harness.stop()
        assertEquals(1, harness.generations.size)
        assertEquals(1, harness.themeCreations)
        assertEquals(0, harness.vehicleCreations)
    }
}

private class ForegroundSourcesHarness {
    var nowNanos = 10_000L
    var themeCreations = 0
    var vehicleCreations = 0
    val generations = mutableListOf<ForegroundGeneration>()
    val owner =
        VehicleSessionOwner {
            val generation = ForegroundGeneration(generations.size + 1)
            generations += generation
            VehicleSessionResources(generation.runtime, generation.link)
        }
    val theme by lazy {
        themeCreations++
        AndroidSystemThemeDataSource(owner, now = { 0L })
    }
    val vehicle by lazy {
        vehicleCreations++
        AndroidVehicleStatusDataSource(
            owner,
            VehicleStatusVerification(outsideTemperatureC = true),
            now = { nowNanos },
        )
    }

    fun drainWorkers() {
        while (generations.any { it.worker.isNotEmpty() }) {
            generations.toList().forEach { generation ->
                while (generation.worker.isNotEmpty()) generation.worker.removeFirst()()
            }
        }
    }

    fun drainMain() {
        while (generations.any { it.main.isNotEmpty() }) {
            generations.toList().forEach { generation ->
                while (generation.main.isNotEmpty()) generation.main.removeFirst()()
            }
        }
    }

    fun drain() {
        while (generations.any { it.worker.isNotEmpty() || it.main.isNotEmpty() }) {
            drainWorkers()
            drainMain()
        }
    }

    fun stop() {
        owner.stop()
        drain()
    }
}

private class ForegroundGeneration(
    val number: Int,
) {
    val worker = ArrayDeque<() -> Unit>()
    val main = ArrayDeque<() -> Unit>()
    val delayed = mutableListOf<ForegroundDelayedTask>()
    var shutdowns = 0
    val runtime =
        SessionRuntime(
            executeWorker = worker::addLast,
            postMain = main::addLast,
            drainMain = main::clear,
            scheduleDelayed = { _, action ->
                val task = ForegroundDelayedTask(action)
                delayed += task
                val cancel: () -> Unit = { task.cancelled = true }
                cancel
            },
            shutdownWorker = {
                shutdowns++
                delayed.forEach { it.cancelled = true }
            },
        )
    val link = ForegroundVehicleLink(number, worker::addLast)

    fun fireDelayed() {
        val pending = delayed.toList()
        delayed.clear()
        pending.filterNot { it.cancelled }.forEach { worker.addLast(it.action) }
    }
}

private class ForegroundDelayedTask(
    val action: () -> Unit,
    var cancelled: Boolean = false,
)

private class ForegroundVehicleLink(
    val generation: Int,
    private val post: (() -> Unit) -> Unit,
) : VehicleLink {
    val callbacks = mutableListOf<ForegroundCallbacks>()
    val reads = mutableListOf<Pair<Int, Int>>()
    val writes = mutableListOf<Triple<Int, Int, Int>>()
    var themeValue = THEME_LIGHT
    var releases = 0

    override fun observe(
        specs: List<VehiclePropertySpec>,
        onReading: (VehicleReading) -> Unit,
        onPropertyError: (Int, Int) -> Unit,
        onConnected: () -> Unit,
        onDisconnected: () -> Unit,
        onSetupFailed: (Throwable) -> Unit,
    ): () -> Unit {
        check(releases == 0)
        val callback =
            ForegroundCallbacks(generation, specs, onReading, onPropertyError, onConnected, onDisconnected, onSetupFailed)
        callbacks += callback
        return { callback.detached = true }
    }

    override fun readInt(
        id: Int,
        area: Int,
    ): Int? {
        check(releases == 0)
        reads += id to area
        return if (id == THEME_PROPERTY && area == THEME_AREA) themeValue else null
    }

    override fun writeInt(
        id: Int,
        area: Int,
        value: Int,
    ) {
        check(releases == 0)
        writes += Triple(id, area, value)
        if (id == THEME_PROPERTY && area == THEME_AREA) themeValue = value
    }

    override fun release() {
        releases++
    }

    fun connect() {
        callbacks.filterNot { it.detached }.forEach { post(it.connected) }
    }

    fun emit(reading: VehicleReading) {
        callbacks
            .filter { !it.detached && it.specs.any { spec -> spec.id == reading.property } }
            .forEach { callback -> post { callback.reading(reading) } }
    }

    fun capture(property: Int): ForegroundCallbacks = callbacks.single { it.specs.any { spec -> spec.id == property } }
}

private class ForegroundCallbacks(
    val generation: Int,
    val specs: List<VehiclePropertySpec>,
    val reading: (VehicleReading) -> Unit,
    val propertyError: (Int, Int) -> Unit,
    val connected: () -> Unit,
    val disconnected: () -> Unit,
    val failed: (Throwable) -> Unit,
    var detached: Boolean = false,
)

private fun temperature(
    value: Float,
    timestamp: Long,
): VehicleReading = VehicleReading(OUTSIDE_TEMPERATURE, 0, value, 0, timestamp)
