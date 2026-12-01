package app.coon.core.vehicle

import app.coon.core.data.datasource.system.SessionRuntime
import app.coon.feature.home.data.datasource.system.AndroidSystemThemeDataSource
import app.coon.feature.home.data.datasource.system.AndroidVehicleStatusDataSource
import app.coon.feature.home.data.datasource.system.OUTSIDE_TEMPERATURE
import app.coon.feature.home.data.datasource.system.SystemThemeState
import app.coon.feature.home.data.datasource.system.THEME_AREA
import app.coon.feature.home.data.datasource.system.THEME_DARK
import app.coon.feature.home.data.datasource.system.THEME_LIGHT
import app.coon.feature.home.data.datasource.system.THEME_PROPERTY
import app.coon.feature.home.data.datasource.system.TIRE_PRESSURE
import app.coon.feature.home.domain.ThemeMode
import app.coon.feature.home.domain.VehicleStatusState
import app.coon.feature.home.domain.VehicleStatusVerification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleSourcesCompositionTest {
    @Test
    fun coldConnectAndRapidTapsKeepPropertyIoOnWorkerAndOnlyPublishConfirmedMode() {
        val test = Harness()
        test.start()
        val current = test.generations.single()
        assertEquals(SystemThemeState(), test.states.last())
        test.main { current.connections.single().ready() }
        assertTrue(test.states.all { it.mode == null })
        test.drain()
        assertEquals(SystemThemeState(ThemeMode.LIGHT), test.states.last())
        assertTrue(current.readSpecs.all { it.integer })
        assertTrue(current.readSpecs.none { it.id != THEME_PROPERTY })

        test.main {
            test.theme.cycleMode()
            test.theme.cycleMode()
            assertEquals(SystemThemeState(ThemeMode.LIGHT, changing = true), test.states.last())
        }
        assertTrue(current.writes.isEmpty())
        test.drain()
        assertEquals(listOf(THEME_DARK), current.writes)
        assertTrue(test.states.last().changing)
        test.main { current.emit(THEME_DARK) }
        test.drain()
        assertEquals(SystemThemeState(ThemeMode.DARK), test.states.last())
        assertEquals(listOf(THEME_DARK), current.writes)
        assertTrue(test.failures.isEmpty())
    }

    @Test
    fun aReadQueuedBeforeClickCannotUnlockTheNewRequest() {
        val test = Harness()
        test.connect()
        val current = test.generations.single()
        test.main { current.emit(THEME_DARK) }
        test.drainWorkers()
        test.main { test.theme.cycleMode() }
        test.drainMain()
        assertTrue(test.states.last().changing)
        test.main { test.theme.cycleMode() }
        test.drain()
        assertEquals(1, current.writes.size)
        assertTrue(test.states.last().changing)
        assertTrue(test.failures.isEmpty())
    }

    @Test
    fun platformSetExceptionReachesThemeFailureWithoutAConfirmationTimeout() {
        val test = Harness()
        test.connect()
        val failure = SecurityException("SET rejected")
        test.generations.single().writeFailure = failure
        test.main { test.theme.cycleMode() }
        test.drain()
        assertSame(failure, test.failures.single())
        assertTrue(test.states.last().changing)
    }

    @Test
    fun platformRegistrationExceptionReachesThemeFailureWithOriginalCause() {
        val test = Harness()
        test.start()
        val current = test.generations.single()
        val failure = SecurityException("registration denied")
        current.registerFailure = failure
        test.main { current.connections.single().ready() }
        test.drain()
        assertSame(failure, test.failures.single())
        assertTrue(current.writes.isEmpty())
    }

    @Test
    fun telemetryReadFailureDegradesStatusWithoutFailingTheSharedTheme() {
        val test = Harness()
        test.connect()
        val current = test.generations.single()
        current.burstFailure = IllegalStateException("temperature read rejected")
        val states = mutableListOf<VehicleStatusState>()
        val status = AndroidVehicleStatusDataSource(test.owner, now = { test.now }, diagnostic = {})
        test.main {
            status.observe {
                assertEquals("main", test.lane)
                states += it
            }
        }
        test.drain()
        assertEquals(1, test.generations.size)
        assertEquals(1, current.connections.size)
        assertTrue(
            "states=$states failures=${test.failures}",
            states.last().integrationErrors.any { it.contains("temperature read rejected") },
        )
        assertEquals(null, states.last().status.outsideTemperatureC)
        assertEquals(SystemThemeState(ThemeMode.LIGHT), test.states.last())
        assertTrue(test.failures.isEmpty())
    }

    @Test
    fun failedWheelBurstDoesNotPoisonOtherAreasAndLaterReadingRecovers() {
        val test = Harness()
        test.now = 1
        test.connect()
        val current = test.generations.single()
        current.failedWheel = 1
        val states = mutableListOf<VehicleStatusState>()
        val status =
            AndroidVehicleStatusDataSource(
                test.owner,
                verification = VehicleStatusVerification(pressureKpa = true),
                now = { test.now },
                diagnostic = {},
            )
        test.main { status.observe(states::add) }
        test.drain()
        assertEquals(null, states.last().status.frontLeftKpa)
        assertEquals(240, states.last().status.frontRightKpa)
        assertEquals(240, states.last().status.rearLeftKpa)
        assertEquals(240, states.last().status.rearRightKpa)
        test.main { current.callbacks.last()(VehicleReading(TIRE_PRESSURE, 1, 245f, 0, 1)) }
        test.drain()
        assertEquals(245, states.last().status.frontLeftKpa)
        assertTrue(test.failures.isEmpty())
    }

    @Test
    fun themeReadFailureWhileAttachingToConnectedStatusRemovesItsObserver() {
        val test = Harness()
        test.main {
            test.owner.start()
            AndroidVehicleStatusDataSource(test.owner, now = { test.now }, diagnostic = {}).observe {}
        }
        test.drain()
        val current = test.generations.single()
        test.main { current.connections.single().ready() }
        test.drain()
        val failure = SecurityException("theme read rejected")
        current.readFailure = failure
        test.main { test.attachTheme() }
        test.drain()
        assertEquals(listOf(failure), test.failures)
        assertFalse(current.registered.contains(THEME_PROPERTY))
        assertTrue(current.registered.contains(OUTSIDE_TEMPERATURE))
    }

    @Test
    fun matchingReadAtTheElapsedDeadlineFailsInsteadOfUnlockingTheTile() {
        val test = Harness()
        test.connect()
        val current = test.generations.single()
        test.main { test.theme.cycleMode() }
        test.drain()
        test.now = 3_000
        test.main { current.emit(THEME_DARK) }
        test.drain()
        assertEquals(1, test.failures.size)
        assertTrue(
            test.failures
                .single()
                .message!!
                .contains("not confirmed"),
        )
        assertEquals(SystemThemeState(ThemeMode.LIGHT, changing = true), test.states.last())
        assertEquals(listOf(THEME_DARK), current.writes)
    }

    @Test
    fun stopBeforeQueuedCyclePreventsSetAndCompletion() {
        val test = Harness()
        test.connect()
        val current = test.generations.single()
        test.main {
            test.theme.cycleMode()
            test.owner.stop()
        }
        test.drain()
        assertTrue(current.writes.isEmpty())
        assertEquals(SystemThemeState(), test.states.last())
        assertEquals(1, current.disconnects)
        assertTrue(test.failures.isEmpty())
    }

    @Test
    fun stopWhileCycleGetIsInFlightPreventsTheFollowingSet() {
        val test = Harness()
        test.connect()
        val current = test.generations.single()
        current.onRead = { test.main { test.owner.stop() } }
        test.main { test.theme.cycleMode() }
        test.drain()
        assertTrue(current.writes.isEmpty())
        assertEquals(SystemThemeState(), test.states.last())
        assertEquals(1, current.disconnects)
        assertEquals(1, current.shutdowns)
        assertTrue(test.failures.isEmpty())
    }

    @Test
    fun restartWaitsForWorkerCleanupAndOldQueuedReadingCannotPublish() {
        val test = Harness()
        test.connect()
        val old = test.generations.single()
        test.main {
            old.emit(THEME_DARK)
            test.owner.stop()
            test.owner.start()
        }
        assertEquals(SystemThemeState(), test.states.last())
        assertEquals(1, test.generations.size)
        assertEquals(0, old.disconnects)
        test.drain()
        assertEquals(1, old.disconnects)
        assertEquals(1, old.shutdowns)
        assertEquals(2, test.generations.size)
        assertFalse(test.states.any { it.mode == ThemeMode.DARK })
        val next = test.generations.last()
        test.main { next.connections.single().ready() }
        test.drain()
        assertEquals(SystemThemeState(ThemeMode.LIGHT), test.states.last())
        assertTrue(test.failures.isEmpty())
    }

    private class Harness {
        var lane = "main"
        var now = 0L
        val generations = mutableListOf<Generation>()
        val states = mutableListOf<SystemThemeState>()
        val failures = mutableListOf<Throwable>()
        val owner =
            VehicleSessionOwner {
                Generation(this).also { generations += it }.let { VehicleSessionResources(it.runtime, it.link) }
            }
        val theme = AndroidSystemThemeDataSource(owner, now = { now })

        fun start() {
            main {
                owner.start()
                attachTheme()
            }
            drain()
        }

        fun attachTheme() {
            theme.observe {
                assertEquals("main", lane)
                states += it
            }
        }

        fun connect() {
            start()
            main {
                generations
                    .single()
                    .connections
                    .single()
                    .ready()
            }
            drain()
        }

        fun main(action: () -> Unit) = run("main", action)

        private fun run(
            next: String,
            action: () -> Unit,
        ) {
            val previous = lane
            lane = next
            try {
                action()
            } finally {
                lane = previous
            }
        }

        fun drainWorkers() {
            generations.toList().forEach { generation ->
                while (generation.worker.isNotEmpty()) {
                    runCatching { run("worker", generation.worker.removeFirst()) }.onFailure(failures::add)
                }
            }
        }

        fun drainMain() {
            generations.toList().forEach { generation ->
                while (generation.main.isNotEmpty()) {
                    runCatching { main(generation.main.removeFirst()) }.onFailure(failures::add)
                }
            }
        }

        fun drain() {
            var iterations = 0
            while (generations.any { it.worker.isNotEmpty() || it.main.isNotEmpty() }) {
                check(iterations++ < 1_000)
                drainWorkers()
                drainMain()
            }
        }
    }

    private class Generation(
        private val test: Harness,
    ) {
        val worker = ArrayDeque<() -> Unit>()
        val main = ArrayDeque<() -> Unit>()
        val timers = mutableListOf<Timer>()
        val connections = mutableListOf<Connection>()
        val readSpecs = mutableListOf<VehiclePropertySpec>()
        val writes = mutableListOf<Int>()
        val callbacks = mutableListOf<(VehicleReading) -> Unit>()
        val registered = mutableListOf<Int>()
        var value = THEME_LIGHT
        var writeFailure: Throwable? = null
        var readFailure: Throwable? = null
        var registerFailure: Throwable? = null
        var burstFailure: Throwable? = null
        var failedWheel: Int? = null
        var onRead: (() -> Unit)? = null
        var disconnects = 0
        var shutdowns = 0
        val runtime =
            SessionRuntime(
                executeWorker = worker::addLast,
                postMain = main::addLast,
                drainMain = main::clear,
                scheduleDelayed = { delay, action ->
                    val timer = Timer(test.now + delay, action)
                    timers += timer
                    val cancel: () -> Unit = { timers.remove(timer) }
                    cancel
                },
                shutdownWorker = {
                    assertWorker()
                    timers.clear()
                    shutdowns++
                },
            )
        private val gateway =
            AndroidCarGateway(
                createConnection = { ready, gone ->
                    assertWorker()
                    Connection(ready, gone).also { connections += it }
                },
                dispatch = { runtime.dispatch(it) },
                permissionGranted = { true },
                diagnostic = {},
                isActive = { runtime.isActive },
            )
        val link = AndroidVehicleLink(gateway, runtime)

        fun emit(next: Int) {
            value = next
            callbacks.last()(VehicleReading(THEME_PROPERTY, THEME_AREA, next, 0, test.now))
        }

        private fun assertWorker() = assertEquals("worker", test.lane)

        inner class Connection(
            val ready: () -> Unit,
            val gone: () -> Unit,
        ) : AndroidCarGateway.Connection {
            override fun connect() = assertWorker()

            override fun properties(): AndroidCarGateway.Properties {
                assertWorker()
                return object : AndroidCarGateway.Properties {
                    override fun registration(
                        onChange: (VehicleReading) -> Unit,
                        onError: (Int, Int) -> Unit,
                    ): AndroidCarGateway.Registration {
                        assertWorker()
                        callbacks += onChange
                        registered.clear()
                        return object : AndroidCarGateway.Registration {
                            override fun register(id: Int) {
                                assertWorker()
                                registerFailure?.let { throw it }
                                registered += id
                            }

                            override fun unregister() = assertWorker()
                        }
                    }

                    override fun read(
                        spec: VehiclePropertySpec,
                        area: Int,
                    ): VehicleReading {
                        assertWorker()
                        readSpecs += spec
                        if (spec.id == OUTSIDE_TEMPERATURE) burstFailure?.let { throw it }
                        if (spec.id == TIRE_PRESSURE) {
                            check(area != failedWheel) { "wheel read rejected" }
                            return VehicleReading(spec.id, area, 240f, 0, test.now)
                        }
                        return VehicleReading(spec.id, area, value, 0, test.now)
                    }

                    override fun readInt(
                        id: Int,
                        area: Int,
                    ): Int {
                        assertWorker()
                        onRead?.invoke()
                        readFailure?.let { throw it }
                        return value
                    }

                    override fun writeInt(
                        id: Int,
                        area: Int,
                        value: Int,
                    ) {
                        assertWorker()
                        writeFailure?.let { throw it }
                        writes += value
                    }
                }
            }

            override fun disconnect() {
                assertWorker()
                disconnects++
            }
        }
    }

    private data class Timer(
        val at: Long,
        val action: () -> Unit,
    )
}
