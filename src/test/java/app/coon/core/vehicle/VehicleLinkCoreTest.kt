package app.coon.core.vehicle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleLinkCoreTest {
    private val gateway = FakeGateway()
    private val tasks = mutableListOf<Task>()
    private var now = 0L
    private val posted = mutableListOf<() -> Unit>()

    private val link =
        VehicleLinkCore(
            gateway,
            schedule = { delay, action ->
                val task = Task(now + delay, tasks.size, action)
                tasks += task
                { tasks.remove(task) }
            },
            diagnostic = { },
        )

    private fun drainPosted() {
        val pending = posted.toList()
        posted.clear()
        pending.forEach { it() }
    }

    private fun advance(millis: Long) {
        val end = now + millis
        while (tasks.isNotEmpty() && tasks.first().at <= end) {
            val task = tasks.removeAt(0)
            now = task.at
            task.action()
        }
        now = end
    }

    private fun spec(
        id: Int,
        vararg areas: Int,
    ) = VehiclePropertySpec(id, areas.toList(), "")

    @Test
    fun reconnectExhaustionRetainsLatestPlatformFailureAsCause() {
        val failures = mutableListOf<Throwable>()
        gateway.connectFailure = SecurityException("first setup")
        link.observe(listOf(spec(1, 0)), {}, { _, _ -> }, {}, {}, failures::add)
        val last = IllegalArgumentException("latest setup")
        gateway.connectFailure = last
        repeat(3) { advance(1_000) }
        assertEquals(1, failures.size)
        assertSame(last, failures.single().cause)
    }

    @Test
    fun `connect timeout retries three times then fails setup`() {
        val failures = mutableListOf<Throwable>()
        link.observe(listOf(spec(1, 0)), {}, { _, _ -> }, {}, {}, failures::add)
        assertEquals(1, gateway.connects)
        repeat(3) {
            advance(5_000)
            advance(1_000)
        }
        assertEquals(4, gateway.connects)
        advance(5_000)
        assertEquals(4, gateway.connects)
        assertEquals(1, failures.size)
        assertTrue(failures.single().message!!.contains("reconnect limit"))
    }

    @Test
    fun `ready registers union and bursts readings to the right observer`() {
        val readingsA = mutableListOf<VehicleReading>()
        val readingsB = mutableListOf<VehicleReading>()
        link.observe(listOf(spec(10, 0)), readingsA::add, { _, _ -> }, {}, {}, {})
        gateway.ready()
        drainPosted()
        assertTrue(readingsA.isEmpty())
        gateway.burst(VehicleReading(10, 0, 25f, 0, 1))
        drainPosted()
        assertEquals(1, readingsA.size)
        link.observe(listOf(spec(20, 0)), readingsB::add, { _, _ -> }, {}, {}, {})
        drainPosted()
        gateway.burst(VehicleReading(10, 0, 26f, 0, 2))
        gateway.burst(VehicleReading(20, 0, 3, 0, 3))
        drainPosted()
        assertEquals(26f, readingsA.last().value)
        assertEquals(3, readingsB.single().value)
    }

    @Test
    fun `error routes to observers watching that property`() {
        val errorsA = mutableListOf<Pair<Int, Int>>()
        val errorsB = mutableListOf<Pair<Int, Int>>()
        link.observe(listOf(spec(10, 0)), {}, { id, area -> errorsA.add(id to area) }, {}, {}, {})
        gateway.ready()
        link.observe(listOf(spec(20, 0)), {}, { id, area -> errorsB.add(id to area) }, {}, {}, {})
        gateway.fail(20, 0)
        gateway.fail(99, 0)
        drainPosted()
        assertTrue(errorsA.isEmpty())
        assertEquals(listOf(20 to 0), errorsB)
    }

    @Test
    fun `detach shrinks union and zero observers idles the connection`() {
        val detach = link.observe(listOf(spec(10, 0)), {}, { _, _ -> }, {}, {}, {})
        gateway.ready()
        val detachB = link.observe(listOf(spec(20, 0)), {}, { _, _ -> }, {}, {}, {})
        assertEquals(2, gateway.registrations)
        detach()
        assertEquals(3, gateway.registrations)
        detachB()
        assertEquals(3, gateway.registrations)
        assertEquals(0, gateway.disconnects)
        val readings = mutableListOf<VehicleReading>()
        link.observe(listOf(spec(10, 0)), readings::add, { _, _ -> }, {}, {}, {})
        gateway.burst(VehicleReading(10, 0, 1f, 0, 1))
        drainPosted()
        assertEquals(1, readings.size)
    }

    @Test
    fun `re-observe after last detach reuses the live connection instead of rebinding`() {
        val detach = link.observe(listOf(spec(10, 0)), {}, { _, _ -> }, {}, {}, {})
        gateway.ready()
        detach()
        assertEquals(0, gateway.disconnects)
        link.observe(listOf(spec(10, 0)), {}, { _, _ -> }, {}, {}, {})
        assertEquals(1, gateway.connects)
        assertEquals(0, gateway.disconnects)
    }

    @Test
    fun `release rejects everything and closes the gateway`() {
        link.observe(listOf(spec(10, 0)), {}, { _, _ -> }, {}, {}, {})
        gateway.ready()
        link.release()
        assertEquals(1, gateway.disconnects)
        assertTrue(gateway.released)
        org.junit.Assert.assertThrows(IllegalStateException::class.java) {
            link.observe(listOf(spec(10, 0)), {}, { _, _ -> }, {}, {}, {})
        }
        org.junit.Assert.assertThrows(IllegalStateException::class.java) { link.readInt(10, 0) }
    }

    private class Task(
        val at: Long,
        val order: Int,
        val action: () -> Unit,
    )

    private class FakeGateway : CarGateway {
        var connects = 0
        var registrations = 0
        var disconnects = 0
        var released = false
        var connectFailure: Throwable? = null
        private var live = false
        private var ready: (() -> Unit)? = null
        private var onChange: ((VehicleReading) -> Unit)? = null
        private var onError: ((Int, Int) -> Unit)? = null

        override fun connect(
            onReady: () -> Unit,
            onDisconnected: () -> Unit,
            onFailed: (Throwable) -> Unit,
        ) {
            if (live) {
                ready = onReady
                onReady()
                return
            }
            connects++
            ready = onReady
            connectFailure?.let(onFailed)
        }

        fun ready() {
            live = true
            checkNotNull(ready).invoke()
        }

        fun burst(reading: VehicleReading) = checkNotNull(onChange).invoke(reading)

        fun fail(
            propertyId: Int,
            areaId: Int,
        ) = checkNotNull(onError).invoke(propertyId, areaId)

        override fun register(
            specs: List<VehiclePropertySpec>,
            onChange: (VehicleReading) -> Unit,
            onError: (propertyId: Int, areaId: Int) -> Unit,
            onFailure: (propertyId: Int, areaId: Int, cause: Throwable) -> Unit,
        ) {
            registrations++
            this.onChange = onChange
            this.onError = onError
        }

        override fun unregisterAll() {
            onChange = null
            onError = null
        }

        override fun readInt(
            id: Int,
            area: Int,
        ): Int? = null

        override fun writeInt(
            id: Int,
            area: Int,
            value: Int,
        ) = Unit

        override fun disconnect() {
            disconnects++
            live = false
            ready = null
            released = true
        }
    }
}
