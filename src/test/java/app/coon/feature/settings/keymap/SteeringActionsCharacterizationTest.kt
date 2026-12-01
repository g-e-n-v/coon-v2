package app.coon.feature.settings.keymap

import app.coon.core.data.datasource.system.SessionRuntime
import app.coon.core.vehicle.VehicleLink
import app.coon.core.vehicle.VehiclePropertySpec
import app.coon.core.vehicle.VehicleReading
import app.coon.feature.settings.domain.SteeringAction
import org.junit.Assert.assertEquals
import org.junit.Test

class SteeringActionsCharacterizationTest {
    @Test
    fun homeLaunchesBeforeCarAndHidesOpenAvmUnlessGearIsReverse() {
        for (gear in listOf(2, 1, null)) {
            val events = mutableListOf<String>()
            val link =
                FakeLink(events).apply {
                    values[0x11400401] = gear
                    values[557885032] = 1
                }
            val actions =
                SteeringActions(
                    vehicleFactory = {
                        events += "create"
                        link
                    },
                    launch = {
                        events += "launch:$it"
                        true
                    },
                    diagnostic = { _, _ -> },
                    runtimeFactory = ::immediateRuntime,
                )

            actions.execute(SteeringAction.GO_HOME)

            assertEquals(
                listOf("launch:GO_HOME", "create", "observe", "read:289408001") +
                    if (gear == 2) emptyList() else listOf("read:557885032", "write:557885012:4"),
                events,
            )
        }
    }

    @Test
    fun cameraUsesShowModeBeforeFallbackAndTogglesWhenNotReady() {
        for (mode in listOf(1, 2, 3, 0, null)) {
            val events = mutableListOf<String>()
            val link = FakeLink(events).apply { values[557885032] = mode }
            val actions =
                SteeringActions({ link }, {
                    events += "launch:$it"
                    true
                }, { _, _ -> }, ::immediateRuntime)

            actions.execute(SteeringAction.CAMERA_360)
            link.values[557885032] = null
            actions.execute(SteeringAction.CAMERA_360)

            assertEquals(
                if (mode == 1 || mode == 2) {
                    listOf("observe", "read:557885032", "write:557885012:4", "read:557885032", "launch:CAMERA_360")
                } else {
                    listOf("observe", "read:557885032", "launch:CAMERA_360", "read:557885032", "write:557885012:4")
                },
                events,
            )
        }
    }

    @Test
    fun currentShowModeOverridesPreviousLaunchHeuristic() {
        val events = mutableListOf<String>()
        val link = FakeLink(events)
        val actions =
            SteeringActions({ link }, {
                events += "launch:$it"
                true
            }, { _, _ -> }, ::immediateRuntime)
        actions.execute(SteeringAction.CAMERA_360)
        link.values[557885032] = 3

        actions.execute(SteeringAction.CAMERA_360)

        assertEquals(listOf("observe", "read:557885032", "launch:CAMERA_360", "read:557885032", "launch:CAMERA_360"), events)
    }

    @Test
    fun unavailableLaunchDoesNotAdvanceFallback() {
        val events = mutableListOf<String>()
        val link = FakeLink(events)
        val actions =
            SteeringActions({ link }, {
                events += "launch:$it"
                false
            }, { _, _ -> }, ::immediateRuntime)

        repeat(2) { actions.execute(SteeringAction.CAMERA_360) }

        assertEquals(listOf("observe", "read:557885032", "launch:CAMERA_360", "read:557885032", "launch:CAMERA_360"), events)
    }

    @Test
    fun postedLaunchRemainsHeuristicEvenIfActivityLaterFails() {
        val events = mutableListOf<String>()
        val pending = mutableListOf<() -> Unit>()
        val link = FakeLink(events)
        val actions =
            SteeringActions({ link }, {
                pending += { events += "launch-failed" }
                true
            }, { _, _ -> }, ::immediateRuntime)

        actions.execute(SteeringAction.CAMERA_360)
        pending.removeAt(0)()
        actions.execute(SteeringAction.CAMERA_360)

        assertEquals(listOf("observe", "read:557885032", "launch-failed", "read:557885032", "write:557885012:4"), events)
    }

    @Test
    fun nonCarActionsOnlyLaunchAndDoNotCreateLink() {
        val events = mutableListOf<String>()
        val actions =
            SteeringActions(
                { error("Unexpected Car initialization") },
                {
                    events += "launch:$it"
                    true
                },
                { _, _ -> },
                ::immediateRuntime,
            )

        listOf(SteeringAction.OPEN_COON, SteeringAction.CAR_SETTINGS, SteeringAction.ANDROID_AUTO).forEach(actions::execute)

        assertEquals(listOf("launch:OPEN_COON", "launch:CAR_SETTINGS", "launch:ANDROID_AUTO"), events)
    }

