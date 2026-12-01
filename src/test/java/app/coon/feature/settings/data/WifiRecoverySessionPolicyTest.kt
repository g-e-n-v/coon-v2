package app.coon.feature.settings.data

import app.coon.feature.settings.data.WifiRecoverySessionPolicy.Effect
import app.coon.feature.settings.data.WifiRecoverySessionPolicy.Signal
import app.coon.feature.settings.data.WifiRecoverySessionPolicy.State
import org.junit.Assert.assertEquals
import org.junit.Test

class WifiRecoverySessionPolicyTest {
    private val policy = WifiRecoverySessionPolicy()

    @Test
    fun firstBootStartsAtReceivedTimestampEvenAtLongKernelUptime() {
        val decision = policy.transition(null, Signal.BOOT, 76, 147_551_000L)

        assertEquals(State(76, true, 147_551_000L), decision.state)
        assertEquals(Effect.START, decision.effect)
    }

    @Test
    fun firstActiveObservationStartsSession() {
        val decision = policy.transition(null, Signal.ACTIVE, 76, 1000L)

        assertEquals(State(76, true, 1000L), decision.state)
        assertEquals(Effect.START, decision.effect)
    }

    @Test
    fun duplicateActiveAndBootInsideWindowNeverMoveSessionStartOrRestartBudget() {
        val state = State(76, true, 1000L)

        for (signal in listOf(Signal.ACTIVE, Signal.BOOT)) {
            val decision = policy.transition(state, signal, 76, 1000L + WifiBootEnabler.BOOT_WINDOW_MS - 1L)

            assertEquals(state, decision.state)
            assertEquals(Effect.NONE, decision.effect)
        }
    }

    @Test
    fun staleActiveLedgerAfterProcessDeathAndMissedShutdownAllowsBootAndActive() {
        val original = policy.transition(null, Signal.ACTIVE, 76, 147_551_000L).state
        val restored = State(original.bootCount, original.active, original.startElapsedMs)
        val received = original.startElapsedMs + 3_600_000L

        for (signal in listOf(Signal.BOOT, Signal.ACTIVE)) {
            val decision = WifiRecoverySessionPolicy().transition(restored, signal, 76, received)

            assertEquals(State(76, true, received), decision.state)
            assertEquals(Effect.START, decision.effect)
        }
    }

    @Test
    fun exactWindowBoundaryAllowsNewBootAndActive() {
        val state = State(76, true, 1000L)
        val boundary = state.startElapsedMs + WifiBootEnabler.BOOT_WINDOW_MS

        for (signal in listOf(Signal.BOOT, Signal.ACTIVE)) {
            val decision = policy.transition(state, signal, 76, boundary)

            assertEquals(State(76, true, boundary), decision.state)
            assertEquals(Effect.START, decision.effect)
        }
    }

    @Test
    fun repeatedDuplicatesDoNotExtendOriginalWindow() {
        val original = State(76, true, 1000L)
        var state = original
        val boundary = original.startElapsedMs + WifiBootEnabler.BOOT_WINDOW_MS

        for (received in listOf(2000L, 20_000L, boundary - 1L)) {
            for (signal in listOf(Signal.BOOT, Signal.ACTIVE)) {
                val decision = WifiRecoverySessionPolicy().transition(state, signal, 76, received)

                assertEquals(original, decision.state)
                assertEquals(Effect.NONE, decision.effect)
                state = decision.state
            }
        }
        val decision = policy.transition(state, Signal.BOOT, 76, boundary)

        assertEquals(State(76, true, boundary), decision.state)
        assertEquals(Effect.START, decision.effect)
    }

    @Test
    fun reconstructedPolicyDeduplicatesCompletedSessionFromDurableState() {
        val first = policy.transition(null, Signal.ACTIVE, 76, 1000L)
        val restored = State(first.state.bootCount, first.state.active, first.state.startElapsedMs, completed = true)
        val decision = WifiRecoverySessionPolicy().transition(restored, Signal.BOOT, 76, 50_000L)

        assertEquals(restored, decision.state)
        assertEquals(Effect.NONE, decision.effect)
    }

    @Test
    fun duplicateAndShutdownPreserveDurableRequestBudgetWhileNewSessionResetsIt() {
        val state = State(76, true, 1000L, completed = true, attempts = 3, lastRequestElapsedMs = 8000L)
        assertEquals(state, policy.transition(state, Signal.ACTIVE, 76, 9000L).state)
        val inactive = policy.transition(state, Signal.INACTIVE, 76, 10_000L).state
        assertEquals(state.copy(active = false), inactive)
        assertEquals(State(76, true, 11_000L), policy.transition(inactive, Signal.BOOT, 76, 11_000L).state)
    }

    @Test
    fun inactiveEndsSessionAndCancelsWithoutChangingItsTimestamp() {
        val decision = policy.transition(State(76, true, 1000L), Signal.INACTIVE, 76, 2000L)

        assertEquals(State(76, false, 1000L), decision.state)
        assertEquals(Effect.CANCEL, decision.effect)
    }

    @Test
    fun repeatedInactiveDoesNotCreateSession() {
        val state = State(76, false, 1000L)
        val decision = policy.transition(state, Signal.INACTIVE, 76, 2000L)

        assertEquals(state, decision.state)
        assertEquals(Effect.CANCEL, decision.effect)
    }

