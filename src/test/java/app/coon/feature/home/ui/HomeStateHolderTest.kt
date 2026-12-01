package app.coon.feature.home.ui

import app.coon.core.connectivity.data.datasource.system.ConnectivityDataSource
import app.coon.core.connectivity.domain.ConnectivityState
import app.coon.feature.home.data.datasource.system.ProjectionDataSource
import app.coon.feature.home.data.datasource.system.SystemThemeDataSource
import app.coon.feature.home.data.datasource.system.SystemThemeState
import app.coon.feature.home.domain.ProjectionState
import app.coon.feature.home.domain.ProjectionStatus
import app.coon.feature.home.domain.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class HomeStateHolderTest {
    @Test
    fun connectivityAndProjectionUpdatesDoNotUnlockChangingTheme() {
        val source = FakeThemeSource()
        var connection: (ConnectivityState) -> Unit = {}
        var projection: (ProjectionState) -> Unit = {}
        val holder =
            HomeStateHolder(
                source,
                object : ConnectivityDataSource {
                    override fun observe(listener: (ConnectivityState) -> Unit): () -> Unit {
                        connection = listener
                        return {}
                    }

                    override fun refresh() = Unit
                },
                object : ProjectionDataSource {
                    override fun observe(listener: (ProjectionState) -> Unit): () -> Unit {
                        projection = listener
                        return {}
                    }

                    override fun refresh() = Unit
                },
            )
        holder.start()
        source.callbacks.last()(SystemThemeState(ThemeMode.LIGHT, true))
        connection(ConnectivityState())
        val connected = ProjectionState(androidAuto = ProjectionStatus.CONNECTED)
        projection(connected)
        holder.cycleTheme()
        assertEquals(HomeUiState.Content(ThemeMode.LIGHT, projection = connected, themeChanging = true), holder.state)
        assertEquals(0, source.cycles)
    }

    @Test
    fun changingStateKeepsConfirmedModeBlocksCycleAndSurvivesRailReattach() {
        val source = FakeThemeSource()
        val holder = HomeStateHolder(source)
        holder.start()
        source.callbacks.last()(SystemThemeState(ThemeMode.LIGHT, true))
        holder.cycleTheme()
        assertEquals(0, source.cycles)
        assertEquals(HomeUiState.Content(ThemeMode.LIGHT, themeChanging = true), holder.state)
        holder.stop()
        source.changing = true
        holder.start()
        holder.cycleTheme()
        assertEquals(0, source.cycles)
        assertEquals(HomeUiState.Content(ThemeMode.LIGHT, themeChanging = true), holder.state)
        source.callbacks.last()(SystemThemeState(ThemeMode.DARK))
        holder.cycleTheme()
        assertEquals(1, source.cycles)
    }

    @Test
    fun failedRegistrationCanBeRetriedWithoutLeavingHolderActive() {
        val source = FakeThemeSource()
        var fail = true
        val holder =
            HomeStateHolder(
                object : SystemThemeDataSource {
                    override fun observe(listener: (SystemThemeState) -> Unit): () -> Unit {
                        if (fail) error("Theme registration failed")
                        return source.observe(listener)
                    }

                    override fun cycleMode() = source.cycleMode()
                },
            )
        assertThrows(IllegalStateException::class.java) { holder.start() }
        fail = false
        holder.start()
        assertEquals(1, source.observers)
        assertEquals(HomeUiState.Content(ThemeMode.LIGHT), holder.state)
        holder.stop()
        assertEquals(0, source.observers)
    }

    @Test
    fun deliveredEventCanBeAcknowledgedAfterSynchronousStop() {
        val holder = HomeStateHolder(FakeThemeSource())
        val delivered = mutableListOf<HomeEvent>()
        holder.observeEvents {
            holder.nextEvent()?.let {
                delivered += it
                holder.stop()
                holder.acknowledgeEvent()
            }
        }
        holder.start()
        holder.start()
        holder.openWifi()
        holder.openBluetooth()
        assertEquals(listOf(HomeEvent.OpenWifi), delivered)
        assertEquals(null, holder.nextEvent())
    }

    @Test
    fun cycleBeforeStartDoesNotWrite() {
        val source = FakeThemeSource()
        val holder = HomeStateHolder(source)
        holder.cycleTheme()
        assertEquals(0, source.cycles)
        holder.start()
        holder.cycleTheme()
        assertEquals(1, source.cycles)
    }

    @Test
    fun cycleAfterStopDoesNotWriteButResumesInForeground() {
        val source = FakeThemeSource()
        val holder = HomeStateHolder(source)
        holder.start()
        holder.stop()
        holder.cycleTheme()
        assertEquals(0, source.cycles)
        holder.start()
        holder.cycleTheme()
        assertEquals(1, source.cycles)
        holder.destroy()
        holder.cycleTheme()
        assertEquals(1, source.cycles)
    }

    @Test
    fun unconfirmedModeBlocksCyclingUntilConfirmedAgain() {
        val source = FakeThemeSource().apply { mode = null }
        val holder = HomeStateHolder(source)
        holder.start()
        holder.cycleTheme()
        assertEquals(HomeUiState.Loading(), holder.state)
        assertEquals(0, source.cycles)
        source.callbacks.last()(SystemThemeState(ThemeMode.AUTO))
        holder.cycleTheme()
        assertEquals(1, source.cycles)
        source.callbacks.last()(SystemThemeState(null))
        holder.cycleTheme()
        assertEquals(HomeUiState.Loading(), holder.state)
        assertEquals(1, source.cycles)
        source.callbacks.last()(SystemThemeState(ThemeMode.DARK))
        holder.cycleTheme()
        assertEquals(HomeUiState.Content(ThemeMode.DARK), holder.state)
        assertEquals(2, source.cycles)
    }

    @Test
    fun newForegroundReplaysUnconfirmedModeBeforeFirstRender() {
        val source = FakeThemeSource()
        val holder = HomeStateHolder(source)
        holder.start()
        holder.stop()
        source.mode = null
        val rendered = mutableListOf<HomeUiState>()
        holder.start()
        holder.observeState { rendered += it }
        assertEquals(listOf(HomeUiState.Loading()), rendered)
        source.callbacks.first()(SystemThemeState(ThemeMode.DARK))
        assertEquals(listOf(HomeUiState.Loading()), rendered)
        source.callbacks.last()(SystemThemeState(ThemeMode.AUTO))
        assertEquals(listOf(HomeUiState.Loading(), HomeUiState.Content(ThemeMode.AUTO)), rendered)
    }

    @Test
    fun railReattachReplaysConfirmedModeWithoutLoadingFrame() {
        val holder = HomeStateHolder(FakeThemeSource().apply { mode = ThemeMode.AUTO })
        holder.start()
        holder.stop()
        val rendered = mutableListOf<HomeUiState>()
        holder.start()
        holder.observeState { rendered += it }
        assertEquals(listOf(HomeUiState.Content(ThemeMode.AUTO)), rendered)
    }

    @Test
    fun cycleNeverOptimisticallyChangesObservedMode() {
        val source = FakeThemeSource().apply { mode = ThemeMode.AUTO }
        val holder = HomeStateHolder(source)
        holder.start()
        holder.cycleTheme()
        assertEquals(1, source.cycles)
        assertEquals(HomeUiState.Content(ThemeMode.AUTO), holder.state)
        source.callbacks.last()(SystemThemeState(ThemeMode.LIGHT))
        assertEquals(HomeUiState.Content(ThemeMode.LIGHT), holder.state)
    }

    @Test
    fun externalChangesIncludeAutoAndSuppressDuplicateNotifications() {
        val source = FakeThemeSource()
        val holder = HomeStateHolder(source)
        val states = mutableListOf<HomeUiState>()
        holder.observeState { states += it }
        holder.start()
        for (mode in listOf(ThemeMode.AUTO, null, ThemeMode.DARK, ThemeMode.LIGHT)) {
            source.callbacks.last()(SystemThemeState(mode))
            source.callbacks.last()(SystemThemeState(mode))
        }
        assertEquals(
            listOf(
                HomeUiState.Loading(),
                HomeUiState.Content(ThemeMode.LIGHT),
                HomeUiState.Content(ThemeMode.AUTO),
                HomeUiState.Loading(),
                HomeUiState.Content(ThemeMode.DARK),
                HomeUiState.Content(ThemeMode.LIGHT),
            ),
            states,
        )
    }

    @Test
    fun stopDuringInitialReadStillReleasesRegistration() {
        val source = FakeThemeSource()
        val holder = HomeStateHolder(source)
        holder.observeState { if (it is HomeUiState.Content) holder.stop() }
        holder.start()
        assertEquals(0, source.observers)
        assertEquals(HomeUiState.Content(ThemeMode.LIGHT), holder.state)
    }

    @Test
    fun removedListenersDoNotReceiveUpdatesAndStopClearsUiOwnership() {
        val source = FakeThemeSource()
        val holder = HomeStateHolder(source)
        val states = mutableListOf<HomeUiState>()
        val remove = holder.observeState { states += it }
        remove()
        remove()
        holder.start()
        assertEquals(listOf(HomeUiState.Loading()), states)
        holder.observeState { states += it }
        holder.stop()
        holder.start()
        assertEquals(listOf(HomeUiState.Loading(), HomeUiState.Content(ThemeMode.LIGHT)), states)
    }

    @Test
    fun registrationFailurePropagatesInsteadOfBecomingUnavailable() {
        val failure = SecurityException("Theme permission missing")
        val source =
            object : SystemThemeDataSource {
                override fun observe(listener: (SystemThemeState) -> Unit): () -> Unit = throw failure

                override fun cycleMode() = Unit
            }
        val holder = HomeStateHolder(source)
        assertSame(failure, assertThrows(SecurityException::class.java) { holder.start() })
        assertEquals(HomeUiState.Loading(), holder.state)
        holder.destroy()
    }

    @Test
    fun cycleFailurePropagatesWithoutChangingObservedMode() {
        val failure = SecurityException("Theme permission missing")
        val source = FakeThemeSource().apply { onCycle = { throw failure } }
        val holder = HomeStateHolder(source)
        holder.start()
        assertSame(failure, assertThrows(SecurityException::class.java) { holder.cycleTheme() })
        assertEquals(HomeUiState.Content(ThemeMode.LIGHT), holder.state)
        assertEquals(1, source.cycles)
    }

    @Test
    fun observesOnlyWhileStartedAndReadsFreshOnRestart() {
        val source = FakeThemeSource()
        val holder = HomeStateHolder(source)
        val states = mutableListOf<HomeUiState>()
        holder.observeState { states += it }
        assertEquals(listOf(HomeUiState.Loading()), states)
        assertEquals(0, source.observers)
        holder.start()
        holder.start()
        assertEquals(1, source.observers)
        assertEquals(HomeUiState.Content(ThemeMode.LIGHT), holder.state)
        val stale = source.callbacks.last()
        holder.stop()
        assertEquals(0, source.observers)
        assertEquals(HomeUiState.Content(ThemeMode.LIGHT), holder.state)
        stale(SystemThemeState(ThemeMode.DARK))
        assertEquals(HomeUiState.Content(ThemeMode.LIGHT), holder.state)
        source.mode = ThemeMode.AUTO
        holder.observeState { states += it }
        holder.start()
        stale(SystemThemeState(ThemeMode.DARK))
        assertEquals(HomeUiState.Content(ThemeMode.AUTO), holder.state)
        holder.destroy()
        assertEquals(0, source.observers)
        source.callbacks.last()(SystemThemeState(ThemeMode.DARK))
        holder.start()
        assertEquals(0, source.observers)
    }
}

private class FakeThemeSource : SystemThemeDataSource {
    var mode: ThemeMode? = ThemeMode.LIGHT
    var changing = false
    var observers = 0
    val callbacks = mutableListOf<(SystemThemeState) -> Unit>()
    var cycles = 0
    var onCycle: () -> Unit = {}

    override fun observe(listener: (SystemThemeState) -> Unit): () -> Unit {
        observers++
        callbacks += listener
        listener(SystemThemeState(mode, changing))
        return { observers-- }
    }

    override fun cycleMode() {
        cycles++
        onCycle()
    }
}
