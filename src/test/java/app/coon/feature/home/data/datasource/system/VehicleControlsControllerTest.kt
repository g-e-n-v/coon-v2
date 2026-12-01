package app.coon.feature.home.data.datasource.system

import app.coon.core.vehicle.VehicleLink
import app.coon.core.vehicle.VehiclePropertySpec
import app.coon.core.vehicle.VehicleReading
import app.coon.feature.home.domain.VehicleControlKey
import app.coon.feature.home.domain.VehicleControlsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleControlsControllerTest {
    private class TestLink : VehicleLink {
        val writes = mutableListOf<Triple<Int, Int, Int>>()
        val reads = mutableListOf<Pair<Int, Int>>()
        var confirmWrites = true
        var failWrites = false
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

        fun gatedReading(
            id: Int,
            area: Int,
            status: Int,
        ) {
            onReading?.invoke(VehicleReading(id, area, 0, status, timestamp++))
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
            if (failWrites) throw IllegalStateException("write rejected")
            if (confirmWrites) reading(id, area, value)
        }

        override fun release() = Unit
    }

    private class Harness {
        val link = TestLink()
        val states = mutableListOf<VehicleControlsState>()
        private val queued = mutableListOf<() -> Unit>()
        private val scheduled = linkedMapOf<Int, () -> Unit>()
        private var timerSeq = 0
        val controller =
            VehicleControlsController(
                link = link,
                dispatch = { queued += it },
                schedule = { _, action ->
                    val id = ++timerSeq
                    scheduled[id] = action
                    { scheduled.remove(id) }
                },
                diagnostic = {},
                publish = states::add,
            )

        val timerCount: Int get() = scheduled.size

        fun flush() {
            while (queued.isNotEmpty()) {
                queued.removeAt(0).invoke()
            }
        }

        fun fireTimers() {
            val actions = scheduled.values.toList()
            scheduled.clear()
            actions.forEach { it() }
        }
    }

    private fun state(harness: Harness): VehicleControlsState = harness.states.last()

    @Test
    fun `start publishes disabled controls until vehicle reports status`() {
        val harness = Harness()
        harness.controller.start()
        assertNull(state(harness).hillDescent.level)
        assertFalse(state(harness).hillDescent.enabled)
        assertTrue(harness.states.all { it.connected })
    }

    @Test
    fun `readings map per-key levels`() {
        val harness = Harness()
        harness.controller.start()
        val hill = VehicleControlsProperties.source(VehicleControlKey.HILL_DESCENT)
        val charge = VehicleControlsProperties.source(VehicleControlKey.WIRELESS_CHARGE)
        harness.link.reading(hill.first, hill.second, 1)
        harness.link.reading(charge.first, charge.second, 0)
        val current = state(harness)
        assertEquals(1, current.hillDescent.level)
        assertTrue(current.hillDescent.enabled)
        assertEquals(0, current.wirelessCharge.level)
        assertFalse(current.autoHold.enabled)
    }

    @Test
    fun `toggle writes flipped value and confirms from callback`() {
        val harness = Harness()
        harness.controller.start()
        val source = VehicleControlsProperties.source(VehicleControlKey.AUTO_HOLD)
        harness.link.reading(source.first, source.second, 0)
        harness.controller.toggle(VehicleControlKey.AUTO_HOLD)
        assertTrue(state(harness).autoHold.pending)
        harness.flush()
        assertEquals(listOf(Triple(source.first, source.second, 1)), harness.link.writes)
        harness.link.reading(source.first, source.second, 1)
        val confirmed = state(harness)
        assertEquals(1, confirmed.autoHold.level)
        assertFalse(confirmed.autoHold.pending)
    }

    @Test
    fun `sync echo confirmation does not arm settle timer`() {
        val harness = Harness()
        harness.controller.start()
        val source = VehicleControlsProperties.source(VehicleControlKey.AUTO_HOLD)
        harness.link.reading(source.first, source.second, 0)
        harness.controller.toggle(VehicleControlKey.AUTO_HOLD)
        harness.flush()
        assertFalse(state(harness).autoHold.pending)
        assertEquals(0, harness.timerCount)
        assertTrue(harness.link.reads.isEmpty())
    }

    @Test
    fun `toggle without any reading defaults from off and writes on optimistically`() {
        val harness = Harness()
        harness.controller.start()
        val source = VehicleControlsProperties.source(VehicleControlKey.ESC_OFF)
        harness.link.gatedReading(source.first, source.second, 1)
        harness.controller.toggle(VehicleControlKey.ESC_OFF)
        assertTrue(harness.link.writes.isEmpty())
        harness.link.reading(source.first, source.second, 0)
        harness.controller.toggle(VehicleControlKey.ESC_OFF)
        assertEquals(1, state(harness).escOff.level)
        harness.flush()
        assertEquals(listOf(Triple(source.first, source.second, 1)), harness.link.writes)
    }

    @Test
    fun `gated reading disables the control and blocks toggles`() {
        val harness = Harness()
        harness.controller.start()
        val source = VehicleControlsProperties.source(VehicleControlKey.AUTO_HOLD)
        harness.link.gatedReading(source.first, source.second, 1)
        val current = state(harness)
        assertFalse(current.autoHold.enabled)
        harness.controller.toggle(VehicleControlKey.AUTO_HOLD)
        assertTrue(harness.link.writes.isEmpty())
    }

    @Test
    fun `repeated taps while pending are ignored`() {
        val harness = Harness()
        harness.controller.start()
        val source = VehicleControlsProperties.source(VehicleControlKey.INTERIOR_LIGHT)
        harness.link.reading(source.first, source.second, 0)
        harness.controller.toggle(VehicleControlKey.INTERIOR_LIGHT)
        assertTrue(state(harness).interiorLight.pending)
        harness.controller.toggle(VehicleControlKey.INTERIOR_LIGHT)
        harness.flush()
        assertEquals(1, harness.link.writes.size)
    }

    @Test
    fun `stale echo while pending keeps tile pending until target confirmed`() {
        val harness = Harness()
        harness.controller.start()
        harness.link.confirmWrites = false
        val source = VehicleControlsProperties.source(VehicleControlKey.HILL_DESCENT)
        harness.link.reading(source.first, source.second, 0)
        harness.controller.toggle(VehicleControlKey.HILL_DESCENT)
        harness.flush()
        assertTrue(state(harness).hillDescent.pending)
        harness.link.reading(source.first, source.second, 0)
        assertTrue(state(harness).hillDescent.pending)
        assertEquals(1, state(harness).hillDescent.level)
        harness.link.reading(source.first, source.second, 1)
        assertFalse(state(harness).hillDescent.pending)
        assertEquals(1, state(harness).hillDescent.level)
    }

    @Test
    fun `confirmation echo cancels settle re-read`() {
        val harness = Harness()
        harness.controller.start()
        harness.link.confirmWrites = false
        val source = VehicleControlsProperties.source(VehicleControlKey.AUTO_HOLD)
        harness.link.reading(source.first, source.second, 0)
        harness.controller.toggle(VehicleControlKey.AUTO_HOLD)
        harness.flush()
        assertEquals(1, harness.timerCount)
        harness.link.reading(source.first, source.second, 1)
        assertFalse(state(harness).autoHold.pending)
        assertEquals(0, harness.timerCount)
        assertTrue(harness.link.reads.isEmpty())
    }

    @Test
    fun `failed write releases pending without arming settle`() {
        val harness = Harness()
        harness.controller.start()
        harness.link.failWrites = true
        val source = VehicleControlsProperties.source(VehicleControlKey.WIRELESS_CHARGE)
        harness.link.reading(source.first, source.second, 0)
        harness.link.reading(source.first, source.second, 1)
        harness.controller.toggle(VehicleControlKey.WIRELESS_CHARGE)
        assertTrue(state(harness).wirelessCharge.pending)
        harness.flush()
        assertFalse(state(harness).wirelessCharge.pending)
        assertEquals(1, state(harness).wirelessCharge.level)
        assertEquals(1, harness.link.writes.size)
        assertEquals(0, harness.timerCount)
        assertTrue(harness.link.reads.isEmpty())
    }

    @Test
    fun `settle timeout re-reads once and clears pending`() {
        val harness = Harness()
        harness.controller.start()
        harness.link.confirmWrites = false
        val source = VehicleControlsProperties.source(VehicleControlKey.WIRELESS_CHARGE)
        harness.link.readValue = 1
        harness.link.reading(source.first, source.second, 0)
        harness.controller.toggle(VehicleControlKey.WIRELESS_CHARGE)
        assertTrue(state(harness).wirelessCharge.pending)
        harness.flush()
        harness.fireTimers()
        assertEquals(listOf(source), harness.link.reads)
        assertEquals(1, state(harness).wirelessCharge.level)
        assertFalse(state(harness).wirelessCharge.pending)
    }

    @Test
    fun `disconnected resets values and marks unavailable`() {
        val harness = Harness()
        harness.controller.start()
        val source = VehicleControlsProperties.source(VehicleControlKey.HILL_DESCENT)
        harness.link.reading(source.first, source.second, 1)
        harness.link.disconnected()
        val reset = state(harness)
        assertFalse(reset.connected)
        assertNull(reset.hillDescent.level)
        assertFalse(reset.hillDescent.enabled)
    }

    @Test
    fun `close publishes unconnected state`() {
        val harness = Harness()
        harness.controller.start()
        val source = VehicleControlsProperties.source(VehicleControlKey.HILL_DESCENT)
        harness.link.reading(source.first, source.second, 1)
        harness.controller.close()
        assertNull(state(harness).hillDescent.level)
        assertFalse(state(harness).hillDescent.enabled)
    }
}
