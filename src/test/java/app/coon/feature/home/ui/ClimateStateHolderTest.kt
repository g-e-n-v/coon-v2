package app.coon.feature.home.ui

import app.coon.feature.home.data.datasource.system.ClimateDataSource
import app.coon.feature.home.domain.ClimateControl
import app.coon.feature.home.domain.ClimateState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ClimateStateHolderTest {
    private class FakeSource : ClimateDataSource {
        val listeners = mutableListOf<(ClimateState) -> Unit>()
        var toggles = mutableListOf<String>()
        private var detachCalled = false

        override fun observe(listener: (ClimateState) -> Unit): () -> Unit {
            listeners += listener
            listener(ClimateState(face = ClimateControl(0)))
            return { detachCalled = true }
        }

        override fun toggleFace() {
            toggles += "face"
        }

        override fun toggleLeg() {
            toggles += "leg"
        }

        override fun cycleSeat(driver: Boolean) {
            toggles += if (driver) "driver" else "passenger"
        }
    }

    @Test
    fun `renders state pushed by datasource`() {
        val source = FakeSource()
        val holder = ClimateStateHolder(source)
        holder.start()
        val rendered = mutableListOf<ClimateState>()
        val sink: (ClimateState) -> Unit = { rendered += it }
        holder.observeState(sink)
        assertEquals(ClimateState(face = ClimateControl(0)), rendered.single())
        source.listeners.forEach { it(ClimateState(face = ClimateControl(1))) }
        assertEquals(ClimateState(face = ClimateControl(1)), rendered.last())
        holder.stop()
    }

    @Test
    fun `listener removal stops updates`() {
        val source = FakeSource()
        val holder = ClimateStateHolder(source)
        holder.start()
        val rendered = mutableListOf<ClimateState>()
        val sink: (ClimateState) -> Unit = { rendered += it }
        val detach = holder.observeState(sink)
        detach()
        source.listeners.forEach { it(ClimateState(face = ClimateControl(1))) }
        assertEquals(1, rendered.size)
        holder.stop()
    }

    @Test
    fun `actions forward while active and stop forwarding after stop`() {
        val source = FakeSource()
        val holder = ClimateStateHolder(source)
        holder.start()
        holder.toggleFace()
        holder.toggleLeg()
        holder.cycleSeat(true)
        holder.cycleSeat(false)
        assertEquals(listOf("face", "leg", "driver", "passenger"), source.toggles)
        holder.stop()
        holder.toggleFace()
        assertEquals(4, source.toggles.size)
    }

    @Test
    fun `destroy resets state to default`() {
        val source = FakeSource()
        val holder = ClimateStateHolder(source)
        holder.start()
        holder.stop()
        holder.destroy()
        assertEquals(ClimateState(), holder.state)
    }

    @Test
    fun `late publish after stop does not crash and clears listeners`() {
        val source = FakeSource()
        val holder = ClimateStateHolder(source)
        holder.start()
        val rendered = mutableListOf<ClimateState>()
        val sink: (ClimateState) -> Unit = { rendered += it }
        holder.observeState(sink)
        holder.stop()
        source.listeners.forEach { it(ClimateState(face = ClimateControl(1))) }
        assertFalse(rendered.size > 1)
    }
}