    @Test
    fun carSequenceUsesOneFactoryRuntimeAndItsWorker() {
        val events = mutableListOf<String>()
        val queue = ArrayDeque<() -> Unit>()
        var onCarWorker = false
        var runtimes = 0
        val runtime =
            SessionRuntime(
                executeWorker = { queue += it },
                postMain = { error("No UI delivery through Car runtime") },
                drainMain = { error("Process runtime must stay open") },
                scheduleDelayed = { _, _ -> error("No readiness retry") },
                shutdownWorker = { error("Process runtime must stay open") },
            )
        val link = FakeLink(events, { check(onCarWorker) })
        val actions =
            SteeringActions(
                runtimeFactory = {
                    runtimes++
                    runtime
                },
                vehicleFactory = { owningRuntime ->
                    check(onCarWorker)
                    org.junit.Assert.assertSame(runtime, owningRuntime)
                    events += "create"
                    link
                },
                launch = {
                    events += "launch:$it"
                    true
                },
                diagnostic = { _, _ -> },
            )

        actions.execute(SteeringAction.GO_HOME)
        assertEquals(listOf("launch:GO_HOME"), events)
        assertEquals(1, queue.size)
        onCarWorker = true
        queue.removeFirst()()
        onCarWorker = false
        actions.execute(SteeringAction.CAMERA_360)
        actions.execute(SteeringAction.CAMERA_360)
        onCarWorker = true
        while (queue.isNotEmpty()) queue.removeFirst()()

        assertEquals(1, runtimes)
        assertEquals(
            listOf(
                "launch:GO_HOME",
                "create",
                "observe",
                "read:289408001",
                "read:557885032",
                "read:557885032",
                "launch:CAMERA_360",
                "read:557885032",
                "write:557885012:4",
            ),
            events,
        )
    }

    @Test
    fun homeAndNonCarLaunchesDoNotWaitForQueuedCarWork() {
        val events = mutableListOf<String>()
        val queue = ArrayDeque<() -> Unit>()
        val runtime =
            SessionRuntime(
                executeWorker = { queue += it },
                postMain = { error("No UI delivery through Car runtime") },
                drainMain = {},
                scheduleDelayed = { _, _ -> error("No readiness retry") },
                shutdownWorker = {},
            )
        var runtimes = 0
        val actions =
            SteeringActions(
                runtimeFactory = {
                    runtimes++
                    runtime
                },
                vehicleFactory = { error("Car queue must not be drained") },
                launch = {
                    events += "launch:$it"
                    true
                },
                diagnostic = { _, _ -> },
            )

        actions.execute(SteeringAction.OPEN_COON)
        assertEquals(0, runtimes)
        actions.execute(SteeringAction.CAMERA_360)
        actions.execute(SteeringAction.GO_HOME)
        actions.execute(SteeringAction.CAR_SETTINGS)
        actions.execute(SteeringAction.ANDROID_AUTO)

        assertEquals(2, queue.size)
        assertEquals(1, runtimes)
        assertEquals(listOf("launch:OPEN_COON", "launch:GO_HOME", "launch:CAR_SETTINGS", "launch:ANDROID_AUTO"), events)
    }

    @Test
    fun failedHideClearsHeuristicAndNextNullReadLaunchesWhileReportingActualCause() {
        val events = mutableListOf<String>()
        val failure = IllegalStateException("SET failed")
        val failures = mutableListOf<Throwable>()
        val link = FakeLink(events)
        val actions =
            SteeringActions(
                { link },
                {
                    events += "launch:$it"
                    true
                },
                { _, error -> error?.let(failures::add) },
                ::immediateRuntime,
            )
        actions.execute(SteeringAction.CAMERA_360)
        link.writeFailure = failure

        actions.execute(SteeringAction.CAMERA_360)
        link.writeFailure = null
        link.values[557885032] = null
        actions.execute(SteeringAction.CAMERA_360)

        assertEquals(
            listOf(
                "observe",
                "read:557885032",
                "launch:CAMERA_360",
                "read:557885032",
                "write:557885012:4",
                "read:557885032",
                "launch:CAMERA_360",
            ),
            events,
        )
        assertEquals(listOf(failure), failures)
    }

    @Test
    fun failedReadRetainsBaselineFallbackWithoutWaitingForReady() {
        val events = mutableListOf<String>()
        val failure = SecurityException("GET denied")
        val failures = mutableListOf<Throwable>()
        val link = FakeLink(events).apply { readFailure = failure }
        val actions =
            SteeringActions(
                { link },
                {
                    events += "launch:$it"
                    true
                },
                { _, error -> error?.let(failures::add) },
                ::immediateRuntime,
            )

        actions.execute(SteeringAction.CAMERA_360)
        actions.execute(SteeringAction.CAMERA_360)
        actions.execute(SteeringAction.GO_HOME)

        assertEquals(
            listOf(
                "observe",
                "read:557885032",
                "launch:CAMERA_360",
                "read:557885032",
                "write:557885012:4",
                "launch:GO_HOME",
                "read:289408001",
                "read:557885032",
            ),
            events,
        )
        assertEquals(listOf(failure, failure, failure, failure), failures)
    }

