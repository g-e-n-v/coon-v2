package app.coon.core.weather.data

import app.coon.core.connectivity.data.datasource.system.ConnectivityDataSource
import app.coon.core.connectivity.domain.ConnectionState
import app.coon.core.connectivity.domain.ConnectionStatus
import app.coon.core.connectivity.domain.ConnectivityState
import app.coon.core.data.datasource.system.SessionRuntime
import app.coon.core.weather.data.datasource.local.WeatherLocalStore
import app.coon.core.weather.data.datasource.remote.ParsedWeather
import app.coon.core.weather.data.datasource.remote.WeatherRemote
import app.coon.core.weather.data.datasource.system.LocationFix
import app.coon.core.weather.data.datasource.system.LocationFixSource
import app.coon.core.weather.domain.WeatherRecord
import app.coon.core.weather.domain.WeatherSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WeatherRepositoryTest {
    private val snapshot = WeatherSnapshot(code = 3, isDay = true, sunriseMinute = 358, sunsetMinute = 1043)
    private val fix = LocationFix(latitude = 16.1, longitude = 108.2, timeMillis = 900)
    private val store = WeatherLocalStore(File.createTempFile("weather", ".json").apply { deleteOnExit() })

    private class FakeConnectivity : ConnectivityDataSource {
        val listeners = mutableListOf<(ConnectivityState) -> Unit>()

        override fun observe(listener: (ConnectivityState) -> Unit): () -> Unit {
            listeners += listener
            return { listeners -= listener }
        }

        override fun refresh(): Unit = Unit

        fun publish(wifi: ConnectionStatus) = listeners.toList().forEach { it(ConnectivityState(ConnectionState(wifi))) }
    }

    private class FakeLocation : LocationFixSource {
        val pending = mutableListOf<(LocationFix?) -> Unit>()
        var requests = 0
        var cancels = 0

        override fun requestFreshFix(
            waitMillis: Long,
            onResult: (LocationFix?) -> Unit,
        ): () -> Unit {
            requests++
            pending += onResult
            return {
                if (pending.remove(onResult)) {
                    cancels++
                }
            }
        }

        fun deliver(result: LocationFix?) {
            pending.toList().forEach { it(result) }
            pending.clear()
        }
    }

    private class FakeRemote : WeatherRemote {
        var result: ParsedWeather? = null
        val calls = mutableListOf<Pair<Double, Double>>()

        override fun fetch(
            latitude: Double,
            longitude: Double,
        ): ParsedWeather? {
            calls += latitude to longitude
            return result
        }
    }

    private class ScheduledTask(
        val delay: Long,
        private val action: () -> Unit,
    ) {
        var cancelled = false

        fun fire() {
            if (!cancelled) action()
        }
    }

    private val connectivity = FakeConnectivity()
    private val location = FakeLocation()
    private val remote = FakeRemote()
    private val scheduled = mutableListOf<ScheduledTask>()
    private var clock = 1_000L

    private val runtime =
        SessionRuntime(
            executeWorker = { it() },
            postMain = { it() },
            drainMain = {},
            scheduleDelayed = { delay, action ->
                val task = ScheduledTask(delay, action)
                scheduled += task
                { task.cancelled = true }
            },
            shutdownWorker = {},
        )

    private fun repository() =
        WeatherRepositoryImpl(
            connectivity = connectivity,
            location = location,
            remote = remote,
            local = store,
            refreshMillis = 900_000,
            fixWaitMillis = 60_000,
            now = { clock },
            runtimeFactory = { runtime },
            diagnostic = {},
        )

    private fun expectedRecord() = WeatherRecord(snapshot, clock, 900, fix.latitude, fix.longitude)

    @Test
    fun `connected start fetches with fresh fix and persists record`() {
        val published = mutableListOf<WeatherRecord?>()
        val repository = repository()
        repository.observe(published::add)
        connectivity.publish(ConnectionStatus.CONNECTED)
        assertEquals(1, location.requests)
        assertTrue(remote.calls.isEmpty())
        remote.result = ParsedWeather(snapshot, 900)
        location.deliver(fix)
        assertEquals(listOf(expectedRecord()), published)
        assertEquals(expectedRecord(), store.load())
        assertEquals(900_000L, scheduled.last().delay)
    }

    @Test
    fun `disk snapshot replays before any fetch`() {
        val stored = WeatherRecord(snapshot, 42, 40, 1.0, 2.0)
        store.save(stored)
        val published = mutableListOf<WeatherRecord?>()
        repository().observe(published::add)
        assertEquals(listOf(stored), published)
        assertEquals(0, location.requests)
    }

    @Test
    fun `reconnect edge starts fetch and duplicate broadcasts are ignored`() {
        val repository = repository()
        repository.observe {}
        connectivity.publish(ConnectionStatus.DISCONNECTED)
        assertEquals(0, location.requests)
        remote.result = ParsedWeather(snapshot, 900)
        connectivity.publish(ConnectionStatus.CONNECTED)
        assertEquals(1, location.requests)
        location.deliver(null)
        connectivity.publish(ConnectionStatus.CONNECTED)
        assertEquals(1, location.requests)
    }

    @Test
    fun `triggers during in-flight fetch are dropped`() {
        repository().observe {}
        connectivity.publish(ConnectionStatus.CONNECTED)
        connectivity.publish(ConnectionStatus.DISCONNECTED)
        connectivity.publish(ConnectionStatus.CONNECTED)
        assertEquals(1, location.requests)
    }

    @Test
    fun `tick chains fetches fifteen minutes apart`() {
        val repository = repository()
        repository.observe {}
        remote.result = ParsedWeather(snapshot, 900)
        connectivity.publish(ConnectionStatus.CONNECTED)
        location.deliver(fix)
        assertEquals(1, location.requests)
        scheduled.last().fire()
        assertEquals(2, location.requests)
        assertEquals(900_000L, scheduled.last().delay)
    }

    @Test
    fun `tick while disconnected does not fetch`() {
        repository().observe {}
        connectivity.publish(ConnectionStatus.CONNECTED)
        location.deliver(null)
        connectivity.publish(ConnectionStatus.DISCONNECTED)
        scheduled.last().fire()
        assertEquals(1, location.requests)
    }

    @Test
    fun `failed fetch keeps last snapshot and writes nothing`() {
        val stored = WeatherRecord(snapshot, 42, 40, 1.0, 2.0)
        store.save(stored)
        val published = mutableListOf<WeatherRecord?>()
        repository().observe(published::add)
        connectivity.publish(ConnectionStatus.CONNECTED)
        location.deliver(fix)
        assertTrue(remote.calls.isNotEmpty())
        assertEquals(listOf(stored), published)
        assertEquals(stored, store.load())
    }

    @Test
    fun `release cancels pending fix and blocks late results`() {
        val published = mutableListOf<WeatherRecord?>()
        val repository = repository()
        repository.observe(published::add)
        connectivity.publish(ConnectionStatus.CONNECTED)
        remote.result = ParsedWeather(snapshot, 900)
        repository.release()
        assertEquals(1, location.cancels)
        assertTrue(connectivity.listeners.isEmpty())
        location.deliver(fix)
        assertTrue(remote.calls.isEmpty())
        assertTrue(published.isEmpty())
    }

    @Test
    fun `detach and reattach reuse one cycle and release opens a new one`() {
        val repository = repository()
        val first = repository.observe {}
        first()
        repository.observe {}
        assertEquals(1, connectivity.listeners.size)
        repository.release()
        repository.observe {}
        assertEquals(1, connectivity.listeners.size)
        assertNull(store.load())
    }
}
