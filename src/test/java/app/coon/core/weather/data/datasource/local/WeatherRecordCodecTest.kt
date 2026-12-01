package app.coon.core.weather.data.datasource.local

import app.coon.core.weather.domain.WeatherRecord
import app.coon.core.weather.domain.WeatherSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class WeatherRecordCodecTest {
    private val record =
        WeatherRecord(
            snapshot = WeatherSnapshot(code = 61, isDay = false, sunriseMinute = 358, sunsetMinute = 1043, precipitationMm = 1.5),
            fetchedAtMillis = 1_763_176_800_000,
            observedAtMillis = 1_763_176_500_000,
            latitude = 16.06778,
            longitude = 108.22083,
        )

    @Test
    fun `round-trips record through encoded text`() {
        assertEquals(record, WeatherRecordCodec.decode(WeatherRecordCodec.encode(record)))
    }

    @Test
    fun `corrupt text yields null`() {
        assertNull(WeatherRecordCodec.decode(""))
        assertNull(WeatherRecordCodec.decode("lat=16.0\nlon=108.0"))
        assertNull(WeatherRecordCodec.decode("v=9\nlat=x\ncode=1\nday=0\nsunrise=0\nsunset=0\nprecip=0\nfetched=1\nobserved=1"))
        assertNull(WeatherRecordCodec.decode(WeatherRecordCodec.encode(record).replace("code=61", "code=abc")))
    }

    @Test
    fun `store round-trips through file`() {
        val file = tempFile()
        val store = WeatherLocalStore(file)
        assertNull(store.load())
        store.save(record)
        assertEquals(record, store.load())
        val next = record.copy(fetchedAtMillis = 9_999)
        store.save(next)
        assertEquals(next, store.load())
    }

    @Test
    fun `store degrades to null on unreadable file`() {
        val file = tempFile()
        file.writeText("garbage without separators")
        assertNull(WeatherLocalStore(file).load())
    }

    private fun tempFile(): File = File.createTempFile("weather", ".json").apply { deleteOnExit() }
}
