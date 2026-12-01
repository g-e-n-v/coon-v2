package app.coon.feature.home.ui

import app.coon.core.connectivity.data.datasource.system.ConnectivityDataSource
import app.coon.core.connectivity.domain.ConnectionStatus
import app.coon.core.connectivity.domain.ConnectivityState
import app.coon.core.connectivity.domain.bluetoothState
import app.coon.core.connectivity.domain.wifiState
import app.coon.feature.home.data.datasource.system.ProjectionDataSource
import app.coon.feature.home.data.datasource.system.SystemThemeDataSource
import app.coon.feature.home.data.datasource.system.SystemThemeState
import app.coon.feature.home.domain.ProjectionState
import app.coon.feature.home.domain.ProjectionStatus
import app.coon.feature.home.domain.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeConnectivityTest {
    @Test
    fun connectivityPublishesBeforeDelayedThemeAndSurvivesThemeArrival() {
        var theme: ((SystemThemeState) -> Unit)? = null
        val source = FakeConnectivity()
        val holder =
            HomeStateHolder(
                object : SystemThemeDataSource {
                    override fun observe(listener: (SystemThemeState) -> Unit): () -> Unit {
                        theme = listener
                        return {}
                    }

                    override fun cycleMode() = Unit
                },
                source,
            )
        val observed = mutableListOf<HomeUiState>()
        holder.observeState { observed += it }
        holder.start()
        val connected = ConnectivityState(wifiState(true, true, "ssid", 0x04030201))
        source.listeners.last()(connected)
        assertEquals(HomeUiState.Loading(connected), observed.last())
        assertEquals(connected, holder.state.connectivity)
        checkNotNull(theme)(SystemThemeState(ThemeMode.DARK))
        assertEquals(HomeUiState.Content(ThemeMode.DARK, connected), observed.last())
        holder.destroy()
    }

    @Test
    fun unconfirmedThemeRetainsConnectivityAndProjectionAndAcceptsTheirUpdates() {
        var theme: ((SystemThemeState) -> Unit)? = null
        var projection: ((ProjectionState) -> Unit)? = null
        val source = FakeConnectivity()
        val holder =
            HomeStateHolder(
                object : SystemThemeDataSource {
                    override fun observe(listener: (SystemThemeState) -> Unit): () -> Unit {
                        theme = listener
                        listener(SystemThemeState(ThemeMode.DARK))
                        return {}
                    }

                    override fun cycleMode() = Unit
                },
                source,
                object : ProjectionDataSource {
                    override fun observe(listener: (ProjectionState) -> Unit): () -> Unit {
                        projection = listener
                        listener(ProjectionState())
                        return {}
                    }

                    override fun refresh() = Unit
                },
            )
        holder.start()
        val connected = ConnectivityState(wifiState(true, true, "Coolray", 0x04030201))
        val projected = ProjectionState(ProjectionStatus.CONNECTED)
        source.listeners.last()(connected)
        checkNotNull(projection)(projected)
        checkNotNull(theme)(SystemThemeState(null))
        assertEquals(HomeUiState.Loading(connected, projected), holder.state)
        source.listeners.last()(ConnectivityState())
        checkNotNull(projection)(ProjectionState())
        assertEquals(HomeUiState.Loading(), holder.state)
        checkNotNull(theme)(SystemThemeState(ThemeMode.AUTO))
        assertEquals(HomeUiState.Content(ThemeMode.AUTO), holder.state)
        holder.destroy()
    }

    @Test
    fun wifiMappingCoversRadioConnectionNameAndIp() {
        assertEquals(ConnectionStatus.UNKNOWN, ConnectivityState().wifi.status)
        assertEquals(ConnectionStatus.UNKNOWN, ConnectivityState().bluetooth.status)
        assertEquals(ConnectionStatus.OFF, wifiState(false, true, "name", -1).status)
        assertEquals(ConnectionStatus.DISCONNECTED, wifiState(true, false, "name", -1).status)
        val state = wifiState(true, true, "\"Coolray\"", 0x04030201)
        assertEquals("Coolray", state.name)
        assertEquals("1.2.3.4", state.ipv4)
        assertEquals("255.255.255.255", wifiState(true, true, null, -1).ipv4)
        for (name in listOf(null, "", "\"\"", "<unknown ssid>", "\"<unknown ssid>\"")) {
            val partial = wifiState(true, true, name, 0)
            assertEquals(ConnectionStatus.CONNECTED, partial.status)
            assertNull(partial.name)
            assertNull(partial.ipv4)
        }
        assertEquals("1.2.3.4", wifiState(true, true, null, 0x04030201).ipv4)
    }

    @Test
    fun bluetoothMappingCountsAnyConnectionWithoutNameOrSubtitle() {
        assertEquals(ConnectionStatus.OFF, bluetoothState(false, true, "phone").status)
        assertEquals(ConnectionStatus.DISCONNECTED, bluetoothState(true, false, "phone").status)
        assertEquals(ConnectionStatus.CONNECTED, bluetoothState(true, true, null).status)
        assertNull(bluetoothState(true, true, " ").name)
        assertEquals("phone", bluetoothState(true, true, "phone").name)
        assertNull(bluetoothState(true, true, "phone").ipv4)
    }

    @Test
    fun foregroundReadsChangesDeduplicatesAndRejectsStaleCallbacks() {
        val source = FakeConnectivity()
        val holder = holder(source)
        val states = mutableListOf<HomeUiState>()
        holder.observeState { states += it }
        holder.start()
        holder.start()
        assertEquals(1, source.registrations)
        val connected = ConnectivityState(wifiState(true, true, null, 0x04030201))
        source.listeners.last()(connected)
        val count = states.size
        source.listeners.last()(connected)
        assertEquals(count, states.size)
        assertEquals(connected, (holder.state as HomeUiState.Content).connectivity)
        holder.refreshConnectivity()
        assertEquals(1, source.refreshes)
        val stale = source.listeners.last()
        holder.stop()
        holder.stop()
        holder.refreshConnectivity()
        assertEquals(1, source.cleanups)
        assertEquals(1, source.refreshes)
        holder.start()
        stale(connected)
        assertEquals(ConnectivityState(), (holder.state as HomeUiState.Content).connectivity)
        holder.destroy()
        holder.destroy()
        source.listeners.last()(connected)
        holder.start()
        assertEquals(HomeUiState.Loading(), holder.state)
        assertEquals(2, source.registrations)
        assertEquals(2, source.cleanups)
    }

    @Test
    fun eventsAreOrderedAcknowledged() {
        val holder = holder(FakeConnectivity())
        holder.openWifi()
        assertNull(holder.nextEvent())
        holder.start()
        holder.openWifi()
        holder.openBluetooth()
        holder.stop()
        assertNull(holder.nextEvent())
        holder.start()
        assertEquals(HomeEvent.OpenWifi, holder.nextEvent())
        holder.acknowledgeEvent()
        assertEquals(HomeEvent.OpenBluetooth, holder.nextEvent())
        holder.acknowledgeEvent()
        holder.stop()
        holder.start()
        assertNull(holder.nextEvent())
        holder.destroy()
        holder.openBluetooth()
        assertNull(holder.nextEvent())
    }

    @Test
    fun stopDuringConnectivityPublicationReleasesObserver() {
        val source = FakeConnectivity()
        val holder = holder(source)
        holder.observeState {
            if ((it as? HomeUiState.Content)?.connectivity?.wifi?.status == ConnectionStatus.CONNECTED) holder.stop()
        }
        source.value = ConnectivityState(wifiState(true, true, "ssid", 0))
        holder.start()
        assertEquals(1, source.cleanups)
        assertEquals(
            HomeUiState.Content(ThemeMode.AUTO, ConnectivityState(wifiState(true, true, "ssid", 0))),
            holder.state,
        )
    }

    private fun holder(source: ConnectivityDataSource) =
        HomeStateHolder(
            object : SystemThemeDataSource {
                override fun observe(listener: (SystemThemeState) -> Unit): () -> Unit {
                    listener(SystemThemeState(ThemeMode.AUTO))
                    return {}
                }

                override fun cycleMode() = Unit
            },
            source,
        )
}

private class FakeConnectivity : ConnectivityDataSource {
    var registrations = 0
    var cleanups = 0
    var refreshes = 0
    var value = ConnectivityState()
    val listeners = mutableListOf<(ConnectivityState) -> Unit>()

    override fun observe(listener: (ConnectivityState) -> Unit): () -> Unit {
        registrations++
        listeners += listener
        listener(value)
        return { cleanups++ }
    }

    override fun refresh() {
        refreshes++
    }
}
