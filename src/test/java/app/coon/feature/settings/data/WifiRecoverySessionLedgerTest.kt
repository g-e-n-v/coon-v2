package app.coon.feature.settings.data

import app.coon.feature.settings.data.WifiRecoverySessionPolicy.Effect
import app.coon.feature.settings.data.WifiRecoverySessionPolicy.Signal
import app.coon.feature.settings.data.WifiRecoverySessionPolicy.State
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class WifiRecoverySessionLedgerTest {
    @Test
    fun failedFirstCommitCannotPoisonCacheOrAuthorizeAndRetryActuallyCommits() {
        val fake = Fake().apply { failWrite = true }
        val ledger = fake.ledger()
        assertThrows(IllegalStateException::class.java) { fake.receive(ledger, Signal.BOOT) }
        assertEquals(null, fake.durable)
        assertFalse(ledger.withCurrent(76, 1000L) { error("Uncommitted effect") })
        fake.failWrite = false
        fake.receive(ledger, Signal.ACTIVE, 2000L)
        assertEquals(State(76, true, 2000L), fake.durable)
        assertEquals(2, fake.writes)
        assertEquals(1, fake.starts)
    }

    @Test
    fun failedShutdownRevokesAuthorizationWithoutPublishingUncommittedState() {
        val fake = Fake()
        val ledger = fake.ledger()
        fake.receive(ledger, Signal.ACTIVE)
        fake.failWrite = true
        assertThrows(IllegalStateException::class.java) { fake.receive(ledger, Signal.INACTIVE, 2000L) }
        assertEquals(State(76, true, 1000L), fake.durable)
        assertFalse(ledger.isCurrent(76, 1000L))
        assertFalse(ledger.withCurrent(76, 1000L) { error("Invalidated effect") })
        assertEquals(0, fake.cancels)
        fake.failWrite = false
        fake.receive(ledger, Signal.INACTIVE, 2000L)
        assertEquals(State(76, false, 1000L), fake.durable)
        assertEquals(1, fake.cancels)
    }

    @Test
    fun failedCompletionStaysPendingAndCannotAuthorizeUntilDurableRetry() {
        val fake = Fake()
        val ledger = fake.ledger()
        fake.receive(ledger, Signal.BOOT)
        fake.failWrite = true
        assertFalse(ledger.complete(76, 1000L))
        assertEquals(State(76, true, 1000L), fake.durable)
        assertFalse(ledger.isCurrent(76, 1000L))
        fake.failWrite = false
        fake.receive(ledger, Signal.BOOT, 2000L)
        assertTrue(ledger.complete(76, 1000L))
        assertTrue(fake.durable!!.completed)
        assertFalse(ledger.isCurrent(76, 1000L))
    }

    @Test
    fun corruptedOrUnreadableStorageNeverAuthorizesOrStarts() {
        var writes = 0
        val ledger =
            WifiRecoverySessionLedger(
                { throw IOException("Unreadable") },
                {
                    writes++
                    true
                },
                { 1000L },
            )
        assertThrows(IOException::class.java) { ledger.withCurrent(76, 1000L) { error("Unreadable effect") } }
        assertThrows(IOException::class.java) { ledger.receive(Signal.BOOT, 76, 1000L, { error("Unreadable start") }, {}) }
        assertEquals(0, writes)
    }

    @Test
    fun cacheLoadsOnceAndOnlyPublishesAcknowledgedWrites() {
        val fake = Fake().apply { durable = State(76, true, 1000L) }
        val ledger = fake.ledger()
        repeat(20) { assertTrue(ledger.isCurrent(76, 1000L)) }
        assertEquals(1, fake.reads)
        assertTrue(ledger.withCurrent(76, 1000L) { true })
        assertEquals(fake.durable, ledger.snapshot())
        assertEquals(1, fake.reads)
    }

    @Test
    fun reconstructionResumesAttemptsAndBackoffWithoutResettingDeadline() {
        val fake = Fake()
        fake.receive(fake.ledger(), Signal.BOOT)
        assertTrue(fake.ledger().withCurrent(76, 1000L) { true })
        assertEquals(1, fake.durable!!.attempts)
        assertEquals(1000L, fake.durable!!.lastRequestElapsedMs)
        fake.now = 2999L
        assertFalse(fake.ledger().withCurrent(76, 1000L) { error("Early effect") })
        fake.now = 3000L
        assertTrue(fake.ledger().withCurrent(76, 1000L) { true })
        assertEquals(2, fake.durable!!.attempts)
        assertEquals(1000L, fake.durable!!.startElapsedMs)
    }

    @Test
    fun rejectedAndThrownActionsStillConsumeDurablyReservedAttempts() {
        val fake = Fake().apply { durable = State(76, true, 1000L) }
        val ledger = fake.ledger()
        assertFalse(ledger.withCurrent(76, 1000L) { false })
        fake.now = 3000L
        assertThrows(IOException::class.java) { ledger.withCurrent(76, 1000L) { throw IOException() } }
        assertEquals(2, fake.durable!!.attempts)
        fake.now = 7500L
        assertTrue(fake.ledger().withCurrent(76, 1000L) { true })
        assertEquals(3, fake.durable!!.attempts)
    }

    @Test
    fun failedReservationNeverCallsActionAndCannotPoisonAttempts() {
        val fake =
            Fake().apply {
                durable = State(76, true, 1000L)
                failWrite = true
            }
        val ledger = fake.ledger()
        assertFalse(ledger.withCurrent(76, 1000L) { error("Failed reservation effect") })
        assertEquals(0, fake.durable!!.attempts)
        assertFalse(ledger.isCurrent(76, 1000L))
    }

    @Test
    fun fifthAttemptAllowsObservationButNoSixthRequestAndHasBoundedGrace() {
        val fake = Fake().apply { durable = State(76, true, 1000L) }
        for (time in listOf(1000L, 3000L, 7500L, 16_500L, 34_500L)) {
            fake.now = time
            assertTrue(fake.ledger().withCurrent(76, 1000L) { true })
        }
        fake.now = 49_499L
        assertTrue(fake.ledger().isCurrent(76, 1000L))
        assertFalse(fake.ledger().withCurrent(76, 1000L) { error("Sixth effect") })
        fake.now = 49_500L
        assertFalse(fake.ledger().isCurrent(76, 1000L))
        assertEquals(5, fake.durable!!.attempts)
    }

    @Test
    fun deadlineIsRecheckedAfterReservationImmediatelyBeforeAction() {
        val fake =
            Fake().apply {
                durable = State(76, true, 1000L)
                now = 300_999L
                afterWrite = { now = 301_000L }
            }
        assertFalse(fake.ledger().withCurrent(76, 1000L) { error("Expired effect") })
        assertEquals(1, fake.durable!!.attempts)
    }

    @Test
    fun exactDeadlineRollbackAndWrongIdentityRejectWithoutWrite() {
        val fake = Fake().apply { durable = State(76, true, 1000L) }
        val ledger = fake.ledger()
        fake.now = 301_000L
        assertFalse(ledger.withCurrent(76, 1000L) { error("Deadline effect") })
        fake.now = 999L
        assertFalse(ledger.withCurrent(76, 1000L) { error("Rollback effect") })
        fake.now = 1000L
        assertFalse(ledger.withCurrent(77, 1000L) { error("Wrong boot effect") })
        assertFalse(ledger.withCurrent(76, 1001L) { error("Wrong start effect") })
        assertEquals(0, fake.writes)
    }

    @Test
    fun staleOrStoppedCompletionCannotAffectReplacementAndCompletedIdentityNeverStartsAgain() {
        val fake = Fake()
        val ledger = fake.ledger()
        fake.receive(ledger, Signal.BOOT)
        assertFalse(ledger.complete(76, 1000L) { false })
        assertFalse(fake.durable!!.completed)
        fake.receive(ledger, Signal.INACTIVE, 2000L)
        assertFalse(ledger.complete(76, 1000L))
        fake.receive(ledger, Signal.ACTIVE, 3000L)
        assertFalse(ledger.complete(76, 1000L))
        assertFalse(fake.durable!!.completed)
        assertTrue(ledger.complete(76, 3000L))
        fake.receive(fake.ledger(), Signal.BOOT, 4000L)
        assertEquals(2, fake.starts)
        assertEquals(State(76, true, 3000L, completed = true), fake.durable)
    }

    @Test
    fun invalidationBetweenTokenCheckAndEffectEntryPreventsEveryRadioEffect() {
        val fake = Fake()
        val ledger = fake.ledger()
        fake.receive(ledger, Signal.BOOT)
        val checked = CountDownLatch(1)
        val invalidated = CountDownLatch(1)
        val worker = Executors.newSingleThreadExecutor()
        try {
            val effect =
                worker.submit<Boolean> {
                    assertTrue(ledger.isCurrent(76, 1000L))
                    checked.countDown()
                    assertTrue(invalidated.await(5, TimeUnit.SECONDS))
                    ledger.withCurrent(76, 1000L) { error("Stale effect") }
                }
            assertTrue(checked.await(5, TimeUnit.SECONDS))
            fake.receive(ledger, Signal.INACTIVE, 2000L)
            fake.receive(ledger, Signal.ACTIVE, 3000L)
            invalidated.countDown()
            assertFalse(effect.get(5, TimeUnit.SECONDS))
            assertEquals(0, fake.durable!!.attempts)
        } finally {
            invalidated.countDown()
            worker.shutdownNow()
        }
    }

    @Test
    fun inFlightEffectFinishesBeforeShutdownInvalidationAndCancelLinearize() {
        val fake = Fake()
        val ledger = fake.ledger()
        fake.receive(ledger, Signal.BOOT)
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val shutdownQueued = CountDownLatch(1)
        val worker = Executors.newFixedThreadPool(2)
        val events = mutableListOf<String>()
        try {
            val effect =
                worker.submit<Boolean> {
                    ledger.withCurrent(76, 1000L) {
                        entered.countDown()
                        assertTrue(release.await(5, TimeUnit.SECONDS))
                        events.add("effect")
                        true
                    }
                }
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            val shutdown =
                worker.submit {
                    shutdownQueued.countDown()
                    ledger.receive(Signal.INACTIVE, 76, 2000L, { error("Shutdown start") }) {
                        assertFalse(ledger.isCurrent(76, 1000L))
                        events.add("cancel")
                    }
                }
            assertTrue(shutdownQueued.await(5, TimeUnit.SECONDS))
            release.countDown()
            assertTrue(effect.get(5, TimeUnit.SECONDS))
            shutdown.get(5, TimeUnit.SECONDS)
            assertEquals(listOf("effect", "cancel"), events)
            assertFalse(ledger.withCurrent(76, 1000L) { error("Post-shutdown effect") })
        } finally {
            release.countDown()
            worker.shutdownNow()
        }
    }

    @Test
    fun stopFenceBlocksDuplicateQueuedAheadOfDurableCompletion() {
        val fake = Fake().apply { durable = State(76, true, 1000L) }
        val ledger = fake.ledger()
        assertTrue(ledger.isCurrent(76, 1000L))
        fake.stopped = true
        fake.receive(ledger, Signal.ACTIVE, 2000L)
        assertEquals(0, fake.starts)
        assertFalse(ledger.isCurrent(76, 1000L))
        assertFalse(ledger.withCurrent(76, 1000L) { error("Stopped effect") })
        assertEquals(0, fake.writes)
        assertTrue(ledger.complete(76, 1000L))
        assertTrue(fake.durable!!.completed)
        fake.stopped = false
        fake.receive(fake.ledger(), Signal.BOOT, 3000L)
        assertEquals(0, fake.starts)
    }

    @Test
    fun stopFencePublishedDuringReservationPreventsRadioAction() {
        val fake = Fake().apply { durable = State(76, true, 1000L) }
        fake.afterWrite = { fake.stopped = true }
        assertFalse(fake.ledger().withCurrent(76, 1000L) { error("Stopped during commit effect") })
        assertEquals(1, fake.durable!!.attempts)
    }

    @Test
    fun reconstructedPendingSessionRetriesStartWithoutWritingOrMovingDeadline() {
        val fake = Fake()
        fake.receive(fake.ledger(), Signal.BOOT, 147_551_000L)
        val restored = fake.ledger()
        for (signal in listOf(Signal.BOOT, Signal.ACTIVE)) {
            assertEquals(Effect.NONE, fake.receive(restored, signal, 147_600_000L).effect)
        }
        assertEquals(State(76, true, 147_551_000L), fake.durable)
        assertEquals(listOf("write", "start", "start", "start"), fake.events)
    }

    @Test
    fun shutdownCommitsBeforeCancelAndWakeCommitsBeforeStartingNewSession() {
        val fake = Fake()
        val ledger = fake.ledger()
        fake.receive(ledger, Signal.ACTIVE)
        assertEquals(Effect.CANCEL, fake.receive(ledger, Signal.INACTIVE, 2000L).effect)
        assertEquals(State(76, false, 1000L), fake.durable)
        assertEquals(Effect.START, fake.receive(ledger, Signal.ACTIVE, 3000L).effect)
        assertEquals(State(76, true, 3000L), fake.durable)
        assertEquals(listOf("write", "start", "write", "cancel", "write", "start"), fake.events)
    }

    @Test
    fun repeatedShutdownCancelsWithoutRewritingUnchangedState() {
        val fake = Fake().apply { durable = State(76, false, 1000L) }
        fake.receive(fake.ledger(), Signal.INACTIVE, 2000L)
        assertEquals(listOf("cancel"), fake.events)
    }

    @Test
    fun failedCommitThrowsWithoutStartingOrCancelling() {
        for (signal in listOf(Signal.BOOT, Signal.INACTIVE)) {
            val fake = Fake().apply { failWrite = true }
            assertThrows(IllegalStateException::class.java) { fake.receive(fake.ledger(), signal, 1000L) }
            assertEquals(null, fake.durable)
            assertEquals(listOf("write"), fake.events)
        }
    }

    @Test
    fun interruptedOldJobChecksDurableActiveAndIdentityBeforeRetrying() {
        val fake = Fake()
        val ledger = fake.ledger()
        val old = fake.receive(ledger, Signal.ACTIVE).state
        val retries = mutableListOf<() -> Unit>()
        var attempts = 0
        var settled = 0

        fun oldJob() =
            WifiBootEnabler(
                enabled = { fake.durable?.active == true && fake.durable == old },
                wifiEnabled = { false },
                enableWifi = {
                    attempts++
                    false
                },
                elapsedRealtime = { 1500L },
                bootReceivedElapsedMs = old.startElapsedMs,
                schedule = { _, action -> retries.add(action) },
                onSettled = { settled++ },
            )
        val interrupted = oldJob()
        interrupted.start()
        assertEquals(1, attempts)
        fake.receive(ledger, Signal.INACTIVE, 2000L)
        retries.removeAt(0)()
        assertEquals(1, settled)
        fake.receive(ledger, Signal.ACTIVE, 3000L)
        oldJob().start()
        assertEquals(2, settled)
        assertEquals(1, attempts)
        assertEquals(0, retries.size)
    }

    @Test
    fun rejectedStartRetriesSameCommittedIdentityOnDuplicate() {
        val fake = Fake().apply { schedulingAccepted = false }
        assertThrows(IllegalStateException::class.java) { fake.receive(fake.ledger(), Signal.BOOT, 1000L) }
        fake.schedulingAccepted = true
        assertEquals(Effect.NONE, fake.receive(fake.ledger(), Signal.ACTIVE, 2000L).effect)
        assertEquals(State(76, true, 1000L), fake.durable)
        assertEquals(listOf("write", "start", "start"), fake.events)
    }

    @Test
    fun thrownStartLeavesCommittedPendingIdentityForReconstruction() {
        val fake = Fake().apply { schedulingError = IllegalArgumentException() }
        assertThrows(IllegalArgumentException::class.java) { fake.receive(fake.ledger(), Signal.ACTIVE, 1000L) }
        fake.schedulingError = null
        fake.receive(fake.ledger(), Signal.BOOT, 2000L)
        assertEquals(State(76, true, 1000L), fake.durable)
        assertEquals(listOf("write", "start", "start"), fake.events)
    }

    @Test
    fun committedPendingWithoutAnyStartRetriesAfterProcessDeath() {
        val fake = Fake().apply { durable = State(76, true, 1000L) }
        fake.receive(fake.ledger(), Signal.BOOT, 2000L)
        assertEquals(State(76, true, 1000L), fake.durable)
        assertEquals(listOf("start"), fake.events)
    }

    @Test
    fun completedSessionNeverRestartsInsideCoalescingWindow() {
        val fake = Fake().apply { durable = State(76, true, 1000L, completed = true) }
        for (signal in listOf(Signal.BOOT, Signal.ACTIVE)) {
            assertEquals(Effect.NONE, fake.receive(fake.ledger(), signal, 2000L).effect)
        }
        assertEquals(emptyList<String>(), fake.events)
    }

    private class Fake {
        var durable: State? = null
        var now = 1000L
        var failWrite = false
        var stopped = false
        var reads = 0
        var writes = 0
        var starts = 0
        var cancels = 0
        var schedulingAccepted = true
        var schedulingError: Exception? = null
        var afterWrite: () -> Unit = {}
        val events = mutableListOf<String>()

        fun ledger() =
            WifiRecoverySessionLedger(
                readState = {
                    reads++
                    durable
                },
                writeState = {
                    writes++
                    events.add("write")
                    if (!failWrite) durable = it
                    afterWrite()
                    !failWrite
                },
                elapsedRealtime = { now },
                stopped = { _, _ -> stopped },
            )

        fun receive(
            ledger: WifiRecoverySessionLedger,
            signal: Signal,
            receivedElapsedMs: Long = 1000L,
        ) = ledger.receive(
            signal,
            76,
            receivedElapsedMs,
            {
                starts++
                events.add("start")
                schedulingError?.let { error -> throw error }
                schedulingAccepted
            },
        ) {
            cancels++
            events.add("cancel")
        }
    }
}
