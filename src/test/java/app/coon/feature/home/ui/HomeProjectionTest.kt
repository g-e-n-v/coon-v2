package app.coon.feature.home.ui

import app.coon.feature.home.data.datasource.system.ProjectionDataSource
import app.coon.feature.home.data.datasource.system.SystemThemeDataSource
import app.coon.feature.home.data.datasource.system.SystemThemeState
import app.coon.feature.home.domain.ProjectionState
import app.coon.feature.home.domain.ProjectionStatus
import app.coon.feature.home.domain.ProjectionTarget
import app.coon.feature.home.domain.ThemeMode
import app.coon.feature.home.domain.projectionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeProjectionTest {
    @Test
    fun lateThemeEmissionKeepsProjectionState() {
        val theme = FakeTheme()
        val fake = FakeProjection()
        val holder = HomeStateHolder(theme, connectivity = null, projection = fake)
        holder.observeState {}
        holder.start()
        val connected = ProjectionState(ProjectionStatus.CONNECTED)
        fake.listeners.last()(connected)
        assertEquals(ProjectionStatus.CONNECTED, holder.state.projection.androidAuto)
        theme.listeners.forEach { it(SystemThemeState(ThemeMode.AUTO)) }
        assertEquals(ProjectionStatus.CONNECTED, holder.state.projection.androidAuto)
        assertEquals(ProjectionStatus.DISCONNECTED, holder.state.projection.carplay)
        holder.destroy()
    }

    @Test
    fun projectionPublishesIntoContentAndResetsOnRestart() {
        val fake = FakeProjection()
        val holder = holder(fake)
        val states = mutableListOf<HomeUiState>()
        holder.observeState { states += it }
        holder.start()
        assertEquals(HomeUiState.Content(ThemeMode.AUTO), states.last())
        val connected = ProjectionState(ProjectionStatus.CONNECTED)
        fake.listeners.last()(connected)
        assertEquals(HomeUiState.Content(ThemeMode.AUTO, projection = connected), states.last())
        assertEquals(connected, holder.state.projection)
        holder.stop()
        holder.start()
        assertEquals(HomeUiState.Content(ThemeMode.AUTO), holder.state)
        val stale = fake.listeners.first()
        stale(connected)
        assertEquals(HomeUiState.Content(ThemeMode.AUTO), holder.state)
        holder.destroy()
    }

    @Test
    fun clickRoutesToLaunchOrCableHintByConnectionState() {
        val fake = FakeProjection()
        val holder = holder(fake)
        holder.observeState {}
        holder.start()
        holder.onProjectionTileClicked(ProjectionTarget.ANDROID_AUTO)
        assertEquals(HomeEvent.ProjectionNeedsCable, holder.nextEvent())
        holder.acknowledgeEvent()
        fake.listeners.last()(ProjectionState(ProjectionStatus.CONNECTED))
        holder.onProjectionTileClicked(ProjectionTarget.ANDROID_AUTO)
        assertEquals(HomeEvent.OpenProjection(ProjectionTarget.ANDROID_AUTO), holder.nextEvent())
        holder.acknowledgeEvent()
        holder.onProjectionTileClicked(ProjectionTarget.CARPLAY)
        assertEquals(HomeEvent.ProjectionNeedsCable, holder.nextEvent())
        holder.acknowledgeEvent()
        holder.stop()
        holder.onProjectionTileClicked(ProjectionTarget.ANDROID_AUTO)
        assertNull(holder.nextEvent())
        holder.destroy()
    }

    @Test
    fun widgetNotificationMappingIsTotalTowardsDisconnected() {
        assertEquals(ProjectionStatus.CONNECTED, projectionStatus("connected"))
        assertEquals(ProjectionStatus.CONNECTED, projectionStatus(" Connected "))
        assertEquals(ProjectionStatus.DISCONNECTED, projectionStatus("disconnected"))
        assertEquals(ProjectionStatus.DISCONNECTED, projectionStatus(null))
        assertEquals(ProjectionStatus.DISCONNECTED, projectionStatus("garbage"))
        assertEquals(ProjectionStatus.DISCONNECTED, ProjectionState().androidAuto)
        assertEquals(ProjectionStatus.DISCONNECTED, ProjectionState().carplay)
    }

    private fun holder(source: ProjectionDataSource): HomeStateHolder {
        val theme =
            object : SystemThemeDataSource {
                override fun observe(listener: (SystemThemeState) -> Unit): () -> Unit {
                    listener(SystemThemeState(ThemeMode.AUTO))
                    return {}
                }

                override fun cycleMode() = Unit
            }
        return HomeStateHolder(theme, connectivity = null, projection = source)
    }
}

private class FakeProjection : ProjectionDataSource {
    val listeners = mutableListOf<(ProjectionState) -> Unit>()

    override fun observe(listener: (ProjectionState) -> Unit): () -> Unit {
        listeners += listener
        listener(ProjectionState())
        return {}
    }

    override fun refresh() = Unit
}

private class FakeTheme : SystemThemeDataSource {
    val listeners = mutableListOf<(SystemThemeState) -> Unit>()

    override fun observe(listener: (SystemThemeState) -> Unit): () -> Unit {
        listeners += listener
        listener(SystemThemeState(ThemeMode.AUTO))
        return {}
    }

    override fun cycleMode() = Unit
}
