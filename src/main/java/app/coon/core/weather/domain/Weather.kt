@file:Suppress("MagicNumber")

package app.coon.core.weather.domain

import app.coon.R

data class WeatherSnapshot(
    val code: Int,
    val isDay: Boolean,
    val sunriseMinute: Int,
    val sunsetMinute: Int,
    val precipitationMm: Double = 0.0,
)

data class WeatherRecord(
    val snapshot: WeatherSnapshot,
    val fetchedAtMillis: Long,
    val observedAtMillis: Long,
    val latitude: Double,
    val longitude: Double,
)

data class WeatherLook(
    val icon: Int,
    val label: Int,
)

fun weatherLook(
    code: Int,
    isDay: Boolean,
): WeatherLook {
    if (!isDay) NIGHT_LOOKS[code]?.let { return it }
    return DAY_LOOKS[code] ?: WeatherLook(R.drawable.ic_wx_cloudy, R.string.weather_generic)
}

fun weatherLook(snapshot: WeatherSnapshot?): WeatherLook =
    snapshot?.let { weatherLook(it.code, it.isDay) }
        ?: WeatherLook(R.drawable.ic_wx_cloudy, R.string.ambient_value_unavailable)

fun temperatureText(celsius: Int?): String? = celsius?.let { "$it°C" }

/**
 * Open-Meteo model often keeps WMO code clear/cloudy while light precipitation already falls
 * (ground-truth drizzle). Nudge clear/cloudy codes toward drizzle/rain using observed precipitation.
 */
fun effectiveWeatherCode(
    code: Int,
    precipitationMm: Double,
): Int =
    when {
        code > OVERCAST_CODE_MAX || precipitationMm < DRIZZLE_MIN_MM -> code
        precipitationMm >= RAIN_MIN_MM -> CODE_RAIN
        else -> CODE_DRIZZLE
    }

// Weather icons: amCharts free animated SVG weather icons (https://www.amcharts.com/free-animated-svg-weather-icons/), CC BY 4.0.
private val DAY_LOOKS =
    mapOf(
        0 to WeatherLook(R.drawable.ic_wx_day, R.string.weather_clear),
        1 to WeatherLook(R.drawable.ic_wx_cloudy_day_1, R.string.weather_mainly_clear),
        2 to WeatherLook(R.drawable.ic_wx_cloudy_day_2, R.string.weather_partly),
        3 to WeatherLook(R.drawable.ic_wx_cloudy, R.string.weather_cloudy),
        45 to WeatherLook(R.drawable.ic_wx_cloudy, R.string.weather_fog),
        48 to WeatherLook(R.drawable.ic_wx_cloudy, R.string.weather_fog_freezing),
        51 to WeatherLook(R.drawable.ic_wx_rainy_4, R.string.weather_drizzle_light),
        53 to WeatherLook(R.drawable.ic_wx_rainy_4, R.string.weather_drizzle),
        55 to WeatherLook(R.drawable.ic_wx_rainy_5, R.string.weather_drizzle_heavy),
        56 to WeatherLook(R.drawable.ic_wx_rainy_4, R.string.weather_drizzle_freezing),
        57 to WeatherLook(R.drawable.ic_wx_rainy_5, R.string.weather_drizzle_freezing_heavy),
        61 to WeatherLook(R.drawable.ic_wx_rainy_4, R.string.weather_rain_light),
        63 to WeatherLook(R.drawable.ic_wx_rainy_5, R.string.weather_rain),
        65 to WeatherLook(R.drawable.ic_wx_rainy_6, R.string.weather_rain_heavy),
        66 to WeatherLook(R.drawable.ic_wx_rainy_5, R.string.weather_rain_freezing),
        67 to WeatherLook(R.drawable.ic_wx_rainy_6, R.string.weather_rain_freezing_heavy),
        71 to WeatherLook(R.drawable.ic_wx_snowy_4, R.string.weather_snow_light),
        73 to WeatherLook(R.drawable.ic_wx_snowy_5, R.string.weather_snow),
        75 to WeatherLook(R.drawable.ic_wx_snowy_6, R.string.weather_snow_heavy),
        77 to WeatherLook(R.drawable.ic_wx_snowy_4, R.string.weather_snow_grains),
        80 to WeatherLook(R.drawable.ic_wx_rainy_2, R.string.weather_shower_light),
        81 to WeatherLook(R.drawable.ic_wx_rainy_3, R.string.weather_shower),
        82 to WeatherLook(R.drawable.ic_wx_rainy_6, R.string.weather_shower_violent),
        85 to WeatherLook(R.drawable.ic_wx_snowy_2, R.string.weather_snow_shower),
        86 to WeatherLook(R.drawable.ic_wx_snowy_3, R.string.weather_snow_shower_heavy),
        95 to WeatherLook(R.drawable.ic_wx_thunder, R.string.weather_thunder),
        96 to WeatherLook(R.drawable.ic_wx_thunder, R.string.weather_thunder_hail),
        97 to WeatherLook(R.drawable.ic_wx_thunder, R.string.weather_thunder_heavy),
        99 to WeatherLook(R.drawable.ic_wx_thunder, R.string.weather_thunder_hail_heavy),
    )

private val NIGHT_LOOKS =
    mapOf(
        0 to WeatherLook(R.drawable.ic_wx_night, R.string.weather_clear),
        1 to WeatherLook(R.drawable.ic_wx_cloudy_night_1, R.string.weather_mainly_clear),
        2 to WeatherLook(R.drawable.ic_wx_cloudy_night_2, R.string.weather_partly),
        80 to WeatherLook(R.drawable.ic_wx_rainy_4, R.string.weather_shower_light),
        81 to WeatherLook(R.drawable.ic_wx_rainy_5, R.string.weather_shower),
        85 to WeatherLook(R.drawable.ic_wx_snowy_4, R.string.weather_snow_shower),
        86 to WeatherLook(R.drawable.ic_wx_snowy_6, R.string.weather_snow_shower_heavy),
    )

private const val OVERCAST_CODE_MAX = 3

private const val DRIZZLE_MIN_MM = 0.1

private const val RAIN_MIN_MM = 1.0

private const val CODE_DRIZZLE = 51

private const val CODE_RAIN = 61
