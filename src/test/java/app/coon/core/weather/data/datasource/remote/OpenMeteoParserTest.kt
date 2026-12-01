package app.coon.core.weather.data.datasource.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class OpenMeteoParserTest {
    private val root =
        mapOf(
            "utc_offset_seconds" to 25200,
            "current" to mapOf("time" to "2026-11-12T08:30", "weather_code" to 3, "is_day" to 1),
            "daily" to
                mapOf(
                    "sunrise" to listOf("2026-11-12T05:58"),
                    "sunset" to listOf("2026-11-12T17:23"),
                ),
        )

    @Test
    fun `parses current weather and daily sun minutes`() {
        val parsed = OpenMeteoParser.parseObject(root, deviceOffsetMinutes = 420)
        assertEquals(3, parsed.snapshot.code)
        assertEquals(true, parsed.snapshot.isDay)
        assertEquals(5 * 60 + 58, parsed.snapshot.sunriseMinute)
        assertEquals(17 * 60 + 23, parsed.snapshot.sunsetMinute)
    }

    @Test
    fun `parses observation time into epoch millis`() {
        val parsed = OpenMeteoParser.parseObject(root, deviceOffsetMinutes = 420)
        val expected = LocalDateTime.parse("2026-11-12T08:30").toInstant(ZoneOffset.ofTotalSeconds(25200)).toEpochMilli()
        assertEquals(expected, parsed.observedAtMillis)
    }

    @Test
    fun `shifts sun minutes into the device zone`() {
        val parsed = OpenMeteoParser.parseObject(root, deviceOffsetMinutes = 480)
        assertEquals(6 * 60 + 58, parsed.snapshot.sunriseMinute)
        assertEquals(18 * 60 + 23, parsed.snapshot.sunsetMinute)
    }

    @Test
    fun `night flag reads is_day zero and handles negative offsets`() {
        val night = root + ("current" to mapOf("time" to "2026-11-12T21:00", "weather_code" to 95, "is_day" to 0))
        assertEquals(false, OpenMeteoParser.parseObject(night, 420).snapshot.isDay)
        val shifted = OpenMeteoParser.parseObject(root, deviceOffsetMinutes = 60)
        assertEquals(23 * 60 + 58, (shifted.snapshot.sunriseMinute + 1440) % 1440)
    }

    @Test
    fun `precipitation refines clear codes to drizzle`() {
        val raining =
            root +
                mapOf(
                    "current" to
                        mapOf(
                            "time" to "2026-11-12T08:30",
                            "weather_code" to 1,
                            "is_day" to 0,
                            "precipitation" to 0.3,
                        ),
                )
        val parsed = OpenMeteoParser.parseObject(raining, deviceOffsetMinutes = 420)
        assertEquals(51, parsed.snapshot.code)
        assertEquals(0.3, parsed.snapshot.precipitationMm, 0.0)
        assertEquals(false, parsed.snapshot.isDay)
    }

    @Test
    fun `missing observation time is malformed`() {
        assertThrows(Exception::class.java) {
            OpenMeteoParser.parseObject(root + ("current" to mapOf("weather_code" to 3, "is_day" to 1)), 420)
        }
    }

    @Test
    fun `malformed payload throws`() {
        assertThrows(Exception::class.java) { OpenMeteoParser.parseObject(mapOf("current" to "oops"), 0) }
        assertThrows(Exception::class.java) { OpenMeteoParser.parse("not json", 0) }
    }
}
