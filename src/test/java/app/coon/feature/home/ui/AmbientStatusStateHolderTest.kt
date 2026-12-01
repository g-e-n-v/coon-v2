package app.coon.feature.home.ui

import app.coon.core.weather.data.WeatherRepository
import app.coon.core.weather.domain.WeatherRecord
import app.coon.core.weather.domain.WeatherSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.GregorianCalendar
import java.util.TimeZone

class AmbientStatusStateHolderTest {
    private val zone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")

    private fun millis(
        day: Int = 12,
        hour: Int,
    ): Long =
        GregorianCalendar(zone)
            .apply {
                clear()
                set(2026, 10, day, hour, 0, 0)
            }.timeInMillis

    private fun record(
        code: Int,
        fetchedAt: Long,
    ): WeatherRecord =
        WeatherRecord(
            snapshot = WeatherSnapshot(code = code, isDay = true, sunriseMinute = 358, sunsetMinute = 1043),
            fetchedAtMillis = fetchedAt,
            observedAtMillis = fetchedAt - 120_000,
            latitude = 16.0,
            longitude = 108.0,
        )

    private class FakeWeather : WeatherRepository {
        val listeners = mutableListOf<(WeatherRecord?) -> Unit>()
        var closes = 0

        override fun observe(listener: (WeatherRecord?) -> Unit): () -> Unit {
            listeners += listener
            return { closes++ }
        }

        override fun release(): Unit = Unit
    }

    private class TickScheduler {
        var scheduledAction: (() -> Unit)? = null
        var scheduledDelay: Long? = null
        var cancels = 0

        fun schedule(
            delayMillis: Long,
            action: () -> Unit,
        ): () -> Unit {
            scheduledAction = action
            scheduledDelay = delayMillis
            return { cancels++ }
        }
    }

    @Test
    fun `start ticks the clock immediately and reschedules`() {
        val scheduler = TickScheduler()
        var now = millis(hour = 11)
        val holder =
            AmbientStatusStateHolder(
                now = { now },
                scheduleTick = scheduler::schedule,
                weather = null,
                zone = zone,
            )
        var renders = 0
        holder.observeState { renders += 1 }
        holder.start()
        assertEquals(10_000L, scheduler.scheduledDelay)
        assertEquals(11, holder.state.clock!!.hour)
        assertNull(holder.state.weather)
        assertEquals(2, renders)
        now = millis(hour = 12)
        scheduler.scheduledAction!!.invoke()
        assertEquals(12, holder.state.clock!!.hour)
        assertEquals(3, renders)
        holder.stop()
        assertEquals(2, scheduler.cancels)
        assertEquals(12, holder.state.clock!!.hour)
        holder.destroy()
        assertNull(holder.state.clock)
    }

    @Test
    fun `weather updates keep the clock and ignore null refreshes`() {
        val weather = FakeWeather()
        val scheduler = TickScheduler()
        val holder =
            AmbientStatusStateHolder(
                now = { millis(hour = 8) },
                scheduleTick = scheduler::schedule,
                weather = weather,
                zone = zone,
            )
        holder.start()
        val clockBefore = holder.state.clock
        weather.listeners[0](record(code = 3, fetchedAt = millis(hour = 7)))
        assertEquals(3, holder.state.weather!!.code)
        assertEquals(clockBefore, holder.state.clock)
        assertEquals(millis(hour = 7), holder.state.updatedAtMillis)
        assertTrue(holder.state.updatedAtToday)
        weather.listeners[0](null)
        assertEquals(3, holder.state.weather!!.code)
        holder.stop()
        assertEquals(1, weather.closes)
        assertEquals(3, holder.state.weather!!.code)
        holder.destroy()
        assertNull(holder.state.weather)
    }

    @Test
    fun `yesterday snapshot is not today`() {
        val weather = FakeWeather()
        val scheduler = TickScheduler()
        val holder =
            AmbientStatusStateHolder(
                now = { millis(day = 12, hour = 8) },
                scheduleTick = scheduler::schedule,
                weather = weather,
                zone = zone,
            )
        holder.start()
        weather.listeners[0](record(code = 3, fetchedAt = millis(day = 11, hour = 23)))
        assertFalse(holder.state.updatedAtToday)
        scheduler.scheduledAction!!.invoke()
        assertFalse(holder.state.updatedAtToday)
    }

    @Test
    fun `late weather after stop is dropped and restart resubscribes`() {
        val weather = FakeWeather()
        val scheduler = TickScheduler()
        val holder =
            AmbientStatusStateHolder(
                now = { millis(hour = 6) },
                scheduleTick = scheduler::schedule,
                weather = weather,
                zone = zone,
            )
        holder.start()
        holder.stop()
        holder.start()
        weather.listeners[1](record(code = 7, fetchedAt = millis(hour = 6)))
        assertEquals(7, holder.state.weather!!.code)
        holder.stop()
        holder.destroy()
        weather.listeners[0](record(code = 99, fetchedAt = millis(hour = 6)))
        assertNull(holder.state.weather)
        assertEquals(2, weather.closes)
    }
}
