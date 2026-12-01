package app.coon.feature.settings.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Delayed
import java.util.concurrent.FutureTask
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit

class WifiBootJobRunTest {
    @After
    fun resetOverride() {
        WifiBootJobRun.resetEnabledOverride()
    }

    @Test
    fun overrideWinsOverStalePreferenceAndReenableCanBeConfirmed() {
        val fixture = Fixture()
        WifiBootJobRun.setEnabled(false)
        assertFalse(fixture.run.enabled { true })
        WifiBootJobRun.setEnabled(true)
        assertTrue(fixture.run.enabled { false })
        fixture.run.stop()
    }

    @Test
    fun optOutDuringPreferenceReadPreventsEnableEffect() {
        val fixture = Fixture()
        assertFalse(
            fixture.run.enabled {
                WifiBootJobRun.setEnabled(false)
                true
            },
        )
        var effects = 0
        assertFalse(
            fixture.run.enableWifi {
                effects++
                true
            },
        )
        assertEquals(0, effects)
        fixture.run.stop()
    }

    @Test
    fun retryOutlivesReceiverAndShutsDownAfterFiveAttemptsAndConfirmationGrace() {
        val fixture = Fixture()
        fixture.run.start()
        fixture.worker.next()
        assertEquals(1, fixture.attempts)
        assertFalse(fixture.worker.isShutdown)
        fixture.worker.advanceBy(WifiBootEnabler.RETRY_DELAYS_MS.sum())
        assertEquals(5, fixture.attempts)
        assertFalse(fixture.worker.isShutdown)
        assertTrue(fixture.main.isEmpty())
        fixture.worker.advanceBy(WifiBootEnabler.FINAL_CONFIRMATION_GRACE_MS - 1)
        assertFalse(fixture.worker.isShutdown)
        fixture.worker.advanceBy(1)
        assertEquals(5, fixture.attempts)
        assertEquals(48_500L, fixture.elapsedMs)
        assertTrue(fixture.worker.isShutdown)
        assertEquals(0, fixture.finished)
        fixture.main.removeAt(0)()
        assertEquals(1, fixture.finished)
    }

    @Test
    fun firmwareBootAfterLongSuspendRunsRetriesWithinItsOwnWindow() {
        val fixture =
            Fixture().apply {
                receivedElapsedMs = 147_551_000L
                elapsedMs = receivedElapsedMs + 2000L
            }
        fixture.run.start()
        fixture.worker.next()
        assertEquals(1, fixture.attempts)
        fixture.elapsedMs += WifiBootEnabler.BOOT_WINDOW_MS
        fixture.worker.next()
        assertEquals(1, fixture.attempts)
        assertTrue(fixture.worker.isShutdown)
        fixture.main.removeAt(0)()
        assertEquals(1, fixture.finished)
    }

    @Test
    fun stopBeforeInitializationSkipsDependenciesAndCompletion() {
        val fixture = Fixture()
        fixture.run.start()
        fixture.run.stop()
        fixture.worker.next()
        assertEquals(0, fixture.initialized)
        assertEquals(0, fixture.finished)
        assertTrue(fixture.worker.isShutdown)
    }

    @Test
    fun stopCancelsRetryAndNeverFinishesJob() {
        val fixture = Fixture()
        fixture.run.start()
        fixture.worker.next()
        fixture.run.stop()
        fixture.worker.next()
        assertEquals(1, fixture.attempts)
        assertTrue(fixture.worker.pending.isEmpty())
        assertTrue(fixture.main.isEmpty())
    }

    @Test
    fun stoppedRunCannotFinishReplacementFromQueuedMainCallback() {
        val old = Fixture().apply { enabled = false }
        old.run.start()
        old.worker.next()
        old.run.stop()
        val replacement = Fixture()
        replacement.run.start()
        old.main.removeAt(0)()
        assertEquals(0, old.finished)
        assertTrue(replacement.run.isActive)
        replacement.run.stop()
    }

    @Test
    fun errorShutsDownAndFinishesOnce() {
        val fixture = Fixture().apply { failInitialization = true }
        fixture.run.start()
        fixture.worker.next()
        assertEquals(1, fixture.errors)
        assertTrue(fixture.worker.isShutdown)
        fixture.run.settle()
        assertEquals(1, fixture.main.size)
        fixture.main.removeAt(0)()
        assertEquals(1, fixture.finished)
    }

    @Test
    fun disablingPreferenceDuringRetryStopsWithoutAnotherEnable() {
        val fixture = Fixture()
        fixture.run.start()
        fixture.worker.next()
        fixture.enabled = false
        fixture.worker.next()
        assertEquals(1, fixture.attempts)
        assertTrue(fixture.worker.isShutdown)
        fixture.main.removeAt(0)()
        assertEquals(1, fixture.finished)
    }

    private class Fixture {
        var elapsedMs = 0L
        val worker = Worker(now = { elapsedMs }, advanceTo = { elapsedMs = it })
        val main = mutableListOf<() -> Unit>()
        var attempts = 0
        var initialized = 0
        var finished = 0
        var errors = 0
        var enabled = true
        var failInitialization = false
        var receivedElapsedMs = 0L
        val run =
            WifiBootJobRun(
                worker = worker,
                postMain = { main.add(it) },
                createEnabler = { owner ->
                    initialized++
                    check(!failInitialization)
                    WifiBootEnabler(
                        enabled = { owner.enabled { enabled } },
                        wifiEnabled = { false },
                        enableWifi = {
                            owner.enableWifi {
                                attempts++
                                false
                            }
                        },
                        elapsedRealtime = { elapsedMs },
                        bootReceivedElapsedMs = receivedElapsedMs,
                        schedule = owner::schedule,
                        onSettled = owner::settle,
                    )
                },
                onFinished = { finished++ },
                onError = { errors++ },
            )
    }

    private class Worker(
        private val now: () -> Long,
        private val advanceTo: (Long) -> Unit,
    ) : ScheduledThreadPoolExecutor(1) {
        val pending = mutableListOf<Task>()

        override fun schedule(
            command: Runnable,
            delay: Long,
            unit: TimeUnit,
        ): ScheduledFuture<*> = Task(command, now() + unit.toMillis(delay)).also { pending.add(it) }

        override fun shutdownNow(): MutableList<Runnable> {
            pending.forEach { it.cancel(false) }
            return super.shutdownNow()
        }

        fun next() {
            val task = pending.removeAt(0)
            advanceTo(maxOf(now(), task.dueElapsedMs))
            task.run()
        }

        fun advanceBy(durationMs: Long) {
            val target = now() + durationMs
            var callbacks = 0
            while (pending.isNotEmpty() && pending.first().dueElapsedMs <= target) {
                check(++callbacks <= 1000)
                next()
            }
            advanceTo(target)
        }
    }

    private class Task(
        runnable: Runnable,
        val dueElapsedMs: Long,
    ) : FutureTask<Unit>(runnable, Unit),
        ScheduledFuture<Unit> {
        override fun getDelay(unit: TimeUnit): Long = 0

        override fun compareTo(other: Delayed): Int = 0
    }
}