    @Test
    fun activeAfterInactiveStartsExactlyOneNewSession() {
        val inactive = policy.transition(State(76, true, 1000L), Signal.INACTIVE, 76, 2000L)
        val active = policy.transition(inactive.state, Signal.ACTIVE, 76, 3000L)

        assertEquals(State(76, true, 3000L), active.state)
        assertEquals(Effect.START, active.effect)
        for (signal in listOf(Signal.BOOT, Signal.ACTIVE)) {
            val duplicate = policy.transition(active.state, signal, 76, 4000L)

            assertEquals(active.state, duplicate.state)
            assertEquals(Effect.NONE, duplicate.effect)
        }
    }

    @Test
    fun bootAfterObservedInactiveStartsAndMergesSubsequentBootAndActive() {
        val inactive = policy.transition(State(76, true, 1000L), Signal.INACTIVE, 76, 2000L)
        val boot = policy.transition(inactive.state, Signal.BOOT, 76, 3000L)

        assertEquals(State(76, true, 3000L), boot.state)
        assertEquals(Effect.START, boot.effect)
        for (signal in listOf(Signal.BOOT, Signal.ACTIVE)) {
            val duplicate = policy.transition(boot.state, signal, 76, 4000L)

            assertEquals(boot.state, duplicate.state)
            assertEquals(Effect.NONE, duplicate.effect)
        }
    }

    @Test
    fun firstInactiveObservationArmsNextActiveWithoutStarting() {
        val inactive = policy.transition(null, Signal.INACTIVE, 76, 1000L)
        val active = policy.transition(inactive.state, Signal.ACTIVE, 76, 2000L)

        assertEquals(State(76, false, 1000L), inactive.state)
        assertEquals(Effect.CANCEL, inactive.effect)
        assertEquals(State(76, true, 2000L), active.state)
        assertEquals(Effect.START, active.effect)
    }

    @Test
    fun changedBootIdentityStartsNewSessionDespiteElapsedClockReset() {
        for (signal in listOf(Signal.BOOT, Signal.ACTIVE)) {
            for (active in listOf(true, false)) {
                val decision = policy.transition(State(76, active, 900_000L), signal, 77, 1000L)

                assertEquals(State(77, true, 1000L), decision.state)
                assertEquals(Effect.START, decision.effect)
            }
        }
    }

    @Test
    fun changedBootIdentityWithInactiveCancelsAndArmsNextBoot() {
        val inactive = policy.transition(State(76, true, 900_000L), Signal.INACTIVE, 77, 1000L)
        val boot = policy.transition(inactive.state, Signal.BOOT, 77, 2000L)

        assertEquals(State(77, false, 1000L), inactive.state)
        assertEquals(Effect.CANCEL, inactive.effect)
        assertEquals(State(77, true, 2000L), boot.state)
        assertEquals(Effect.START, boot.effect)
    }

    @Test
    fun bootIdentityChangeIsNotRequiredToBeIncreasing() {
        val decision = policy.transition(State(76, true, 900_000L), Signal.BOOT, 1, 1000L)

        assertEquals(State(1, true, 1000L), decision.state)
        assertEquals(Effect.START, decision.effect)
    }

    @Test
    fun sameBootClockRollbackCancelsWithoutResettingConsumedSession() {
        val state = State(76, true, 2000L)

        for (signal in listOf(Signal.BOOT, Signal.ACTIVE)) {
            val rollback = policy.transition(state, signal, 76, 1000L)
            val later = policy.transition(rollback.state, signal, 76, 3000L)

            assertEquals(state, rollback.state)
            assertEquals(Effect.CANCEL, rollback.effect)
            assertEquals(state, later.state)
            assertEquals(Effect.NONE, later.effect)
        }
    }

    @Test
    fun rollbackWhileInactiveDoesNotConsumeNextSession() {
        val state = State(76, false, 2000L)
        val rollback = policy.transition(state, Signal.ACTIVE, 76, 1000L)
        val later = policy.transition(rollback.state, Signal.ACTIVE, 76, 3000L)

        assertEquals(state, rollback.state)
        assertEquals(Effect.CANCEL, rollback.effect)
        assertEquals(State(76, true, 3000L), later.state)
        assertEquals(Effect.START, later.effect)
    }

    @Test
    fun inactiveDuringRollbackStillCancelsAndEndsSession() {
        val decision = policy.transition(State(76, true, 2000L), Signal.INACTIVE, 76, 1000L)

        assertEquals(State(76, false, 2000L), decision.state)
        assertEquals(Effect.CANCEL, decision.effect)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeBootIdentityIsRejected() {
        policy.transition(null, Signal.BOOT, -1, 0L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeReceivedTimestampIsRejected() {
        policy.transition(null, Signal.ACTIVE, 76, -1L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativePersistedBootIdentityIsRejected() {
        State(-1, true, 0L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativePersistedTimestampIsRejected() {
        State(76, true, -1L)
    }

    @Test
    fun equalTimestampIsDuplicateNotClockRollback() {
        val state = State(76, true, 0L)
        val decision = policy.transition(state, Signal.ACTIVE, 76, 0L)

        assertEquals(state, decision.state)
        assertEquals(Effect.NONE, decision.effect)
    }
}
