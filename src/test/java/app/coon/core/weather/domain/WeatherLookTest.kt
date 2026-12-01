package app.coon.core.weather.domain

import app.coon.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class WeatherLookTest {
    @Test
    fun `all supported codes retain exact Vietnamese labels day and night`() {
        val strings =
            DocumentBuilderFactory
                .newInstance()
                .newDocumentBuilder()
                .parse(File("src/main/res/values/strings.xml"))
                .getElementsByTagName("string")
        val labels =
            (0 until strings.length).associate {
                val node = strings.item(it)
                node.attributes.getNamedItem("name").nodeValue to node.textContent
            }
        val expected =
            listOf(
                Triple(0, R.string.weather_clear, "weather_clear" to "Trời quang"),
                Triple(1, R.string.weather_mainly_clear, "weather_mainly_clear" to "Ít mây"),
                Triple(2, R.string.weather_partly, "weather_partly" to "Mây rải rác"),
                Triple(3, R.string.weather_cloudy, "weather_cloudy" to "Mây phủ kín"),
                Triple(45, R.string.weather_fog, "weather_fog" to "Sương mù"),
                Triple(48, R.string.weather_fog_freezing, "weather_fog_freezing" to "Sương mù kết băng"),
                Triple(51, R.string.weather_drizzle_light, "weather_drizzle_light" to "Mưa phùn nhẹ"),
                Triple(53, R.string.weather_drizzle, "weather_drizzle" to "Mưa phùn vừa"),
                Triple(55, R.string.weather_drizzle_heavy, "weather_drizzle_heavy" to "Mưa phùn dày"),
                Triple(56, R.string.weather_drizzle_freezing, "weather_drizzle_freezing" to "Phùn băng nhẹ"),
                Triple(57, R.string.weather_drizzle_freezing_heavy, "weather_drizzle_freezing_heavy" to "Phùn băng dày"),
                Triple(61, R.string.weather_rain_light, "weather_rain_light" to "Mưa nhẹ"),
                Triple(63, R.string.weather_rain, "weather_rain" to "Mưa vừa"),
                Triple(65, R.string.weather_rain_heavy, "weather_rain_heavy" to "Mưa to"),
                Triple(66, R.string.weather_rain_freezing, "weather_rain_freezing" to "Mưa đóng băng nhẹ"),
                Triple(67, R.string.weather_rain_freezing_heavy, "weather_rain_freezing_heavy" to "Mưa đóng băng mạnh"),
                Triple(71, R.string.weather_snow_light, "weather_snow_light" to "Tuyết rơi nhẹ"),
                Triple(73, R.string.weather_snow, "weather_snow" to "Tuyết rơi vừa"),
                Triple(75, R.string.weather_snow_heavy, "weather_snow_heavy" to "Tuyết rơi mạnh"),
                Triple(77, R.string.weather_snow_grains, "weather_snow_grains" to "Tuyết hạt"),
                Triple(80, R.string.weather_shower_light, "weather_shower_light" to "Mưa rào nhẹ"),
                Triple(81, R.string.weather_shower, "weather_shower" to "Mưa rào vừa"),
                Triple(82, R.string.weather_shower_violent, "weather_shower_violent" to "Mưa rào dữ dội"),
                Triple(85, R.string.weather_snow_shower, "weather_snow_shower" to "Tuyết rào nhẹ"),
                Triple(86, R.string.weather_snow_shower_heavy, "weather_snow_shower_heavy" to "Tuyết rào mạnh"),
                Triple(95, R.string.weather_thunder, "weather_thunder" to "Dông"),
                Triple(96, R.string.weather_thunder_hail, "weather_thunder_hail" to "Dông, mưa đá nhẹ"),
                Triple(97, R.string.weather_thunder_heavy, "weather_thunder_heavy" to "Dông mạnh"),
                Triple(99, R.string.weather_thunder_hail_heavy, "weather_thunder_hail_heavy" to "Dông, mưa đá mạnh"),
            )
        expected.forEach { (code, resource, label) ->
            assertEquals("WMO $code translation", label.second, labels[label.first])
            assertEquals("WMO $code day", resource, weatherLook(code, true).label)
            assertEquals("WMO $code night", resource, weatherLook(code, false).label)
        }
    }

    @Test
    fun `all supported codes use exact day and night icons`() {
        val expected =
            listOf(
                Triple(0, R.drawable.ic_wx_day, R.drawable.ic_wx_night),
                Triple(1, R.drawable.ic_wx_cloudy_day_1, R.drawable.ic_wx_cloudy_night_1),
                Triple(2, R.drawable.ic_wx_cloudy_day_2, R.drawable.ic_wx_cloudy_night_2),
                Triple(3, R.drawable.ic_wx_cloudy, R.drawable.ic_wx_cloudy),
                Triple(45, R.drawable.ic_wx_cloudy, R.drawable.ic_wx_cloudy),
                Triple(48, R.drawable.ic_wx_cloudy, R.drawable.ic_wx_cloudy),
                Triple(51, R.drawable.ic_wx_rainy_4, R.drawable.ic_wx_rainy_4),
                Triple(53, R.drawable.ic_wx_rainy_4, R.drawable.ic_wx_rainy_4),
                Triple(55, R.drawable.ic_wx_rainy_5, R.drawable.ic_wx_rainy_5),
                Triple(56, R.drawable.ic_wx_rainy_4, R.drawable.ic_wx_rainy_4),
                Triple(57, R.drawable.ic_wx_rainy_5, R.drawable.ic_wx_rainy_5),
                Triple(61, R.drawable.ic_wx_rainy_4, R.drawable.ic_wx_rainy_4),
                Triple(63, R.drawable.ic_wx_rainy_5, R.drawable.ic_wx_rainy_5),
                Triple(65, R.drawable.ic_wx_rainy_6, R.drawable.ic_wx_rainy_6),
                Triple(66, R.drawable.ic_wx_rainy_5, R.drawable.ic_wx_rainy_5),
                Triple(67, R.drawable.ic_wx_rainy_6, R.drawable.ic_wx_rainy_6),
                Triple(71, R.drawable.ic_wx_snowy_4, R.drawable.ic_wx_snowy_4),
                Triple(73, R.drawable.ic_wx_snowy_5, R.drawable.ic_wx_snowy_5),
                Triple(75, R.drawable.ic_wx_snowy_6, R.drawable.ic_wx_snowy_6),
                Triple(77, R.drawable.ic_wx_snowy_4, R.drawable.ic_wx_snowy_4),
                Triple(80, R.drawable.ic_wx_rainy_2, R.drawable.ic_wx_rainy_4),
                Triple(81, R.drawable.ic_wx_rainy_3, R.drawable.ic_wx_rainy_5),
                Triple(82, R.drawable.ic_wx_rainy_6, R.drawable.ic_wx_rainy_6),
                Triple(85, R.drawable.ic_wx_snowy_2, R.drawable.ic_wx_snowy_4),
                Triple(86, R.drawable.ic_wx_snowy_3, R.drawable.ic_wx_snowy_6),
                Triple(95, R.drawable.ic_wx_thunder, R.drawable.ic_wx_thunder),
                Triple(96, R.drawable.ic_wx_thunder, R.drawable.ic_wx_thunder),
                Triple(97, R.drawable.ic_wx_thunder, R.drawable.ic_wx_thunder),
                Triple(99, R.drawable.ic_wx_thunder, R.drawable.ic_wx_thunder),
            )
        expected.forEach { (code, dayIcon, nightIcon) ->
            assertEquals("WMO $code day icon", dayIcon, weatherLook(code, true).icon)
            assertEquals("WMO $code night icon", nightIcon, weatherLook(code, false).icon)
        }
    }

    @Test
    fun `unknown code falls back to cloud`() {
        assertEquals(R.string.weather_generic, weatherLook(42, true).label)
        assertEquals(R.drawable.ic_wx_cloudy, weatherLook(42, true).icon)
        assertEquals(R.string.weather_generic, weatherLook(42, false).label)
        assertEquals(R.drawable.ic_wx_cloudy, weatherLook(42, false).icon)
    }

    @Test
    fun `missing snapshot falls back to cloud with unavailable label`() {
        val look = weatherLook(null)
        assertEquals(R.drawable.ic_wx_cloudy, look.icon)
        assertEquals(R.string.ambient_value_unavailable, look.label)
        assertEquals(
            weatherLook(2, false),
            weatherLook(WeatherSnapshot(code = 2, isDay = false, sunriseMinute = 0, sunsetMinute = 0)),
        )
    }

    @Test
    fun `temperature renders degrees or nothing`() {
        assertEquals("25°C", temperatureText(25))
        assertNull(temperatureText(null))
    }

    @Test
    fun `precipitation nudges clear codes toward precipitation`() {
        assertEquals(1, effectiveWeatherCode(1, 0.0))
        assertEquals(0, effectiveWeatherCode(0, 0.05))
        assertEquals(51, effectiveWeatherCode(1, 0.1))
        assertEquals(51, effectiveWeatherCode(3, 0.9))
        assertEquals(61, effectiveWeatherCode(1, 1.0))
        assertEquals(61, effectiveWeatherCode(2, 5.5))
        assertEquals(63, effectiveWeatherCode(63, 3.0))
        assertEquals(95, effectiveWeatherCode(95, 2.0))
    }
}
