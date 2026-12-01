package app.coon.core.ui

import app.coon.app.startRendering
import app.coon.feature.home.data.datasource.system.SystemThemeDataSource
import app.coon.feature.home.data.datasource.system.SystemThemeState
import app.coon.feature.home.data.datasource.system.VehicleStatusDataSource
import app.coon.feature.home.domain.ThemeMode
import app.coon.feature.home.domain.VehicleStatus
import app.coon.feature.home.domain.VehicleStatusState
import app.coon.feature.home.ui.HomeStateHolder
import app.coon.feature.home.ui.HomeUiState
import app.coon.feature.home.ui.VehicleStatusStateHolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class SessionLifecycleTest {
    @Test
    fun synchronousPermissionStopDoesNotStartModesAfterStop() {
        var starts = 0
        lateinit var session: SessionLifecycle
        session =
            SessionLifecycle(
                listOf<Pair<() -> Unit, () -> Unit>>(
                    {
                        session.stop()
                    } to {},
                    {
                        starts += 1
                    } to {},
                ),
            )
        session.start()
        assertFalse(session.active)
        assertEquals(0, starts)
    }

    @Test
    fun reentrantStartRegistersEachSourceOnceAndDestroyPreventsRestart() {
        var homeStarts = 0
        var modeStarts = 0
        var stops = 0
        lateinit var session: SessionLifecycle
        session =
            SessionLifecycle(
                listOf<Pair<() -> Unit, () -> Unit>>(
                    {
                        homeStarts += 1
                        session.start()
                    } to {
                        stops += 1
                    },
                    {
                        modeStarts += 1
                    } to {
                        stops += 1
                    },
                ),
            )
        session.start()
        session.start()
        assertEquals(1, homeStarts)
        assertEquals(1, modeStarts)
        session.destroy()
        session.start()
        assertFalse(session.active)
        assertEquals(2, stops)
        assertEquals(1, homeStarts)
    }

    @Test
    fun registrationFailureReleasesBothSourcesAndAllowsRetry() {
        var fail = true
        var stops = 0
        val session =
            SessionLifecycle(
                listOf<Pair<() -> Unit, () -> Unit>>(
                    {} to {
                        stops += 1
                    },
                    {
                        if (fail) error("Registration failed")
                    } to {
                        stops += 1
                    },
                ),
            )
        assertThrows(IllegalStateException::class.java) { session.start() }
        assertFalse(session.active)
        assertEquals(2, stops)
        fail = false
        session.start()
        session.stop()
        assertEquals(4, stops)
    }

    @Test
    fun replacementStartsBeforeOldSessionStopsWithoutReleasingReplacementSources() {
        val first = Owner()
        val second = Owner()
        first.session.start()
        second.session.start()
        first.session.destroy()
        assertEquals(0, first.observers)
        assertEquals(2, second.observers)
        second.session.stop()
        second.session.start()
        assertEquals(2, second.observers)
        second.session.destroy()
        assertEquals(0, second.observers)
    }

    @Test
    fun sourceReplayPrecedesFirstRenderAcrossRailAndForegroundRestarts() {
        var resetOnAttach = false
        val vehicleState = VehicleStatusState(VehicleStatus(rangeKm = 562f, outsideTemperatureC = 30f))
        val home =
            HomeStateHolder(
                object : SystemThemeDataSource {
                    override fun observe(listener: (SystemThemeState) -> Unit): () -> Unit {
                        listener(SystemThemeState(ThemeMode.DARK))
                        if (resetOnAttach) listener(SystemThemeState(null))
                        return {}
                    }

                    override fun cycleMode() = Unit
                },
            )
        val vehicle =
            VehicleStatusStateHolder(
                object : VehicleStatusDataSource {
                    override fun observe(listener: (VehicleStatusState) -> Unit): () -> Unit {
                        listener(vehicleState)
                        if (resetOnAttach) listener(VehicleStatusState())
                        return {}
                    }
                },
            )
        val homeFrames = mutableListOf<HomeUiState>()
        val vehicleFrames = mutableListOf<VehicleStatusState>()
        val session =
            SessionLifecycle(
                listOf(
                    { home.startRendering { homeFrames += it } } to home::stop,
                    { vehicle.startRendering { vehicleFrames += it } } to vehicle::stop,
                ),
            )
        session.start()
        assertEquals(listOf(HomeUiState.Content(ThemeMode.DARK)), homeFrames)
        assertEquals(listOf(vehicleState), vehicleFrames)
        session.stop()
        homeFrames.clear()
        vehicleFrames.clear()
        session.start()
        assertEquals(listOf(HomeUiState.Content(ThemeMode.DARK)), homeFrames)
        assertEquals(listOf(vehicleState), vehicleFrames)
        session.stop()
        resetOnAttach = true
        homeFrames.clear()
        vehicleFrames.clear()
        session.start()
        assertEquals(listOf(HomeUiState.Loading()), homeFrames)
        assertEquals(listOf(VehicleStatusState()), vehicleFrames)
        session.destroy()
    }

    @Test
    fun holderRegistrationFailureRollsBackRenderingAndAllowsRetry() {
        var themeObservers = 0
        var vehicleObservers = 0
        var fail = true
        val home =
            HomeStateHolder(
                object : SystemThemeDataSource {
                    override fun observe(listener: (SystemThemeState) -> Unit): () -> Unit {
                        themeObservers++
                        listener(SystemThemeState(null))
                        return { themeObservers-- }
                    }

                    override fun cycleMode() = Unit
                },
            )
        val vehicle =
            VehicleStatusStateHolder(
                object : VehicleStatusDataSource {
                    override fun observe(listener: (VehicleStatusState) -> Unit): () -> Unit {
                        if (fail) error("Vehicle registration failed")
                        vehicleObservers++
                        listener(VehicleStatusState())
                        return { vehicleObservers-- }
                    }
                },
            )
        val session =
            SessionLifecycle(
                listOf(
                    { home.startRendering {} } to home::stop,
                    { vehicle.startRendering {} } to vehicle::stop,
                ),
            )
        assertThrows(IllegalStateException::class.java) { session.start() }
        assertFalse(session.active)
        assertEquals(0, themeObservers)
        assertEquals(0, vehicleObservers)
        fail = false
        session.start()
        assertEquals(1, themeObservers)
        assertEquals(1, vehicleObservers)
        session.destroy()
        assertEquals(0, themeObservers)
        assertEquals(0, vehicleObservers)
    }

    private class Owner {
        var observers = 0
        private var homeActive = false
        private var modesActive = false
        val session =
            SessionLifecycle(
                listOf<Pair<() -> Unit, () -> Unit>>(
                    {
                        check(!homeActive) { "Theme observer already active" }
                        homeActive = true
                        observers += 1
                    } to {
                        if (homeActive) observers--
                        homeActive = false
                    },
                    {
                        check(!modesActive) { "Driving modes observer already active" }
                        modesActive = true
                        observers += 1
                    } to {
                        if (modesActive) observers--
                        modesActive = false
                    },
                ),
            )
    }
}
