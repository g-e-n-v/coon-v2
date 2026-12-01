package app.coon.feature.home.data.datasource.system

import app.coon.core.vehicle.VehicleLink
import app.coon.core.vehicle.VehiclePropertySpec
import app.coon.core.vehicle.VehicleReading
import app.coon.feature.home.domain.ClimateState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClimateControllerTest {
    private class TestLink : VehicleLink {
        val writes = mutableListOf<Triple<Int, Int, Int>>()
        val reads = mutableListOf<Pair<Int, Int>>()
        var confirmWrites = true
        var readValue: Int? = null
        private var timestamp = 1_000L
        private var onReading: ((VehicleReading) -> Unit)? = null
        private var onDisconnected: (() -> Unit)? = null

        override fun observe(
            specs: List<VehiclePropertySpec>,
            onReading: (VehicleReading) -> Unit,
            onPropertyError: (Int, Int) -> Unit,
            onConnected: () -> Unit,
            onDisconnected: () -> Unit,
            onSetupFailed: (Throwable) -> Unit,
        ): () -> Unit {
            this.onReading = onReading
            this.onDisconnected = onDisconnected
            return {}
        }

        fun reading(
            id: Int,
            area: Int,
            value: Int,
        ) {
            onReading?.invoke(VehicleReading(id, area, value, 0, timestamp++))
        }

        fun disconnected() = onDisconnected?.invoke()

        override fun readInt(
            id: Int,
            area: Int,
        ): Int? {
            reads += id to area
            return readValue
        }

        override fun writeInt(
            id: Int,
            area: Int,
            value: Int,
        ) {
            writes += Triple(id, area, value)
            if (confirmWrites) reading(id, area, value)
        }

        override fun release() = Unit
    }

    private class Harness {
        val link = TestLink()
        val states = mutableListOf<ClimateState>()
        val timers = mutableListOf<() -> Unit>()
        private val queued = mutableListOf<() -> Unit>()
        val controller =
            ClimateController(
                link = link,
                dispatch = { queued += it },
                schedule = { _, action ->
                    timers += action
                    { }
                },
                diagnostic = {},
                publish = states::add,
            )

        fun flush() {
            while (queued.isNotEmpty()) {
                queued.removeAt(0).invoke()
            }
        }
    }

    private fun state(harness: Harness): ClimateState = harness.states.last()

    @Test
    fun `start publishes unavailable controls until readings arrive`() {
        val harness = Harness()
        harness.controller.start()
        assertNull(state(harness).face.level)
        assertNull(state(harness).seatDriver.level)
        assertTrue(harness.states.all { it.connected })
    }

    @Test
    fun `readings map direction bits and seat areas`() {
        val harness = Harness()
        harness.controller.start()
        harness.link.reading(ClimateProperties.FAN_DIRECTION_ID, ClimateProperties.AREA_DIRECTION, 3)
        harness.link.reading(ClimateProperties.SEAT_VENTILATION_ID, ClimateProperties.AREA_SEAT_DRIVER, 1)
        val current = state(harness)
        assertEquals(1, current.face.level)
        assertEquals(1, current.leg.level)
        assertEquals(1, current.seatDriver.level)
        assertNull(current.seatPassenger.level)
    }

    @Test
    fun `toggleFace writes direction and confirms from callback`() {
        val harness = Harness()
        harness.controller.start()
        harness.link.reading(ClimateProperties.FAN_DIRECTION_ID, ClimateProperties.AREA_DIRECTION, 2)
        harness.controller.toggleFace()
        assertTrue(state(harness).face.pending || state(harness).leg.pending)
        harness.flush()
        assertEquals(listOf(Triple(ClimateProperties.FAN_DIRECTION_ID, ClimateProperties.AREA_DIRECTION, 3)), harness.link.writes)
        harness.link.reading(ClimateProperties.FAN_DIRECTION_ID, ClimateProperties.AREA_DIRECTION, 3)
        val confirmed = state(harness)
        assertEquals(1, confirmed.face.level)
        assertFalse(confirmed.face.pending)
        assertFalse(confirmed.leg.pending)
    }

    @Test
    fun `toggling the only active wind bit is refused without a write`() {
        val harness = Harness()
        harness.controller.start()
        harness.link.reading(ClimateProperties.FAN_DIRECTION_ID, ClimateProperties.AREA_DIRECTION, 1)
        harness.controller.toggleFace()
        assertTrue(harness.link.writes.isEmpty())
    }

    @Test
    fun `unknown direction locks toggle until a reading arrives`() {
        val harness = Harness()
        harness.controller.start()
        harness.controller.toggleFace()
        assertTrue(harness.link.writes.isEmpty())
        harness.link.reading(ClimateProperties.FAN_DIRECTION_ID, ClimateProperties.AREA_DIRECTION, 1)
        harness.controller.toggleFace()
        assertTrue(harness.link.writes.isEmpty())
    }

    @Test
    fun `repeated taps while pending are ignored`() {
        val harness = Harness()
        harness.controller.start()
        harness.link.reading(ClimateProperties.SEAT_VENTILATION_ID, ClimateProperties.AREA_SEAT_DRIVER, 0)
        harness.controller.cycleSeat(true)
        assertTrue(state(harness).seatDriver.pending)
        harness.controller.cycleSeat(true)
        harness.flush()
        assertEquals(1, harness.link.writes.size)
    }

    @Test
    fun `seat cycle writes OEM order per area`() {
        val harness = Harness()
        harness.controller.start()
        harness.link.reading(ClimateProperties.SEAT_VENTILATION_ID, ClimateProperties.AREA_SEAT_DRIVER, 1)
        harness.link.reading(ClimateProperties.SEAT_VENTILATION_ID, ClimateProperties.AREA_SEAT_PASSENGER, 3)
        harness.controller.cycleSeat(true)
        harness.flush()
        assertEquals(
            Triple(ClimateProperties.SEAT_VENTILATION_ID, ClimateProperties.AREA_SEAT_DRIVER, 0),
            harness.link.writes.last(),
        )
        harness.controller.cycleSeat(false)
        harness.flush()
        assertEquals(
            Triple(ClimateProperties.SEAT_VENTILATION_ID, ClimateProperties.AREA_SEAT_PASSENGER, 2),
            harness.link.writes.last(),
        )
    }

    @Test
    fun `settle timeout re-reads once and clears pending`() {
        val harness = Harness()
        harness.controller.start()
        harness.link.confirmWrites = false
        harness.link.readValue = 2
        harness.link.reading(ClimateProperties.SEAT_VENTILATION_ID, ClimateProperties.AREA_SEAT_DRIVER, 0)
        harness.controller.cycleSeat(true)
        assertTrue(state(harness).seatDriver.pending)
        harness.flush()
        harness.timers.removeAt(0).invoke()
        assertEquals(listOf(ClimateProperties.SEAT_VENTILATION_ID to ClimateProperties.AREA_SEAT_DRIVER), harness.link.reads)
        assertEquals(2, state(harness).seatDriver.level)
        assertFalse(state(harness).seatDriver.pending)
    }

    @Test
    fun `settle timeout without confirmation keeps last known value and clears pending`() {
        val harness = Harness()
        harness.controller.start()
        harness.link.confirmWrites = false
        harness.link.readValue = null
        harness.link.reading(ClimateProperties.SEAT_VENTILATION_ID, ClimateProperties.AREA_SEAT_DRIVER, 3)
        harness.controller.cycleSeat(true)
        harness.flush()
        harness.timers.removeAt(0).invoke()
        val current = state(harness)
        assertEquals(3, current.seatDriver.level)
        assertFalse(current.seatDriver.pending)
    }

    @Test
    fun `stale writes after disconnect do not publish ghost state`() {
        val harness = Harness()
        harness.controller.start()
        harness.link.reading(ClimateProperties.SEAT_VENTILATION_ID, ClimateProperties.AREA_SEAT_DRIVER, 0)
        harness.controller.cycleSeat(true)
        assertTrue(state(harness).seatDriver.pending)
        harness.link.disconnected()
        val current = state(harness)
        assertFalse(current.connected)
        assertNull(current.seatDriver.level)
        assertFalse(current.seatDriver.pending)
        harness.flush()
        harness.timers.forEach { it.invoke() }
        assertTrue(harness.states.last().let { !it.connected && it.seatDriver.level == null })
    }

    @Test
    fun `ignored property readings do not touch state`() {
        val harness = Harness()
        harness.controller.start()
        harness.link.reading(999, 0, 1)
        harness.link.reading(ClimateProperties.FAN_DIRECTION_ID, 999, 1)
        assertNull(state(harness).face.level)
    }
}