    @Test
    fun missingLinkDoesNotPreventFirstCameraLaunchOrHomeAndLaterCreationRemainsLazy() {
        val events = mutableListOf<String>()
        var attempts = 0
        val link = FakeLink(events)
        val actions =
            SteeringActions(
                vehicleFactory = {
                    attempts++
                    if (attempts < 3) error("Car unavailable")
                    link
                },
                launch = {
                    events += "launch:$it"
                    true
                },
                diagnostic = { _, _ -> },
                runtimeFactory = ::immediateRuntime,
            )

        actions.execute(SteeringAction.CAMERA_360)
        actions.execute(SteeringAction.GO_HOME)
        actions.execute(SteeringAction.CAMERA_360)

        assertEquals(3, attempts)
        assertEquals(
            listOf(
                "launch:CAMERA_360",
                "launch:GO_HOME",
                "observe",
                "read:557885032",
                "write:557885012:4",
                "read:557885032",
                "write:557885012:4",
            ),
            events,
        )
    }

    @Test
    fun failedObservationIsRetriedOnNextActionWithoutWaitingOrRecreatingLink() {
        val events = mutableListOf<String>()
        val link = FakeLink(events).apply { observeFailure = IllegalStateException("observe failed") }
        var creations = 0
        val actions =
            SteeringActions({
                creations++
                link
            }, {
                events += "launch:$it"
                true
            }, { _, _ -> }, ::immediateRuntime)

        actions.execute(SteeringAction.CAMERA_360)
        link.observeFailure = null
        actions.execute(SteeringAction.CAMERA_360)
        actions.execute(SteeringAction.CAMERA_360)

        assertEquals(1, creations)
        assertEquals(
            listOf(
                "observe",
                "read:557885032",
                "launch:CAMERA_360",
                "observe",
                "read:557885032",
                "write:557885012:4",
                "read:557885032",
                "launch:CAMERA_360",
            ),
            events,
        )
    }

    @Test
    fun homeHideDoesNotReplaceCameraFallbackWithConfirmedState() {
        val events = mutableListOf<String>()
        val link = FakeLink(events)
        val actions = SteeringActions({ link }, { true }, { _, _ -> }, ::immediateRuntime)

        actions.execute(SteeringAction.CAMERA_360)
        actions.execute(SteeringAction.GO_HOME)
        actions.execute(SteeringAction.CAMERA_360)

        assertEquals(
            listOf(
                "observe",
                "read:557885032",
                "read:289408001",
                "read:557885032",
                "write:557885012:4",
                "read:557885032",
                "write:557885012:4",
            ),
            events,
        )
    }

    @Test
    fun avmVideoRequestAuthoritativeOverShowModeAndHeuristic() {
        val events = mutableListOf<String>()
        val link = FakeLink(events).apply { values[557885032] = 0 }
        var video = 2
        val actions =
            SteeringActions(
                { link },
                {
                    events += "launch:$it"
                    true
                },
                { _, _ -> },
                ::immediateRuntime,
                avmVideoRequest = { video },
            )

        actions.execute(SteeringAction.CAMERA_360)
        video = 0
        actions.execute(SteeringAction.CAMERA_360)

        assertEquals(
            listOf("observe", "write:557885012:4", "read:557885032", "launch:CAMERA_360"),
            events,
        )
    }

    private fun immediateRuntime() =
        SessionRuntime(
            executeWorker = { it() },
            postMain = { it() },
            drainMain = {},
            scheduleDelayed = { _, _ -> error("No readiness retry") },
            shutdownWorker = { error("Process runtime must stay open") },
        )

    private class FakeLink(
        private val events: MutableList<String>,
        private val checkWorker: () -> Unit = {},
    ) : VehicleLink {
        val values = mutableMapOf<Int, Int?>()
        var writeFailure: Throwable? = null
        var readFailure: Throwable? = null
        var observeFailure: Throwable? = null

        override fun observe(
            specs: List<VehiclePropertySpec>,
            onReading: (VehicleReading) -> Unit,
            onPropertyError: (Int, Int) -> Unit,
            onConnected: () -> Unit,
            onDisconnected: () -> Unit,
            onSetupFailed: (Throwable) -> Unit,
        ): () -> Unit {
            checkWorker()
            events += "observe"
            observeFailure?.let { throw it }
            return {}
        }

        override fun readInt(
            id: Int,
            area: Int,
        ): Int? {
            checkWorker()
            assertEquals(0, area)
            events += "read:$id"
            readFailure?.let { throw it }
            return values[id]
        }

        override fun writeInt(
            id: Int,
            area: Int,
            value: Int,
        ) {
            checkWorker()
            assertEquals(0, area)
            events += "write:$id:$value"
            writeFailure?.let { throw it }
        }

        override fun release() = error("Process link must not be released")
    }
}
