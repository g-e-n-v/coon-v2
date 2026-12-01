package app.coon.core.vehicle

import app.coon.core.data.datasource.system.SessionRuntime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidCarGatewayTest {
    private class Registration : AndroidCarGateway.Registration {
        val ids = mutableListOf<Int>()
        var unregisters = 0
        var duringRegister: () -> Unit = {}
        var failure: Throwable? = null

        override fun register(id: Int) {
            ids += id
            duringRegister()
        }

        override fun unregister() {
            unregisters++
            failure?.let { throw it }
        }
    }

    private class Properties : AndroidCarGateway.Properties {
        val registrations = mutableListOf<Registration>()
        val reads = mutableListOf<Pair<Int, Int>>()
        val callbacks = mutableListOf<(VehicleReading) -> Unit>()
        var duringRegister: () -> Unit = {}

        override fun registration(
            onChange: (VehicleReading) -> Unit,
            onError: (Int, Int) -> Unit,
        ): AndroidCarGateway.Registration =
            Registration().also {
                it.duringRegister = { duringRegister() }
                registrations += it
                callbacks += onChange
            }

        override fun read(
            spec: VehiclePropertySpec,
            area: Int,
        ): VehicleReading {
            reads += spec.id to area
            return VehicleReading(spec.id, area, 7, 0, 1L)
        }

        override fun readInt(
            id: Int,
            area: Int,
        ): Int = 7

        override fun writeInt(
            id: Int,
            area: Int,
            value: Int,
        ) = Unit
    }

    private class Connection(
        val ready: () -> Unit,
        val gone: () -> Unit,
    ) : AndroidCarGateway.Connection {
        val properties = Properties()
        var connects = 0
        var disconnects = 0
        var duringConnect: () -> Unit = {}

        override fun connect() {
            connects++
            duringConnect()
        }

        override fun properties(): AndroidCarGateway.Properties = properties

        override fun disconnect() {
            disconnects++
        }
    }

    private class Harness {
        val workers = mutableListOf<() -> Unit>()
        val main = mutableListOf<() -> Unit>()
        val connections = mutableListOf<Connection>()
        val readings = mutableListOf<VehicleReading>()
        var ready = 0
        var gone = 0
        var failed = 0
        var shutdowns = 0
        var duringCreate: () -> Unit = {}
        val runtime =
            SessionRuntime(
                executeWorker = workers::add,
                postMain = main::add,
                drainMain = main::clear,
                scheduleDelayed = { _, _ -> {} },
                shutdownWorker = { shutdowns++ },
            )
        val gateway =
            AndroidCarGateway(
                createConnection = { onReady, onGone ->
                    Connection(onReady, onGone).also {
                        connections += it
                        duringCreate()
                    }
                },
                dispatch = runtime::dispatch,
                permissionGranted = { it != "denied" },
                diagnostic = {},
            )

        fun connect() {
            gateway.connect(onReady = { ready++ }, onDisconnected = { gone++ }, onFailed = { failed++ })
        }

        fun drainWorkers() {
            while (workers.isNotEmpty()) workers.removeAt(0)()
        }

        fun drainMain() {
            while (main.isNotEmpty()) main.removeAt(0)()
        }

        fun connected(): Connection {
            connect()
            drainWorkers()
            val connection = connections.last()
            connection.ready()
            drainWorkers()
            drainMain()
            return connection
        }

        fun register(specs: List<VehiclePropertySpec>) {
            gateway.register(specs, readings::add, { _, _ -> }, { _, _, _ -> })
        }
    }

    @Test
    fun writesBeforeReadyAndAfterDisconnectFailInsteadOfReportingSuccess() {
        val harness = Harness()
        assertThrows(IllegalStateException::class.java) { harness.gateway.writeInt(1, 0, 2) }
        assertNull(harness.gateway.readInt(1, 0))
        harness.connect()
        assertThrows(IllegalStateException::class.java) { harness.gateway.writeInt(1, 0, 2) }
        val connection = harness.connections.single()
        connection.ready()
        harness.drainWorkers()
        harness.gateway.writeInt(1, 0, 2)
        harness.gateway.disconnect()
        assertThrows(IllegalStateException::class.java) { harness.gateway.writeInt(1, 0, 2) }
        assertNull(harness.gateway.readInt(1, 0))
    }

    @Test
    fun disconnectDuringCreationClosesActualCarBeforeRuntimeCompletionAndIgnoresLateCallbacks() {
        val harness = Harness()
        var completed = false
        harness.duringCreate = {
            harness.gateway.disconnect()
            harness.runtime.close(finalize = {}, onClosed = {
                assertNull(it)
                assertEquals(1, harness.connections.single().disconnects)
                assertEquals(1, harness.shutdowns)
                completed = true
            })
        }
        harness.connect()
        harness.drainWorkers()
        val connection = harness.connections.single()
        assertEquals(0, connection.connects)
        assertEquals(1, connection.disconnects)
        connection.ready()
        connection.gone()
        harness.drainWorkers()
        assertFalse(completed)
        harness.drainMain()
        assertTrue(completed)
        assertEquals(0, harness.ready)
        assertEquals(0, harness.gone)
        assertEquals(0, harness.failed)
        harness.gateway.disconnect()
        assertEquals(1, connection.disconnects)
    }

    @Test
    fun disconnectDuringRegistrationUnregistersActualCallbackAndStopsFurtherGets() {
        val harness = Harness()
        val connection = harness.connected()
        var completed = false
        connection.properties.duringRegister = {
            harness.gateway.disconnect()
            harness.runtime.close(finalize = {}, onClosed = {
                assertNull(it)
                completed = true
            })
        }
        harness.register(listOf(spec(1, areas = listOf(0, 1)), spec(2)))
        harness.drainWorkers()
        val registration = connection.properties.registrations.single()
        assertEquals(listOf(1), registration.ids)
        assertEquals(1, registration.unregisters)
        assertEquals(1, connection.disconnects)
        assertEquals(emptyList<Pair<Int, Int>>(), connection.properties.reads)
        connection.properties.callbacks.single()(VehicleReading(1, 0, 9, 0, 2L))
        assertTrue(harness.readings.isEmpty())
        harness.drainMain()
        assertTrue(completed)
    }

    @Test
    fun disconnectedGatewayCannotRegisterOrDeliverQueuedCallbacks() {
        val harness = Harness()
        harness.connect()
        harness.connections.single().ready()
        harness.gateway.disconnect()
        harness.register(listOf(spec(1)))
        harness.drainWorkers()
        assertEquals(1, harness.connections.single().disconnects)
        assertTrue(
            harness.connections
                .single()
                .properties.registrations
                .isEmpty(),
        )
        assertEquals(0, harness.ready)
        assertEquals(0, harness.failed)
    }

    @Test
    fun replacingRegistrationUnregistersPreviousCallbackAndPreservesUnionAndGetBehavior() {
        val harness = Harness()
        val connection = harness.connected()
        harness.register(listOf(spec(1)))
        harness.drainWorkers()
        harness.register(
            listOf(
                spec(1, areas = listOf(0, 1)),
                spec(2, static = true),
                spec(3, observe = false),
                spec(4, permission = "denied"),
            ),
        )
        harness.drainWorkers()
        val properties = connection.properties
        assertEquals(1, properties.registrations.first().unregisters)
        assertEquals(listOf(1), properties.registrations.last().ids)
        assertEquals(listOf(1 to 0, 1 to 0, 1 to 1, 2 to 0, 3 to 0), properties.reads)
        val before = harness.readings.size
        properties.callbacks.first()(VehicleReading(1, 0, 9, 0, 2L))
        assertEquals(before, harness.readings.size)
        harness.gateway.unregisterAll()
        harness.gateway.disconnect()
        harness.drainWorkers()
        assertEquals(listOf(1, 1), properties.registrations.map { it.unregisters })
        assertEquals(1, connection.disconnects)
    }

    @Test
    fun reconnectRetiresOldConnectionWithoutAcceptingItsLateCallbacks() {
        val harness = Harness()
        val first = harness.connected()
        harness.register(listOf(spec(1)))
        harness.drainWorkers()
        first.gone()
        assertEquals(0, harness.gone)
        harness.drainWorkers()
        assertEquals(1, harness.gone)
        val second = harness.connected()
        assertEquals(1, first.disconnects)
        val firstRegistration = first.properties.registrations.single()
        assertEquals(1, firstRegistration.unregisters)
        assertEquals(1, second.connects)
        assertEquals(2, harness.ready)
        first.ready()
        first.gone()
        harness.drainWorkers()
        harness.drainMain()
        assertEquals(2, harness.ready)
        assertEquals(1, harness.gone)
        assertEquals(0, harness.failed)
    }

    @Test
    fun serviceCanReconnectBeforeRetryWithoutLeakingPreviousRegistration() {
        val harness = Harness()
        val connection = harness.connected()
        harness.register(listOf(spec(1)))
        harness.drainWorkers()
        connection.gone()
        connection.ready()
        harness.drainWorkers()
        harness.drainMain()
        assertEquals(2, harness.ready)
        assertEquals(1, harness.gone)
        assertEquals(1, harness.connections.size)
        harness.register(listOf(spec(1), spec(2)))
        harness.drainWorkers()
        val registrations = connection.properties.registrations
        assertEquals(1, registrations.first().unregisters)
        assertEquals(listOf(1, 2), registrations.last().ids)
        harness.gateway.disconnect()
        harness.drainWorkers()
        assertEquals(listOf(1, 1), registrations.map { it.unregisters })
        assertEquals(1, connection.disconnects)
    }

    @Test
    fun disconnectWhileCarConnectsDisposesItOnceAndIgnoresReadyAlreadyPosted() {
        val harness = Harness()
        harness.duringCreate = {
            harness.connections.last().duringConnect = {
                harness.gateway.disconnect()
                harness.runtime.close(finalize = {}, onClosed = { assertNull(it) })
            }
        }
        harness.connect()
        harness.drainWorkers()
        val connection = harness.connections.single()
        assertEquals(1, connection.connects)
        assertEquals(1, connection.disconnects)
        connection.ready()
        harness.drainMain()
        assertEquals(0, harness.ready)
    }

    @Test
    fun queuedReadyCannotPublishOrResurrectResourcesAfterDisconnect() {
        val harness = Harness()
        harness.connect()
        harness.drainWorkers()
        val connection = harness.connections.single()
        connection.ready()
        harness.gateway.disconnect()
        harness.drainWorkers()
        harness.drainMain()
        assertEquals(0, harness.ready)
        assertEquals(1, connection.disconnects)
        assertNull(harness.gateway.readInt(1, 0))
        val replacement = harness.connected()
        assertEquals(1, replacement.connects)
        assertEquals(1, harness.ready)
    }

    @Test
    fun unregisterQueuedDuringRegisterRemovesTheActualNewCallback() {
        val harness = Harness()
        val connection = harness.connected()
        connection.properties.duringRegister = { harness.gateway.unregisterAll() }
        harness.register(listOf(spec(1), spec(2)))
        harness.drainWorkers()
        val registration = connection.properties.registrations.single()
        assertEquals(listOf(1), registration.ids)
        assertEquals(1, registration.unregisters)
        assertTrue(connection.properties.reads.isEmpty())
        assertEquals(0, connection.disconnects)
    }

    @Test
    fun failedReplacementWhileConnectedRetainsRegistrationForTeardownAndFailsCompletion() {
        val harness = Harness()
        val connection = harness.connected()
        harness.register(listOf(spec(1)))
        harness.drainWorkers()
        val properties = connection.properties
        val failure = IllegalStateException("replacement unregister failed")
        val registration = properties.registrations.single()
        registration.failure = failure
        assertSame(failure, assertThrows(IllegalStateException::class.java) { harness.register(listOf(spec(2))) })
        harness.drainWorkers()
        assertEquals(1, properties.registrations.size)
        assertEquals(listOf(1 to 0), properties.reads)
        assertEquals(0, connection.disconnects)
        val readings = harness.readings.size
        properties.callbacks.single()(VehicleReading(1, 0, 9, 0, 2L))
        assertEquals(readings, harness.readings.size)
        registration.failure = null
        harness.gateway.disconnect()
        var completed = false
        harness.runtime.close(finalize = {}, onClosed = {
            assertNull(it)
            completed = true
        })
        harness.drainWorkers()
        harness.drainMain()
        assertTrue(completed)
        assertEquals(2, registration.unregisters)
        assertEquals(1, connection.disconnects)
    }

    @Test
    fun unregisterFailureStillDisconnectsAndFailsRuntimeCompletion() {
        val harness = Harness()
        val connection = harness.connected()
        harness.register(listOf(spec(1)))
        harness.drainWorkers()
        val failure = IllegalStateException("unregister failed")
        val registration = connection.properties.registrations.single()
        registration.failure = failure
        var completed = false
        harness.runtime.close(finalize = harness.gateway::disconnect, onClosed = {
            assertSame(failure, it)
            assertEquals(1, connection.disconnects)
            completed = true
        })
        harness.drainWorkers()
        harness.drainMain()
        assertTrue(completed)
    }

    private fun spec(
        id: Int,
        areas: List<Int> = listOf(0),
        static: Boolean = false,
        observe: Boolean = true,
        permission: String = "",
    ) = VehiclePropertySpec(id, areas, permission = permission, static = static, observeChanges = observe)
}
