package app.coon.feature.home.domain

import app.coon.R
import app.coon.core.weather.domain.WeatherSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SunEventTest {
    @Test
    fun `next sun event follows the daylight window`() {
        val weather = WeatherSnapshot(code = 1, isDay = true, sunriseMinute = 360, sunsetMinute = 1080)
        assertEquals(R.string.ambient_sunset, nextSunEvent(720, weather).label)
        assertEquals(1080, nextSunEvent(720, weather).minuteOfDay)
        assertEquals(R.string.ambient_sunrise, nextSunEvent(359, weather).label)
        assertEquals(360, nextSunEvent(359, weather).minuteOfDay)
        assertEquals(R.string.ambient_sunrise, nextSunEvent(1080, weather).label)
    }

    @Test
    fun `missing weather falls back to generic sun event`() {
        val event = nextSunEvent(719, null)
        assertEquals(R.string.ambient_sun_generic, event.label)
        assertNull(event.minuteOfDay)
        assertEquals(R.drawable.ic_sunset, nextSunEvent(720, null).icon)
        assertEquals(R.drawable.ic_sunrise, nextSunEvent(719, null).icon)
    }
}
