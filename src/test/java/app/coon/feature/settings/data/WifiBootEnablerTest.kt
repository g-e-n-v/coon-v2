package app.coon.feature.settings.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiBootEnablerTest {
    private class Harness(
        var prefEnabled: Boolean = true,
        var wifiEnabled: Boolean = false,
        var bootElapsedMs: Long = 60_000L,
        var enableImmediately: Boolean = true,
        var requestAccepted: Boolean = true,
        val bootReceivedElapsedMs: Long = 0L,
    ) {
        var wifiReadCalls = 0
        var settledCalls = 0
        var onWifiRead: () -> Unit = {}
        var onEnable: () -> Unit = {}
        var onElapsedRealtime: () -> Unit = {}
        val requestTimes = mutableListOf<Long>()
        val scheduled = mutableListOf<Pair<Long, () -> Unit>>()
        val enableCalls: Int get() = requestTimes.size
        val enabler =
            WifiBootEnabler(
                enabled = { prefEnabled },
                wifiEnabled = {
                    wifiReadCalls++
                    onWifiRead()
                    wifiEnabled
                },
                enableWifi = {
                    requestTimes += bootElapsedMs
                    if (enableImmediately) wifiEnabled = true
                    onEnable()
                    requestAccepted
                },
                elapsedRealtime = {
                    onElapsedRealtime()
                    bootElapsedMs
                },
                bootReceivedElapsedMs = bootReceivedElapsedMs,
                schedule = { delay, action -> scheduled += bootElapsedMs + delay to action },
                onSettled = { settledCalls++ },
            )

        fun runNext() {
            val next = scheduled.removeAt(0)
            bootElapsedMs = maxOf(bootElapsedMs, next.first)
            next.second()
        }

        fun advanceBy(durationMs: Long) {
            val target = bootElapsedMs + durationMs
            var callbacks = 0
            while (scheduled.isNotEmpty() && scheduled.first().first <= target) {
                check(++callbacks <= 1000)
                runNext()
            }
            bootElapsedMs = target
        }
    }

    @Test
    fun disabledPrefSettlesWithoutTouchingWifi() {
        val harness = Harness(prefEnabled = false)
        harness.enabler.start()
        assertEquals(0, harness.enableCalls)
        assertEquals(0, harness.wifiReadCalls)
        assertEquals(1, harness.settledCalls)
        assertTrue(harness.scheduled.isEmpty())
    }

    @Test
    fun firmwareBootBroadcastAfterSuspendEnablesWifi() {
        val harness = Harness(bootElapsedMs = 147_551_000L, bootReceivedElapsedMs = 147_551_000L)
        harness.enabler.start()
        assertEquals(1, harness.enableCalls)
        assertTrue(harness.wifiEnabled)
        assertEquals(0, harness.settledCalls)
        harness.advanceBy(10_000L)
        assertEquals(1, harness.settledCalls)
    }

    @Test
    fun delayedJobAfterFirmwareBootWindowDoesNotEnableWifi() {
        val harness =
            Harness(
                bootElapsedMs = 147_551_000L + WifiBootEnabler.BOOT_WINDOW_MS + 1,
                bootReceivedElapsedMs = 147_551_000L,
            )
        harness.enabler.start()
        assertEquals(0, harness.enableCalls)
        assertEquals(0, harness.wifiReadCalls)
        assertEquals(1, harness.settledCalls)
    }

    @Test
    fun timestampFromFutureSettlesWithoutTouchingWifi() {
        val harness = Harness(bootElapsedMs = 1000L, bootReceivedElapsedMs = 1001L)
        harness.enabler.start()
        assertEquals(0, harness.enableCalls)
        assertEquals(0, harness.wifiReadCalls)
        assertEquals(1, harness.settledCalls)
    }

    @Test
    fun exactlyAtBootDeadlineSettlesWithoutTouchingWifi() {
        val harness = Harness(bootElapsedMs = WifiBootEnabler.BOOT_WINDOW_MS)
        harness.enabler.start()
        assertEquals(0, harness.enableCalls)
        assertEquals(0, harness.wifiReadCalls)
        assertEquals(1, harness.settledCalls)
        assertTrue(harness.scheduled.isEmpty())
    }

    @Test
    fun enabledAtStartRequiresTenSecondsOfConfirmationWithoutRequests() {
        val harness = Harness(wifiEnabled = true)
        harness.enabler.start()
        assertEquals(0, harness.enableCalls)
        assertEquals(0, harness.settledCalls)
        assertEquals(500L, harness.scheduled.single().first - harness.bootElapsedMs)
        harness.advanceBy(9500L)
        assertEquals(0, harness.settledCalls)
        harness.advanceBy(500L)
        assertEquals(1, harness.settledCalls)
        assertEquals(0, harness.enableCalls)
        assertEquals(21, harness.wifiReadCalls)
        assertTrue(harness.scheduled.isEmpty())
    }

    @Test
    fun synchronousEnableStillRequiresStableActualSamples() {
        val harness = Harness()
        harness.enabler.start()
        assertEquals(1, harness.enableCalls)
        assertEquals(0, harness.settledCalls)
        harness.advanceBy(9500L)
        assertEquals(0, harness.settledCalls)
        harness.advanceBy(500L)
        assertEquals(1, harness.settledCalls)
        assertEquals(1, harness.enableCalls)
        assertTrue(harness.scheduled.isEmpty())
    }

    @Test
    fun acceptedRequestWithoutActualEnableDoesNotSettle() {
        val harness = Harness(enableImmediately = false, requestAccepted = true)
        harness.enabler.start()
        assertEquals(1, harness.enableCalls)
        assertEquals(0, harness.settledCalls)
        harness.advanceBy(1500L)
        assertEquals(1, harness.enableCalls)
        assertEquals(0, harness.settledCalls)
        harness.advanceBy(500L)
        assertEquals(2, harness.enableCalls)
        assertEquals(0, harness.settledCalls)
    }

    @Test
    fun rejectedRequestCanStillBeConfirmedFromActualWifiState() {
        val harness = Harness(requestAccepted = false)
        harness.enabler.start()
        harness.advanceBy(10_000L)
        assertEquals(1, harness.enableCalls)
        assertEquals(1, harness.settledCalls)
    }

    @Test
    fun transientEnableThenVendorOffRetriesAndResetsStableTimer() {
        val harness = Harness()
        harness.enabler.start()
        harness.advanceBy(5000L)
        harness.wifiEnabled = false
        harness.advanceBy(500L)
        assertEquals(2, harness.enableCalls)
        assertEquals(0, harness.settledCalls)
        harness.advanceBy(9500L)
        assertEquals(0, harness.settledCalls)
        harness.advanceBy(500L)
        assertEquals(1, harness.settledCalls)
        assertEquals(2, harness.enableCalls)
    }

    @Test
    fun externallyEnabledBeforeRetryIsConfirmedWithoutAnotherRequest() {
        val harness = Harness(enableImmediately = false)
        harness.enabler.start()
        harness.wifiEnabled = true
        harness.advanceBy(500L)
        harness.advanceBy(9500L)
        assertEquals(0, harness.settledCalls)
        harness.advanceBy(500L)
        assertEquals(1, harness.enableCalls)
        assertEquals(1, harness.settledCalls)
    }

    @Test
    fun transientExternalEnableDoesNotResetRequestBackoff() {
        val harness = Harness(enableImmediately = false)
        harness.enabler.start()
        harness.wifiEnabled = true
        harness.advanceBy(500L)
        harness.wifiEnabled = false
        harness.advanceBy(1000L)
        assertEquals(1, harness.enableCalls)
        harness.advanceBy(500L)
        assertEquals(listOf(60_000L, 62_000L), harness.requestTimes)
    }

    @Test
    fun enabledAtStartThenVendorOffCanRecoverWithinOriginalBudget() {
        val harness = Harness(wifiEnabled = true)
        harness.enabler.start()
        harness.advanceBy(500L)
        harness.wifiEnabled = false
        harness.advanceBy(500L)
        assertEquals(listOf(61_000L), harness.requestTimes)
        assertEquals(0, harness.settledCalls)
        harness.advanceBy(10_000L)
        assertEquals(1, harness.settledCalls)
    }

    @Test
    fun neverEnabledUsesOriginalBackoffAndAllowsBoundedFinalGrace() {
        val harness = Harness(enableImmediately = false, requestAccepted = false)
        harness.enabler.start()
        harness.advanceBy(33_500L)
        assertEquals(listOf(60_000L, 62_000L, 66_500L, 75_500L, 93_500L), harness.requestTimes)
        assertEquals(0, harness.settledCalls)
        harness.advanceBy(14_500L)
        assertEquals(0, harness.settledCalls)
        harness.advanceBy(500L)
        assertEquals(5, harness.enableCalls)
        assertEquals(1, harness.settledCalls)
        assertTrue(harness.scheduled.isEmpty())
    }

    @Test
    fun asynchronousSuccessAfterFifthRequestCanCompleteStableConfirmation() {
        val harness = Harness(enableImmediately = false)
        harness.enabler.start()
        harness.advanceBy(34_000L)
        assertEquals(5, harness.enableCalls)
        assertEquals(0, harness.settledCalls)
        harness.wifiEnabled = true
        harness.advanceBy(500L)
        harness.advanceBy(9500L)
        assertEquals(0, harness.settledCalls)
        harness.advanceBy(500L)
        assertEquals(1, harness.settledCalls)
        assertEquals(5, harness.enableCalls)
        assertTrue(harness.scheduled.isEmpty())
    }

    @Test
    fun transientEnableAfterFifthRequestCannotExtendGraceOrRequestBudget() {
        val harness = Harness(enableImmediately = false)
        harness.enabler.start()
        harness.advanceBy(34_000L)
        harness.wifiEnabled = true
        harness.advanceBy(5000L)
        harness.wifiEnabled = false
        harness.advanceBy(500L)
        harness.wifiEnabled = true
        harness.advanceBy(9000L)
        assertEquals(5, harness.enableCalls)
        assertEquals(1, harness.settledCalls)
        assertTrue(harness.scheduled.isEmpty())
    }

    @Test
    fun confirmationCannotExtendOriginalBroadcastDeadline() {
        val received = 147_551_000L
        val harness =
            Harness(
                wifiEnabled = true,
                bootElapsedMs = received + WifiBootEnabler.BOOT_WINDOW_MS - 1000L,
                bootReceivedElapsedMs = received,
            )
        harness.enabler.start()
        harness.advanceBy(999L)
        assertEquals(0, harness.settledCalls)
        val reads = harness.wifiReadCalls
        harness.advanceBy(1L)
        assertEquals(reads, harness.wifiReadCalls)
        assertEquals(1, harness.settledCalls)
        assertEquals(0, harness.enableCalls)
        assertTrue(harness.scheduled.isEmpty())
    }

    @Test
    fun finalGraceIsClampedToOriginalBroadcastDeadline() {
        val harness =
            Harness(
                bootElapsedMs = WifiBootEnabler.BOOT_WINDOW_MS - 34_000L,
                enableImmediately = false,
            )
        harness.enabler.start()
        harness.advanceBy(33_500L)
        assertEquals(5, harness.enableCalls)
        assertEquals(0, harness.settledCalls)
        harness.advanceBy(500L)
        assertEquals(WifiBootEnabler.BOOT_WINDOW_MS, harness.bootElapsedMs)
        assertEquals(1, harness.settledCalls)
        assertTrue(harness.scheduled.isEmpty())
    }

    @Test
    fun callbackAfterSuspendDoesNotReadOrEnableWifi() {
        val harness = Harness(enableImmediately = false)
        harness.enabler.start()
        val reads = harness.wifiReadCalls
        harness.bootElapsedMs += 60 * 60 * 1000L
        harness.runNext()
        assertEquals(reads, harness.wifiReadCalls)
        assertEquals(1, harness.enableCalls)
        assertEquals(1, harness.settledCalls)
        assertTrue(harness.scheduled.isEmpty())
    }

    @Test
    fun suspendWithinBootWindowRestartsTenSecondsOfStableConfirmation() {
        for (initiallyEnabled in listOf(false, true)) {
            val harness = Harness(wifiEnabled = initiallyEnabled)
            harness.enabler.start()
            harness.advanceBy(5000L)
            harness.bootElapsedMs += 60_000L
            harness.runNext()
            assertEquals(0, harness.settledCalls)
            assertEquals(1, harness.scheduled.size)
            harness.advanceBy(9500L)
            assertEquals(0, harness.settledCalls)
            harness.advanceBy(500L)
            assertEquals(1, harness.settledCalls)
            assertEquals(if (initiallyEnabled) 0 else 1, harness.enableCalls)
            assertTrue(harness.scheduled.isEmpty())
        }
    }

    @Test
    fun sampleGapOfTwoIntervalsAllowsSchedulerJitter() {
        val harness = Harness(wifiEnabled = true)
        harness.enabler.start()
        harness.advanceBy(9000L)
        harness.bootElapsedMs += 1000L
        harness.runNext()
        assertEquals(1, harness.settledCalls)
        assertEquals(0, harness.enableCalls)
        assertTrue(harness.scheduled.isEmpty())
    }

    @Test
    fun sampleGapBeyondTwoIntervalsRestartsStableConfirmation() {
        val harness = Harness(wifiEnabled = true)
        harness.enabler.start()
        harness.advanceBy(9000L)
        harness.bootElapsedMs += 1001L
        harness.runNext()
        assertEquals(0, harness.settledCalls)
        harness.advanceBy(9500L)
        assertEquals(0, harness.settledCalls)
        harness.advanceBy(500L)
        assertEquals(1, harness.settledCalls)
        assertEquals(0, harness.enableCalls)
        assertTrue(harness.scheduled.isEmpty())
    }

    @Test
    fun optOutDuringConfirmationSettlesOnceWithoutReadingWifi() {
        val harness = Harness(wifiEnabled = true)
        harness.enabler.start()
        val pending = harness.scheduled.single().second
        val reads = harness.wifiReadCalls
        harness.prefEnabled = false
        harness.runNext()
        pending()
        harness.enabler.start()
        assertEquals(reads, harness.wifiReadCalls)
        assertEquals(0, harness.enableCalls)
        assertEquals(1, harness.settledCalls)
        assertTrue(harness.scheduled.isEmpty())
    }

    @Test
    fun optOutDuringBackoffPreventsAnotherRequest() {
        val harness = Harness(enableImmediately = false)
        harness.enabler.start()
        harness.prefEnabled = false
        harness.runNext()
        assertEquals(1, harness.enableCalls)
        assertEquals(1, harness.settledCalls)
        assertTrue(harness.scheduled.isEmpty())
    }

    @Test
    fun optOutDuringFinalGracePreventsAnotherReadOrRequest() {
        val harness = Harness(enableImmediately = false)
        harness.enabler.start()
        harness.advanceBy(33_500L)
        val reads = harness.wifiReadCalls
        harness.prefEnabled = false
        harness.runNext()
        assertEquals(reads, harness.wifiReadCalls)
        assertEquals(5, harness.enableCalls)
        assertEquals(1, harness.settledCalls)
    }

    @Test
    fun optOutDuringWifiReadPreventsEnableEffect() {
        val harness = Harness()
        harness.onWifiRead = { harness.prefEnabled = false }
        harness.enabler.start()
        assertEquals(0, harness.enableCalls)
        assertEquals(1, harness.settledCalls)
        assertTrue(harness.scheduled.isEmpty())
    }

    @Test
    fun expiryDuringWifiReadPreventsEnableEffect() {
        val harness = Harness()
        harness.onWifiRead = { harness.bootElapsedMs = WifiBootEnabler.BOOT_WINDOW_MS }
        harness.enabler.start()
        assertEquals(0, harness.enableCalls)
        assertEquals(1, harness.settledCalls)
        assertTrue(harness.scheduled.isEmpty())
    }

    @Test
    fun expiryAtEnableEffectEntryPreventsRequestAndScheduling() {
        for (deadline in listOf(WifiBootEnabler.BOOT_WINDOW_MS, WifiBootEnabler.BOOT_WINDOW_MS + 1L)) {
            val harness = Harness(bootElapsedMs = WifiBootEnabler.BOOT_WINDOW_MS - 1L)
            harness.onWifiRead = {
                var clockReadsUntilEffectEntry = 4
                harness.onElapsedRealtime = {
                    if (--clockReadsUntilEffectEntry == 0) harness.bootElapsedMs = deadline
                }
            }
            harness.enabler.start()
            assertEquals(deadline, harness.bootElapsedMs)
            assertEquals(0, harness.enableCalls)
            assertEquals(1, harness.wifiReadCalls)
            assertEquals(1, harness.settledCalls)
            assertTrue(harness.scheduled.isEmpty())
        }
    }

    @Test
    fun expiryDuringEnablePreventsFurtherReadOrScheduling() {
        val harness = Harness()
        harness.onEnable = { harness.bootElapsedMs = WifiBootEnabler.BOOT_WINDOW_MS }
        harness.enabler.start()
        assertEquals(1, harness.enableCalls)
        assertEquals(1, harness.wifiReadCalls)
        assertEquals(1, harness.settledCalls)
        assertTrue(harness.scheduled.isEmpty())
    }

    @Test
    fun optOutDuringEnablePreventsFurtherReadOrScheduling() {
        val harness = Harness()
        harness.onEnable = { harness.prefEnabled = false }
        harness.enabler.start()
        assertEquals(1, harness.enableCalls)
        assertEquals(1, harness.wifiReadCalls)
        assertEquals(1, harness.settledCalls)
        assertTrue(harness.scheduled.isEmpty())
    }

    @Test
    fun repeatedStartAndStaleCallbacksCannotDuplicateWorkOrSettlement() {
        val harness = Harness(wifiEnabled = true)
        harness.enabler.start()
        val stale = harness.scheduled.single().second
        harness.enabler.start()
        assertEquals(1, harness.scheduled.size)
        harness.runNext()
        val reads = harness.wifiReadCalls
        stale()
        assertEquals(reads, harness.wifiReadCalls)
        assertEquals(1, harness.scheduled.size)
        harness.advanceBy(9500L)
        stale()
        harness.enabler.start()
        assertEquals(1, harness.settledCalls)
        assertEquals(0, harness.enableCalls)
        assertTrue(harness.scheduled.isEmpty())
    }
}
