package app.coon.feature.home.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone

class AmbientClockTest {
    private val vietnam = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")

    private fun epochMillis(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        zone: TimeZone,
    ): Long =
        GregorianCalendar(zone)
            .apply {
                clear()
                set(year, month - 1, day, hour, minute, 0)
            }.timeInMillis

    @Test
    fun `splits clock fields for a morning in vietnam`() {
        val clock = AmbientClock.from(epochMillis(2026, 11, 8, 6, 5, vietnam), vietnam)
        assertEquals(6, clock.hour)
        assertEquals(5, clock.minute)
        assertEquals(365, clock.minuteOfDay)
        assertEquals(0, clock.weekdayIndex)
        assertEquals(8, clock.dayOfMonth)
        assertEquals(11, clock.month)
        assertEquals(2026, clock.year)
    }

    @Test
    fun `shifts fields with the zone`() {
        val instant = epochMillis(2026, 11, 12, 23, 35, TimeZone.getTimeZone("UTC"))
        val hanoi = AmbientClock.from(instant, TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        val shanghai = AmbientClock.from(instant, TimeZone.getTimeZone("Asia/Shanghai"))
        assertEquals(13, hanoi.dayOfMonth)
        assertEquals(6, hanoi.hour)
        assertEquals(35, hanoi.minute)
        assertEquals(Calendar.FRIDAY - Calendar.SUNDAY, hanoi.weekdayIndex)
        assertEquals(7, shanghai.hour)
        assertEquals(13, shanghai.dayOfMonth)
    }

    @Test
    fun `weekday index matches calendar sunday zero convention`() {
        val thursday = epochMillis(2026, 11, 12, 8, 0, vietnam)
        assertEquals(Calendar.THURSDAY - Calendar.SUNDAY, AmbientClock.from(thursday, vietnam).weekdayIndex)
    }
}
