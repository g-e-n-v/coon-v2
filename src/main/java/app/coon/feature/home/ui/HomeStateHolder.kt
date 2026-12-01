package app.coon.feature.home.ui

import app.coon.core.connectivity.data.datasource.system.ConnectivityDataSource
import app.coon.core.connectivity.domain.ConnectivityState
import app.coon.core.ui.EventQueue
import app.coon.core.ui.StateHolderCore
import app.coon.feature.home.data.datasource.system.ProjectionDataSource
import app.coon.feature.home.data.datasource.system.SystemThemeDataSource
import app.coon.feature.home.domain.ProjectionState
import app.coon.feature.home.domain.ProjectionStatus
import app.coon.feature.home.domain.ProjectionTarget
import app.coon.feature.home.domain.ThemeMode

sealed interface HomeUiState {
    val connectivity: ConnectivityState
    val projection: ProjectionState

    data class Loading(
        override val connectivity: ConnectivityState = ConnectivityState(),
        override val projection: ProjectionState = ProjectionState(),
    ) : HomeUiState

    data class Content(
        val themeMode: ThemeMode,
        override val connectivity: ConnectivityState = ConnectivityState(),
        override val projection: ProjectionState = ProjectionState(),
        val themeChanging: Boolean = false,
    ) : HomeUiState
}

@Suppress("TooManyFunctions")
class HomeStateHolder(
    private val source: SystemThemeDataSource,
    private val connectivity: ConnectivityDataSource? = null,
    private val projection: ProjectionDataSource? = null,
) : StateHolderCore<HomeUiState>(defaultState = { HomeUiState.Loading() }) {
    private val queue = EventQueue<HomeEvent>(canObserve = { !destroyed }, canEmit = { isActive })
    private var connections = ConnectivityState()
    private var projectionState = ProjectionState()

    override fun register(token: Int) {
        track(
            source.observe { theme ->
                if (isCurrent(token)) {
                    publish(
                        if (theme.mode == null) {
                            HomeUiState.Loading(connections, projectionState)
                        } else {
                            HomeUiState.Content(theme.mode, connections, projectionState, theme.changing)
                        },
                    )
                }
            },
        )
        val connectionCleanup =
            connectivity?.observe { value ->
                if (isCurrent(token)) {
                    connections = value
                    publish(
                        when (val current = state) {
                            is HomeUiState.Loading -> current.copy(connectivity = value)
                            is HomeUiState.Content -> current.copy(connectivity = value)
                        },
                    )
                }
            }
        if (connectionCleanup != null) track(connectionCleanup)
        val projectionCleanup =
            projection?.observe { value ->
                if (isCurrent(token)) {
                    projectionState = value
                    publish(
                        when (val current = state) {
                            is HomeUiState.Loading -> current.copy(projection = value)
                            is HomeUiState.Content -> current.copy(projection = value)
                        },
                    )
                }
            }
        if (projectionCleanup != null) track(projectionCleanup)
        queue.poke()
    }

    fun observeEvents(listener: () -> Unit) = queue.observeEvents(listener)

    fun nextEvent(): HomeEvent? = queue.next()

    fun acknowledgeEvent() = queue.acknowledge()

    fun drainEvents(onEvent: (HomeEvent) -> Unit) = queue.drain(onEvent)

    fun openWifi() = queue.enqueue(HomeEvent.OpenWifi)

    fun openBluetooth() = queue.enqueue(HomeEvent.OpenBluetooth)

    fun onProjectionTileClicked(target: ProjectionTarget) {
        if (!isActive) return
        val connected =
            when (target) {
                ProjectionTarget.ANDROID_AUTO -> projectionState.androidAuto
                ProjectionTarget.CARPLAY -> projectionState.carplay
            } == ProjectionStatus.CONNECTED
        queue.enqueue(if (connected) HomeEvent.OpenProjection(target) else HomeEvent.ProjectionNeedsCable)
    }

    fun refreshConnectivity() {
        if (isActive) connectivity?.refresh()
    }

    fun cycleTheme() {
        val current = state as? HomeUiState.Content ?: return
        if (isActive && !current.themeChanging) source.cycleMode()
    }

    override fun onStop() {
        queue.detach()
    }

    override fun onDestroy() {
        queue.clear()
    }
}

sealed interface HomeEvent {
    data object OpenWifi : HomeEvent

    data object OpenBluetooth : HomeEvent

    data class OpenProjection(
        val target: ProjectionTarget,
    ) : HomeEvent

    data object ProjectionNeedsCable : HomeEvent
}
