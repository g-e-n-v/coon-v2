package app.coon.feature.home.ui

import app.coon.feature.home.data.datasource.system.VehicleStatusDataSource
import app.coon.feature.home.domain.VehicleStatus
import app.coon.feature.home.domain.VehicleStatusState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class VehicleStatusStateHolderTest {
    @Test
    fun `stop detaches and keeps state restart reattaches destroy resets`() {
        val source = FakeSource()
        val holder = VehicleStatusStateHolder(source)
        var deliveries = 0
        holder.observeState { deliveries++ }
        holder.start()
        holder.start()
        assertEquals(1, source.observers.size)
        assertEquals(0, source.closes)
        source.emit(VehicleStatusState(VehicleStatus(rangeKm = 562f)))
        assertEquals(562f, holder.state.status.rangeKm)
        holder.stop()
        assertEquals(1, source.closes)
        assertEquals(562f, holder.state.status.rangeKm)
        val stoppedDeliveries = deliveries
        source.observers[0](VehicleStatusState(VehicleStatus(rangeKm = 999f)))
        assertEquals(stoppedDeliveries, deliveries)
        holder.start()
        assertEquals(2, source.observers.size)
        assertEquals(562f, holder.state.status.rangeKm)
        source.emit(VehicleStatusState(VehicleStatus(rangeKm = 999f)))
        assertEquals(999f, holder.state.status.rangeKm)
        holder.destroy()
        assertNull(holder.state.status.rangeKm)
        holder.start()
        assertEquals(2, source.observers.size)
        assertEquals(2, source.closes)
    }

    @Test
    fun synchronousPendingSnapshotReplacesRetainedStateBeforeUiAttaches() {
        val source = FakeSource()
        val holder = VehicleStatusStateHolder(source)
        holder.start()
        source.emit(VehicleStatusState(VehicleStatus(rangeKm = 562f, outsideTemperatureC = 30f)))
        holder.stop()
        source.state = VehicleStatusState()
        holder.start()
        val rendered = mutableListOf<VehicleStatusState>()
        holder.observeState { rendered += it }
        assertEquals(listOf(VehicleStatusState()), rendered)
        source.observers.first()(VehicleStatusState(VehicleStatus(rangeKm = 999f, outsideTemperatureC = 40f)))
        assertEquals(listOf(VehicleStatusState()), rendered)
        source.emit(VehicleStatusState(VehicleStatus(rangeKm = 500f)))
        assertEquals(500f, rendered.last().status.rangeKm)
        assertNull(rendered.last().status.outsideTemperatureC)
    }

    @Test
    fun pendingCycleClearsVehicleValuesAndErrorsWhileAttached() {
        val source = FakeSource()
        val holder = VehicleStatusStateHolder(source)
        holder.start()
        val rendered = mutableListOf<VehicleStatusState>()
        holder.observeState { rendered += it }
        source.emit(
            VehicleStatusState(
                VehicleStatus(rangeKm = 562f, outsideTemperatureC = 30f),
                listOf("CarService disconnected"),
            ),
        )
        source.emit(VehicleStatusState())
        assertEquals(VehicleStatusState(), holder.state)
        assertEquals(VehicleStatusState(), rendered.last())
        holder.destroy()
    }

    @Test
    fun failedSynchronousReplayRollsBackAndCanRetry() {
        var fail = true
        var closes = 0
        val source =
            object : VehicleStatusDataSource {
                override fun observe(listener: (VehicleStatusState) -> Unit): () -> Unit {
                    if (fail) error("Vehicle registration failed")
                    listener(VehicleStatusState())
                    return { closes++ }
                }
            }
        val holder = VehicleStatusStateHolder(source)
        assertThrows(IllegalStateException::class.java) { holder.start() }
        fail = false
        holder.start()
        holder.stop()
        assertEquals(1, closes)
    }

    private class FakeSource : VehicleStatusDataSource {
        val observers = mutableListOf<(VehicleStatusState) -> Unit>()
        var closes = 0
        var state = VehicleStatusState()

        override fun observe(listener: (VehicleStatusState) -> Unit): () -> Unit {
            observers += listener
            listener(state)
            return { closes++ }
        }

        fun emit(value: VehicleStatusState) {
            state = value
            observers.last()(value)
        }
    }
}
