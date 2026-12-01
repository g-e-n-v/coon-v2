package app.coon.feature.home.data.datasource.system

import app.coon.core.vehicle.VehicleLink
import app.coon.core.vehicle.VehiclePropertySpec
import app.coon.core.vehicle.VehicleReading
import app.coon.feature.home.domain.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.PriorityQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class SystemThemeDataSourceTest {
    @Test
    fun connectedAttachReadFailureDetachesObserverReturnedAfterSynchronousCallback() {
        val failure = SecurityException("connected attach GET")
        var detaches = 0
        val errors = mutableListOf<Throwable>()
        val connection =
            CarThemeConnection(
                object : VehicleLink {
                    override fun observe(
                        specs: List<VehiclePropertySpec>,
                        onReading: (VehicleReading) -> Unit,
                        onPropertyError: (Int, Int) -> Unit,
                        onConnected: () -> Unit,
                        onDisconnected: () -> Unit,
                        onSetupFailed: (Throwable) -> Unit,
                    ): () -> Unit {
                        onConnected()
                        return { detaches++ }
                    }

                    override fun readInt(
                        id: Int,
                        area: Int,
                    ): Int = throw failure

                    override fun writeInt(
                        id: Int,
                        area: Int,
                        value: Int,
                    ) = Unit

                    override fun release() = Unit
                },
            )
        val policy =
            ThemePolicy(
                connection,
                schedule = { _, _ -> error("Unexpected poll") },
                publish = { error("Unexpected mode") },
                failure = errors::add,
                now = { 0L },
            )
        policy.start()
        assertSame(failure, errors.single())
        assertEquals(1, detaches)
        policy.close()
        connection.close()
        assertEquals(1, detaches)
    }

    @Test
    fun mapsVendorSelectedEnumsNotRawOrEffectiveBrightness() {
        assertEquals(ThemeMode.AUTO, themeModeFromSystem(THEME_AUTO))
        assertEquals(ThemeMode.LIGHT, themeModeFromSystem(THEME_LIGHT))
        assertEquals(ThemeMode.DARK, themeModeFromSystem(THEME_DARK))
        for (value in listOf(0, 1, 2, -1, 538247427)) {
            assertThrows(IllegalStateException::class.java) { themeModeFromSystem(value) }
        }
    }

    @Test
    fun connectionIsAsyncAndReadsInitialAutoThenExternalChangesWithoutDuplicates() {
        val test = Harness()
        test.policy.start()
        assertTrue(test.modes.isEmpty())
        test.car.ready()
        assertEquals(listOf(ThemeMode.AUTO), test.modes)
        test.car.value = THEME_DARK
        test.car.changed()
        test.car.changed()
        assertEquals(listOf(ThemeMode.AUTO, ThemeMode.DARK), test.modes)
        assertTrue(test.errors.isEmpty())
    }

    @Test
    fun rapidTapsAreIgnoredWhileChangingInsteadOfQueued() {
        val test = Harness()
        test.start(THEME_LIGHT)
        repeat(3) { test.policy.cycle() }
        assertEquals(listOf(THEME_DARK), test.car.writes)
        test.advance(200)
        assertEquals(listOf(ThemeMode.LIGHT), test.modes)
        test.car.value = THEME_DARK
        test.car.changed()
        test.car.changed()
        test.advance(5_000)
        assertEquals(listOf(THEME_DARK), test.car.writes)
        assertEquals(listOf(ThemeMode.LIGHT, ThemeMode.DARK), test.modes)
        assertTrue(test.errors.isEmpty())
    }

    @Test
    fun executionTimeReadRespectsNativePanelEditBetweenTaps() {
        val test = Harness()
        test.start(THEME_LIGHT)
        test.car.value = THEME_AUTO
        test.policy.cycle()
        assertEquals(listOf(THEME_LIGHT), test.car.writes)
        assertEquals(listOf(ThemeMode.LIGHT), test.modes)
    }

    @Test
    fun tapsBeforeInitialReadAreDroppedWithoutReplay() {
        val test = Harness()
        test.policy.start()
        repeat(2) { test.policy.cycle() }
        assertTrue(test.car.writes.isEmpty())
        test.car.ready()
        assertTrue(test.car.writes.isEmpty())
        assertEquals(listOf(ThemeMode.AUTO), test.modes)
    }

    @Test
    fun ignoredWriteTimesOutAndNeverPublishesSuccessOrExecutesQueuedTap() {
        val test = Harness()
        test.start(THEME_LIGHT)
        repeat(2) { test.policy.cycle() }
        test.advance(2_900)
        assertTrue(test.errors.isEmpty())
        test.advance(100)
        assertEquals(1, test.errors.size)
        assertTrue(
            test.errors
                .single()
                .message!!
                .contains("not confirmed"),
        )
        assertEquals(listOf(ThemeMode.LIGHT), test.modes)
        assertEquals(listOf(THEME_DARK), test.car.writes)
        test.car.value = THEME_DARK
        test.car.changed()
        assertEquals(1, test.modes.size)
        assertEquals(1, test.car.closes)
    }

    @Test
    fun readWriteAndCallbackErrorsAreVisibleAndNeverFallback() {
        for (operation in listOf("read", "write", "callback")) {
            val test = Harness()
            val error = SecurityException(operation)
            if (operation == "read") test.car.readFailure = error
            test.start(THEME_AUTO)
            when (operation) {
                "write" -> {
                    test.car.writeFailure = error
                    test.policy.cycle()
                }
                "callback" -> test.car.failed(error)
            }
            assertSame(error, test.errors.single())
            assertEquals(if (operation == "read") emptyList<ThemeMode>() else listOf(ThemeMode.AUTO), test.modes)
            assertEquals(1, test.car.closes)
        }
    }

    @Test
    fun unknownReadbackFailsEvenWhileWritePending() {
        val test = Harness()
        test.start(THEME_LIGHT)
        test.policy.cycle()
        test.car.value = 0
        test.car.changed()
        assertEquals(1, test.errors.size)
        assertEquals(listOf(ThemeMode.LIGHT), test.modes)
    }

    @Test
    fun disconnectWhileWritingFailsRatherThanReplayingAnAmbiguousTap() {
        val test = Harness()
        test.start(THEME_LIGHT)
        test.policy.cycle()
        test.car.disconnected()
        test.advance(10_000)
        assertEquals(1, test.errors.size)
        assertEquals(1, test.car.opens)
        assertEquals(listOf(ThemeMode.LIGHT), test.modes)
    }

    @Test
    fun admittedCycleAfterIdleDisconnectFailsInsteadOfLeavingBusyOrReplaying() {
        val test = Harness()
        test.start(THEME_LIGHT)
        test.car.disconnected()
        test.policy.cycle()
        assertEquals(1, test.errors.size)
        test.car.ready()
        assertTrue(test.car.writes.isEmpty())
    }

    @Test
    fun idleDisconnectWaitsForCoreReconnectAndRereadsFreshValue() {
        val test = Harness()
        test.start(THEME_LIGHT)
        test.car.disconnected()
        assertTrue(test.errors.isEmpty())
        assertEquals(listOf(ThemeMode.LIGHT), test.modes)
        test.car.value = THEME_AUTO
        test.car.ready()
        assertEquals(listOf(ThemeMode.LIGHT, ThemeMode.AUTO), test.modes)
        assertTrue(test.errors.isEmpty())
    }

    @Test
    fun closeIsIdempotentCancelsTimersAndRejectsLateConnectionAndPropertySignals() {
        val test = Harness()
        test.policy.start()
        test.policy.close()
        test.policy.close()
        test.car.ready()
        test.car.changed()
        test.car.failed(SecurityException())
        test.policy.cycle()
        test.advance(10_000)
        assertEquals(1, test.car.closes)
        assertTrue(test.modes.isEmpty())
        assertTrue(test.errors.isEmpty())
        assertTrue(test.car.writes.isEmpty())
    }

    @Test
    fun stoppingPendingWritePreventsLateConfirmationAndQueuedWrites() {
        val test = Harness()
        test.start(THEME_LIGHT)
        repeat(2) { test.policy.cycle() }
        test.policy.close()
        test.car.value = THEME_DARK
        test.car.changed()
        test.advance(10_000)
        assertEquals(listOf(ThemeMode.LIGHT), test.modes)
        assertEquals(listOf(THEME_DARK), test.car.writes)
        assertTrue(test.errors.isEmpty())
    }

    @Test
    fun stopDuringBlockingReadPreventsConfirmationAndQueuedWrite() {
        assertStopDuringRead(false)
    }

    private fun assertStopDuringRead(blockNextRead: Boolean) {
        val test = Harness()
        test.start(THEME_LIGHT)
        if (!blockNextRead) test.policy.cycle()
        test.car.value = THEME_DARK
        val entered = CountDownLatch(1)
        val resume = CountDownLatch(1)
        var reads = 0
        test.car.beforeRead = {
            reads++
            if (reads == 1) {
                entered.countDown()
                check(resume.await(5, TimeUnit.SECONDS))
            }
        }
        val worker = thread { if (blockNextRead) test.policy.cycle() else test.car.changed() }
        try {
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            test.active.set(false)
        } finally {
            resume.countDown()
            worker.join(5_000)
        }
        assertFalse(worker.isAlive)
        assertEquals(if (blockNextRead) emptyList<Int>() else listOf(THEME_DARK), test.car.writes)
        assertEquals(listOf(ThemeMode.LIGHT), test.modes)
        test.policy.close()
        test.advance(10_000)
        assertTrue(test.errors.isEmpty())
    }

    @Test
    fun stopDuringExecutionReadPreventsWrite() {
        assertStopDuringRead(true)
    }

    @Test
    fun delayedConfirmationAtDeadlineFailsBeforeReading() {
        val test = Harness()
        test.start(THEME_LIGHT)
        test.policy.cycle()
        test.car.value = THEME_DARK
        var reads = 0
        test.car.beforeRead = { reads++ }
        test.now = 3_000
        test.car.changed()
        assertEquals(0, reads)
        assertEquals(1, test.errors.size)
        assertEquals(listOf(ThemeMode.LIGHT), test.modes)
    }

    @Test
    fun readbackReturningAtDeadlineCannotConfirmEvenWhenGetStartedInTime() {
        val test = Harness()
        test.start(THEME_LIGHT)
        test.policy.cycle()
        test.car.value = THEME_DARK
        test.now = 2_999
        test.car.beforeRead = { test.now = 3_000 }
        test.car.changed()
        assertEquals(1, test.errors.size)
        assertEquals(listOf(ThemeMode.LIGHT), test.modes)
        test.car.changed()
        assertEquals(1, test.errors.size)
    }

    @Test
    fun confirmationImmediatelyBeforeDeadlineSucceedsOnceAndInvalidatesPoll() {
        val test = Harness()
        test.start(THEME_LIGHT)
        test.policy.cycle()
        test.car.value = THEME_DARK
        test.now = 2_999
        test.car.changed()
        test.car.changed()
        test.advance(5_000)
        assertEquals(listOf(ThemeMode.LIGHT, ThemeMode.DARK), test.modes)
        assertEquals(listOf(THEME_DARK), test.car.writes)
        assertTrue(test.errors.isEmpty())
    }

    @Test
    fun deadlineStartsAfterSetReturnsRatherThanBeforeExecution() {
        val test = Harness()
        test.start(THEME_LIGHT)
        test.car.beforeWrite = { test.now = 5_000 }
        test.policy.cycle()
        test.advance(2_900)
        assertTrue(test.errors.isEmpty())
        test.advance(100)
        assertEquals(1, test.errors.size)
        assertEquals(8_000L, test.now)
    }

    @Test
    fun readFailureAfterStopIsSuppressedWithoutPublishingOrWriting() {
        val test = Harness()
        test.start(THEME_LIGHT)
        test.car.beforeRead = { test.active.set(false) }
        test.car.readFailure = SecurityException("late GET")
        test.policy.cycle()
        assertTrue(test.errors.isEmpty())
        assertTrue(test.car.writes.isEmpty())
        assertEquals(listOf(ThemeMode.LIGHT), test.modes)
        test.policy.close()
        assertEquals(1, test.car.closes)
    }

    private class Harness {
        val active = AtomicBoolean(true)
        val car = FakeConnection()
        val modes = mutableListOf<ThemeMode>()
        val errors = mutableListOf<Throwable>()
        var now = 0L
        private var sequence = 0
        private val tasks = PriorityQueue(compareBy<Task> { it.at }.thenBy { it.sequence })
        val policy =
            ThemePolicy(
                car,
                schedule = { delay, action -> tasks += Task(now + delay, sequence++, action) },
                publish = { modes += it },
                failure = { errors += it },
                active = { active.get() },
                now = { now },
            )

        fun start(value: Int) {
            car.value = value
            policy.start()
            car.ready()
        }

        fun advance(duration: Long) {
            val end = now + duration
            while (tasks.isNotEmpty() && tasks.peek()!!.at <= end) {
                val task = tasks.remove()
                now = maxOf(now, task.at)
                task.action()
            }
            now = end
        }
    }

    private data class Task(
        val at: Long,
        val sequence: Int,
        val action: () -> Unit,
    )

    private class FakeConnection : ThemeConnection {
        var value = THEME_AUTO
        var opens = 0
        var closes = 0
        var beforeRead: () -> Unit = {}
        var beforeWrite: () -> Unit = {}
        var readFailure: Exception? = null
        var writeFailure: Exception? = null
        val writes = mutableListOf<Int>()
        lateinit var ready: () -> Unit
        lateinit var changed: () -> Unit
        lateinit var disconnected: () -> Unit
        lateinit var failed: (Throwable) -> Unit

        override fun open(
            connected: () -> Unit,
            changed: () -> Unit,
            disconnected: () -> Unit,
            failed: (Throwable) -> Unit,
        ) {
            opens++
            ready = connected
            this.changed = changed
            this.disconnected = disconnected
            this.failed = failed
        }

        override fun read(): Int {
            beforeRead()
            readFailure?.let { throw it }
            return value
        }

        override fun write(value: Int) {
            beforeWrite()
            writeFailure?.let { throw it }
            writes += value
        }

        override fun close() {
            closes++
        }
    }
}
