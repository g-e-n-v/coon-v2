package app.coon.core.connectivity.data

import app.coon.core.connectivity.data.datasource.system.ConnectivityRefresh
import app.coon.core.connectivity.domain.ConnectivityState
import app.coon.core.connectivity.domain.bluetoothState
import app.coon.core.connectivity.domain.wifiState
import org.junit.Assert.assertEquals
import org.junit.Test

class ConnectivityRefreshTest {
    @Test
    fun queuedBurstReadsLatestStateOnce() {
        val source = Source()
        repeat(100) { source.refresh.refresh() }
        source.value = connected
        source.drain()
        assertEquals(1, source.reads)
        assertEquals(listOf(connected), source.published)
    }

    @Test
    fun signalsWhileReadingCauseOneFollowUpWithLatestState() {
        val source = Source()
        source.value = connected
        source.onRead = {
            source.onRead = {}
            repeat(100) { source.refresh.refresh() }
            source.value = disconnected
        }
        source.refresh.refresh()
        source.worker()
        source.main()
        assertEquals(emptyList<ConnectivityState>(), source.published)
        source.drain()
        assertEquals(2, source.reads)
        assertEquals(listOf(disconnected), source.published)
    }

    @Test
    fun signalsBeforeDeliveryCauseOneFollowUpWithoutPublishingStaleState() {
        val source = Source()
        source.value = connected
        source.refresh.refresh()
        source.worker()
        repeat(100) { source.refresh.refresh() }
        source.value = disconnected
        source.main()
        assertEquals(emptyList<ConnectivityState>(), source.published)
        source.drain()
        assertEquals(2, source.reads)
        assertEquals(listOf(disconnected), source.published)
    }

    @Test
    fun burstWhileFollowUpIsQueuedDoesNotAddReads() {
        val source = Source()
        source.value = connected
        source.refresh.refresh()
        source.worker()
        source.refresh.refresh()
        source.main()
        repeat(100) { source.refresh.refresh() }
        source.value = disconnected
        source.drain()
        assertEquals(2, source.reads)
        assertEquals(listOf(disconnected), source.published)
    }

    @Test
    fun refreshDuringPublicationIsNotLostWithImmediateExecution() {
        var reads = 0
        val published = mutableListOf<ConnectivityState>()
        lateinit var refresh: ConnectivityRefresh
        refresh =
            ConnectivityRefresh(
                { it() },
                { it() },
                { if (reads++ == 0) connected else disconnected },
                {
                    published += it
                    if (published.size == 1) refresh.refresh()
                },
            )
        refresh.refresh()
        assertEquals(2, reads)
        assertEquals(listOf(connected, disconnected), published)
    }

    @Test
    fun sustainedSignalsKeepReadingUntilFinalStateConverges() {
        val source = Source()
        source.onRead = {
            if (source.reads < 5) {
                source.refresh.refresh()
            } else {
                source.onRead = {}
            }
        }
        source.value = connected
        source.refresh.refresh()
        source.drain()
        assertEquals(5, source.reads)
        assertEquals(listOf(connected), source.published)
    }

    @Test
    fun queuedFailureRetainsSuccessfulReadEvenBeforeItsPublication() {
        val source = Source()
        source.value = connected
        source.refresh.refresh()
        source.worker()
        source.value = null
        source.refresh.refresh()
        source.drain()
        assertEquals(2, source.reads)
        assertEquals(listOf(connected), source.published)
    }

    @Test
    fun partialReadRetainsEachSuccessfulRadioBeforePublication() {
        val source = Source()
        source.value = connected
        source.refresh.refresh()
        source.worker()
        source.readValue = { previous -> previous.copy(bluetooth = bluetoothState(true, true, "phone")) }
        source.refresh.refresh()
        source.main()
        source.worker()
        source.readValue = { previous -> previous.copy(wifi = disconnected.wifi) }
        source.refresh.refresh()
        source.drain()
        assertEquals(3, source.reads)
        assertEquals(listOf(disconnected.copy(bluetooth = bluetoothState(true, true, "phone"))), source.published)
    }

    @Test
    fun closeBeforeWorkerSkipsReadAndFutureRefreshes() {
        val source = Source()
        source.refresh.refresh()
        source.refresh.close()
        source.refresh.close()
        source.refresh.refresh()
        source.drain()
        assertEquals(0, source.reads)
        assertEquals(emptyList<ConnectivityState>(), source.published)
    }

    @Test
    fun closeWhileReadingDiscardsResultAndFollowUp() {
        val source = Source()
        source.onRead = {
            source.refresh.refresh()
            source.refresh.close()
        }
        source.refresh.refresh()
        source.drain()
        assertEquals(1, source.reads)
        assertEquals(emptyList<ConnectivityState>(), source.published)
    }

    @Test
    fun oldDeliveryCannotPublishOrScheduleWorkAfterRestart() {
        val old = Source()
        old.value = connected
        old.refresh.refresh()
        old.worker()
        old.refresh.refresh()
        old.refresh.close()
        val current = Source()
        current.value = disconnected
        current.refresh.refresh()
        current.drain()
        old.drain()
        assertEquals(1, old.reads)
        assertEquals(emptyList<ConnectivityState>(), old.published)
        assertEquals(listOf(disconnected), current.published)
    }

    @Test
    fun refreshAfterPublicationStartsNewRead() {
        val source = Source()
        source.value = connected
        source.refresh.refresh()
        source.drain()
        source.value = disconnected
        source.refresh.refresh()
        source.drain()
        assertEquals(2, source.reads)
        assertEquals(listOf(connected, disconnected), source.published)
    }

    private class Source {
        private val workers = mutableListOf<() -> Unit>()
        private val main = mutableListOf<() -> Unit>()
        val published = mutableListOf<ConnectivityState>()
        var reads = 0
        var value: ConnectivityState? = null
        var readValue: (ConnectivityState) -> ConnectivityState = { value ?: it }
        var onRead: () -> Unit = {}
        val refresh =
            ConnectivityRefresh(
                workers::add,
                main::add,
                { previous ->
                    reads++
                    val result = readValue(previous)
                    onRead()
                    result
                },
                published::add,
            )

        fun worker() = workers.removeAt(0)()

        fun main() = main.removeAt(0)()

        fun drain() {
            while (workers.isNotEmpty() || main.isNotEmpty()) {
                if (workers.isNotEmpty()) worker()
                if (main.isNotEmpty()) main()
            }
        }
    }

    private companion object {
        val connected = ConnectivityState(wifiState(true, true, "ssid", 0x04030201))
        val disconnected = ConnectivityState(wifiState(true, false, null, 0))
    }
}
