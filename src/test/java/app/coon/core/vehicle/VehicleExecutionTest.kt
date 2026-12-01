package app.coon.core.vehicle

import app.coon.core.data.datasource.system.SessionRuntime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleExecutionTest {
    private class Harness {
        val workers = mutableListOf<() -> Unit>()
        val main = mutableListOf<() -> Unit>()
        val events = mutableListOf<String>()
        var worker = false
        var readFailure: RuntimeException? = null
        var failedArea = 0
        val errors = mutableListOf<Pair<Int, Int>>()
        var writeFailure: RuntimeException? = null
        var registerFailure: RuntimeException? = null
        var unregisterFailure: RuntimeException? = null
        var allocationFailure: RuntimeException? = null
        var onReading: (Int) -> Unit = {}
        val failures = mutableListOf<Throwable>()
        lateinit var ready: () -> Unit
        lateinit var gone: () -> Unit
        lateinit var changed: (VehicleReading) -> Unit
        lateinit var error: (Int, Int) -> Unit
        val runtime = SessionRuntime(workers::add, main::add, main::clear, { _, _ -> {} }, { events += "shutdown" })
        val properties =
            object : AndroidCarGateway.Properties {
                override fun registration(
                    onChange: (VehicleReading) -> Unit,
                    onError: (Int, Int) -> Unit,
                ): AndroidCarGateway.Registration {
                    assertTrue(worker)
                    allocationFailure?.let { throw it }
                    changed = onChange
                    error = onError
                    return object : AndroidCarGateway.Registration {
                        override fun register(id: Int) {
                            assertTrue(worker)
                            events += "register:$id"
                            registerFailure?.let { throw it }
                        }

                        override fun unregister() {
                            assertTrue(worker)
                            events += "unregister"
                            unregisterFailure?.let { throw it }
                        }
                    }
                }

                override fun read(
                    spec: VehiclePropertySpec,
                    area: Int,
                ): VehicleReading {
                    assertTrue(worker)
                    events += "get"
                    if (area == failedArea) readFailure?.let { throw it }
                    return VehicleReading(spec.id, area, 7, 0, 1)
                }

                override fun readInt(
                    id: Int,
                    area: Int,
                ): Int {
                    assertTrue(worker)
                    events += "getInt"
                    readFailure?.let { throw it }
                    return 7
                }

                override fun writeInt(
                    id: Int,
                    area: Int,
                    value: Int,
                ) {
                    assertTrue(worker)
                    events += "set"
                    writeFailure?.let { throw it }
                }
            }
        val gateway =
            AndroidCarGateway(
                createConnection = { onReady, onGone ->
                    assertTrue(worker)
                    ready = onReady
                    gone = onGone
                    object : AndroidCarGateway.Connection {
                        override fun connect() {
                            assertTrue(worker)
                            events += "connect"
                        }

                        override fun properties(): AndroidCarGateway.Properties {
                            assertTrue(worker)
                            return properties
                        }

                        override fun disconnect() {
                            assertTrue(worker)
                            events += "disconnect"
                        }
                    }
                },
                dispatch = { runtime.dispatch(it) },
                permissionGranted = { true },
                diagnostic = {},
            )
        val core = AndroidVehicleLink(gateway, runtime)

        fun runWorker(action: () -> Unit) {
            worker = true
            try {
                action()
            } finally {
                worker = false
            }
        }

        fun drainWorkers() {
            while (workers.isNotEmpty()) runWorker(workers.removeAt(0))
        }

        fun observe(
            id: Int = 1,
            areas: List<Int> = listOf(0),
        ): () -> Unit =
            core.observe(
                listOf(VehiclePropertySpec(id, areas, "", integer = true)),
                {
                    assertTrue(worker)
                    events += "reading:$id"
                    onReading(id)
                },
                { propertyId, area ->
                    assertTrue(worker)
                    errors += propertyId to area
                    events += "error:$id"
                },
                {
                    assertTrue(worker)
                    events += "connected:$id"
                },
                {
                    assertTrue(worker)
                    events += "gone:$id"
                },
                failures::add,
            )
    }

    @Test
    fun wholeRegistrationFailuresDegradeEveryObservedArea() {
        val harness = Harness()
        harness.runWorker { harness.observe(areas = listOf(1, 2, 4, 8)) }
        harness.registerFailure = IllegalStateException("register")
        harness.ready()
        harness.drainWorkers()
        assertEquals(listOf(1 to 1, 1 to 2, 1 to 4, 1 to 8), harness.errors)
        harness.registerFailure = null
        harness.unregisterFailure = IllegalStateException("replacement")
        harness.errors.clear()
        harness.runWorker { harness.observe(2, areas = listOf(3, 6)) }
        assertEquals(listOf(1 to 1, 1 to 2, 1 to 4, 1 to 8, 2 to 3, 2 to 6), harness.errors)
    }

    @Test
    fun replacementUnregisterFailureReachesObserversAndDoesNotCommitUnion() {
        replacementFailure(false)
    }

    @Test
    fun replacementAllocationFailureReachesObserversAndDoesNotCommitUnion() {
        replacementFailure(true)
    }

    private fun replacementFailure(allocation: Boolean) {
        val harness = Harness()
        harness.runWorker { harness.observe() }
        harness.ready()
        harness.drainWorkers()
        val failure = IllegalStateException("replacement")
        if (allocation) harness.allocationFailure = failure else harness.unregisterFailure = failure
        lateinit var detachDuplicate: () -> Unit
        harness.runWorker {
            harness.observe(2)
            assertEquals(listOf(failure, failure), harness.failures)
            detachDuplicate = harness.observe(2)
        }
        harness.unregisterFailure = null
        harness.allocationFailure = null
        harness.events.clear()
        harness.runWorker(detachDuplicate)
        assertTrue(harness.events.contains("register:1"))
        assertTrue(harness.events.contains("register:2"))
        assertTrue(harness.events.contains("reading:2"))
    }

    @Test
    fun reentrantDetachPreventsReadingDeliveryToRemovedObserver() {
        val harness = Harness()
        lateinit var detach: () -> Unit
        harness.runWorker {
            harness.observe()
            detach = harness.observe()
        }
        harness.ready()
        harness.drainWorkers()
        harness.onReading = { detach() }
        harness.events.clear()
        harness.changed(VehicleReading(1, 0, 9, 0, 2))
        harness.drainWorkers()
        assertEquals(1, harness.events.count { it == "reading:1" })
    }

    @Test
    fun connectedAttachNotifiesBeforeItsSynchronousBurstAndCallbacksEnterWorker() {
        val harness = Harness()
        harness.runWorker { harness.observe() }
        harness.ready()
        harness.drainWorkers()
        harness.events.clear()
        harness.runWorker { harness.observe(2) }
        assertEquals(
            listOf("connected:2", "unregister", "register:1", "get", "reading:1", "register:2", "get", "reading:2"),
            harness.events,
        )
        harness.events.clear()
        harness.changed(VehicleReading(2, 0, 9, 0, 2))
        harness.error(1, 0)
        assertTrue(harness.events.isEmpty())
        harness.drainWorkers()
        assertEquals(listOf("reading:2", "error:1"), harness.events)
        assertTrue(harness.main.isEmpty())
    }

    @Test
    fun closingDetachesWithoutNewSetupAndFinalizerDisconnectsDespiteUnregisterFailure() {
        val harness = Harness()
        lateinit var detach: () -> Unit
        harness.runWorker {
            detach = harness.observe()
            harness.observe(2)
        }
        harness.ready()
        harness.drainWorkers()
        harness.events.clear()
        val failure = IllegalStateException("unregister")
        harness.unregisterFailure = failure
        harness.runtime.dispatchCleanup(detach)
        var completed: Throwable? = null
        harness.runtime.close(harness.core::release) { completed = it }
        harness.drainWorkers()
        assertEquals(listOf("unregister", "disconnect", "shutdown"), harness.events)
        harness.main.single()()
        assertSame(failure, completed)
    }

    @Test
    fun queuedOldRegistrationEventsCannotReachReplacementObserver() {
        val harness = Harness()
        harness.runWorker { harness.observe() }
        harness.ready()
        harness.drainWorkers()
        harness.changed(VehicleReading(1, 0, 9, 0, 2))
        harness.error(1, 0)
        harness.runWorker { harness.observe(2) }
        harness.events.clear()
        harness.drainWorkers()
        assertTrue(harness.events.isEmpty())
    }

    @Test
    fun directGetAndSetAreInlineAndPreservePlatformFailures() {
        val harness = Harness()
        harness.runWorker { harness.observe() }
        harness.ready()
        harness.drainWorkers()
        val failure = IllegalArgumentException("platform")
        harness.runWorker {
            harness.readFailure = failure
            assertSame(failure, assertThrows(IllegalArgumentException::class.java) { harness.core.readInt(1, 0) })
            harness.writeFailure = failure
            assertSame(failure, assertThrows(IllegalArgumentException::class.java) { harness.core.writeInt(1, 0, 8) })
            assertTrue(harness.workers.isEmpty())
        }
    }

    @Test
    fun registrationFailureRetainsCauseAndDegradesOnlyMatchingProperty() {
        val harness = Harness()
        val failure = IllegalStateException("register")
        harness.registerFailure = failure
        harness.runWorker { harness.observe() }
        harness.ready()
        harness.drainWorkers()
        assertSame(failure, harness.failures.single())
        assertTrue(harness.events.contains("error:1"))
    }

    @Test
    fun aBurstGetFailureDegradesItsActualAreaAndPreservesOtherAreas() {
        val harness = Harness()
        val failure = IllegalArgumentException("area get")
        harness.readFailure = failure
        harness.failedArea = 1
        harness.runWorker { harness.observe(areas = listOf(0, 1, 2)) }
        harness.ready()
        harness.drainWorkers()
        assertSame(failure, harness.failures.single())
        assertEquals(listOf(1 to 1), harness.errors)
        assertEquals(2, harness.events.count { it == "reading:1" })
    }

    @Test
    fun coldConnectionAndInitialReadingStayOnWorkerWithoutMainHop() {
        val harness = Harness()
        harness.runWorker {
            harness.observe()
            assertEquals(listOf("connect"), harness.events)
        }
        harness.ready()
        assertEquals(listOf("connect"), harness.events)
        harness.drainWorkers()
        assertEquals(listOf("connect", "connected:1", "register:1", "get", "reading:1"), harness.events)
        assertTrue(harness.main.isEmpty())
    }
}
