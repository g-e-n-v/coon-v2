package app.coon.core.data.datasource.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionRuntimeTest {
    private class Task(
        val delay: Long,
        val action: () -> Unit,
    ) {
        var cancelled = false
    }

    private class Harness(
        shutdown: () -> Unit = {},
    ) {
        val workers = mutableListOf<() -> Unit>()
        val main = mutableListOf<() -> Unit>()
        var drains = 0
        var shutdowns = 0
        val scheduled = mutableListOf<Task>()
        val runtime =
            SessionRuntime(
                executeWorker = workers::add,
                postMain = main::add,
                drainMain = {
                    drains++
                    main.clear()
                },
                scheduleDelayed = { delay, action ->
                    val task = Task(delay, action)
                    scheduled += task
                    { task.cancelled = true }
                },
                shutdownWorker = {
                    shutdowns++
                    shutdown()
                },
            )
    }

    @Test
    fun dispatchRunsActionOnWorkerWhileActiveAndRefusesAfterClose() {
        val harness = Harness()
        var ran = false
        assertTrue(harness.runtime.dispatch { ran = true })
        assertFalse(ran)
        harness.workers.single()()
        assertTrue(ran)
        harness.runtime.close {}
        assertFalse(harness.runtime.dispatch {})
        assertEquals(2, harness.workers.size)
    }

    @Test
    fun queuedWorkDoesNotRunAfterClose() {
        val harness = Harness()
        var ran = false
        harness.runtime.dispatch { ran = true }
        harness.runtime.close {}
        harness.workers.forEach { it() }
        assertFalse(ran)
    }

    @Test
    fun postDeliversWhileActiveAndDrainsAndRefusesAfterClose() {
        val harness = Harness()
        var delivered = 0
        harness.runtime.post { delivered++ }
        harness.main.single()()
        assertEquals(1, delivered)
        harness.runtime.post { delivered++ }
        harness.runtime.close {}
        assertEquals(1, harness.drains)
        assertEquals(0, harness.main.size)
        harness.runtime.post { delivered++ }
        assertEquals(0, harness.main.size)
        assertEquals(1, delivered)
    }

    @Test
    fun scheduledActionIsGuardedByAliveAndCancelStopsIt() {
        val harness = Harness()
        var ran = false
        val cancel = harness.runtime.schedule(100L) { ran = true }
        val task = harness.scheduled.single()
        assertEquals(100L, task.delay)
        cancel()
        assertTrue(task.cancelled)
        harness.runtime.close {}
        task.action()
        assertFalse(ran)
    }

    @Test
    fun closeRunsFinalizeOnWorkerThenShutsDownAndIsIdempotent() {
        val harness = Harness()
        var finalized = 0
        harness.runtime.close { finalized++ }
        assertEquals(1, harness.drains)
        assertEquals(0, harness.shutdowns)
        harness.workers.single()()
        assertEquals(1, finalized)
        assertEquals(1, harness.shutdowns)
        harness.runtime.close { finalized++ }
        assertEquals(1, harness.workers.size)
        assertEquals(1, harness.drains)
    }

    @Test
    fun cleanupSurvivesCloseAndRunsBeforeFinalizeAndCompletion() {
        val harness = Harness()
        val events = mutableListOf<String>()
        harness.runtime.dispatch { events += "ordinary" }
        assertTrue(harness.runtime.dispatchCleanup { events += "cleanup" })
        harness.runtime.close(
            finalize = { events += "finalize" },
            onClosed = { failure ->
                assertNull(failure)
                assertEquals(1, harness.shutdowns)
                events += "closed"
            },
        )
        assertFalse(harness.runtime.isActive)
        assertFalse(harness.runtime.dispatchCleanup { events += "late cleanup" })
        assertEquals(emptyList<String>(), events)
        harness.workers.forEach { it() }
        assertEquals(listOf("cleanup", "finalize"), events)
        assertEquals(1, harness.main.size)
        harness.main.single()()
        assertEquals(listOf("cleanup", "finalize", "closed"), events)
    }

    @Test
    fun cleanupFailureIsReportedToCompletionAfterRemainingCleanupAndFinalize() {
        val harness = Harness()
        val failure = IllegalStateException("cleanup failed")
        val events = mutableListOf<String>()
        var completed = false
        harness.runtime.dispatchCleanup { throw failure }
        harness.runtime.dispatchCleanup { events += "cleanup" }
        harness.runtime.close(
            finalize = { events += "finalize" },
            onClosed = {
                assertSame(failure, it)
                completed = true
            },
        )
        assertThrows(IllegalStateException::class.java) { harness.workers.first()() }
        harness.workers.drop(1).forEach { it() }
        assertEquals(listOf("cleanup", "finalize"), events)
        assertEquals(1, harness.shutdowns)
        assertFalse(completed)
        harness.main.single()()
        assertTrue(completed)
    }

    @Test
    fun finalizeAndShutdownFailuresReachCompletionWithSuppressedErrors() {
        val failure = IllegalStateException("finalize failed")
        val shutdownFailure = IllegalArgumentException("shutdown failed")
        val harness = Harness(shutdown = { throw shutdownFailure })
        var completed = false
        harness.runtime.close(
            finalize = { throw failure },
            onClosed = {
                assertSame(failure, it)
                assertEquals(listOf(shutdownFailure), it?.suppressed?.toList())
                completed = true
            },
        )
        harness.workers.single()()
        assertEquals(1, harness.shutdowns)
        assertFalse(completed)
        harness.main.single()()
        assertTrue(completed)
    }

    @Test
    fun repeatedCloseDoesNotDrainQueuedCompletionOrCompleteTwice() {
        val harness = Harness()
        var completions = 0
        harness.runtime.close(finalize = {}, onClosed = { completions++ })
        harness.workers.single()()
        harness.runtime.close(finalize = {}, onClosed = { completions++ })
        assertEquals(1, harness.drains)
        assertEquals(1, harness.main.size)
        harness.main.single()()
        assertEquals(1, completions)
    }

    @Test
    fun finalizeFailureStillShutsDownWorker() {
        val harness = Harness()
        harness.runtime.close { error("cleanup failed") }
        val queued = harness.workers.single()
        queued()
        assertEquals(1, harness.shutdowns)
        assertThrows(IllegalStateException::class.java) { harness.main.single()() }
    }
}
