package app.coon.core.weather.data.datasource.remote

import app.coon.core.weather.domain.WeatherSnapshot
import app.coon.core.weather.domain.effectiveWeatherCode
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.ZoneOffset

data class ParsedWeather(
    val snapshot: WeatherSnapshot,
    val observedAtMillis: Long,
)

internal object OpenMeteoParser {
    fun parse(
        body: String,
        deviceOffsetMinutes: Int,
    ): ParsedWeather = parseObject(decode(JSONObject(body)) as Map<*, *>, deviceOffsetMinutes)

    fun parseObject(
        root: Map<*, *>,
        deviceOffsetMinutes: Int,
    ): ParsedWeather {
        val current = root.obj("current")
        val daily = root.obj("daily")
        val locationOffsetSeconds = root.number("utc_offset_seconds")
        val shiftMinutes = deviceOffsetMinutes - (locationOffsetSeconds / SECONDS_PER_MINUTE).toInt()
        return ParsedWeather(
            snapshot =
                WeatherSnapshot(
                    code =
                        effectiveWeatherCode(
                            current.number("weather_code").toInt(),
                            current.decimal("precipitation"),
                        ),
                    isDay = current.number("is_day") == DAY_CODE,
                    sunriseMinute = minuteOfDay(daily.strings("sunrise").first()) + shiftMinutes,
                    sunsetMinute = minuteOfDay(daily.strings("sunset").first()) + shiftMinutes,
                    precipitationMm = current.decimal("precipitation"),
                ),
            observedAtMillis =
                LocalDateTime
                    .parse(current.string("time"))
                    .toInstant(ZoneOffset.ofTotalSeconds(locationOffsetSeconds.toInt()))
                    .toEpochMilli(),
        )
    }

    private fun minuteOfDay(isoLocalTime: String): Int {
        val time = isoLocalTime.substringAfter('T')
        val hour = time.substringBefore(':').toInt()
        val minute = time.substringAfter(':').substringBefore(':').toInt()
        return hour * MINUTES_PER_HOUR + minute
    }

    private fun decode(value: Any?): Any? =
        when (value) {
            is JSONObject -> value.keys().asSequence().associateWith { decode(value.get(it)) }
            is JSONArray -> (0 until value.length()).map { decode(value.get(it)) }
            JSONObject.NULL -> null
            else -> value
        }

    private fun Map<*, *>.obj(key: String): Map<*, *> = this[key] as? Map<*, *> ?: error("Expected object: $key")

    private fun Map<*, *>.number(key: String): Long {
        val value = this[key]
        require(value is Int || value is Long || value is Double) { "Invalid number: $key" }
        return (value as Number).toLong()
    }

    private fun Map<*, *>.decimal(key: String): Double = (this[key] as? Number)?.toDouble() ?: 0.0

    private fun Map<*, *>.string(key: String): String = this[key] as? String ?: error("Expected string: $key")

    private fun Map<*, *>.strings(key: String): List<String> =
        (this[key] as? List<*> ?: error("Missing array: $key")).map { it as? String ?: error("Expected string: $key") }

    private const val SECONDS_PER_MINUTE = 60L
    private const val MINUTES_PER_HOUR = 60
    private const val DAY_CODE = 1L
}
