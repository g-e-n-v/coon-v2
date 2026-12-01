package app.coon.core.weather.data.datasource.remote

import android.util.Log
import java.net.HttpURLConnection
import java.net.URL
import java.util.TimeZone

fun interface WeatherRemote {
    /** Blocking fetch; null on any failure. */
    fun fetch(
        latitude: Double,
        longitude: Double,
    ): ParsedWeather?
}

class OpenMeteoRemote(
    private val zone: TimeZone = TimeZone.getDefault(),
    private val diagnostic: (String) -> Unit = { Log.i(TAG, it) },
) : WeatherRemote {
    @Suppress("TooGenericExceptionCaught") // Weather fetch degrades to keeping the last snapshot.
    override fun fetch(
        latitude: Double,
        longitude: Double,
    ): ParsedWeather? =
        try {
            val connection = URL(url(latitude, longitude)).openConnection() as HttpURLConnection
            connection.connectTimeout = CONNECT_TIMEOUT_MILLIS
            connection.readTimeout = READ_TIMEOUT_MILLIS
            try {
                check(connection.responseCode == HttpURLConnection.HTTP_OK) { "HTTP ${connection.responseCode}" }
                val body = connection.inputStream.use { it.readBytes() }
                check(body.size <= MAX_BODY_BYTES) { "Response exceeds size limit" }
                OpenMeteoParser.parse(body.toString(Charsets.UTF_8), zone.getOffset(System.currentTimeMillis()) / MILLIS_PER_MINUTE)
            } finally {
                connection.disconnect()
            }
        } catch (failure: Exception) {
            diagnostic("Weather refresh failed: ${failure.javaClass.simpleName}: ${failure.message}")
            null
        }

    private fun url(
        latitude: Double,
        longitude: Double,
    ): String =
        "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$latitude&longitude=$longitude" +
            "&current=weather_code,is_day,precipitation&daily=sunrise,sunset" +
            "&timezone=auto&forecast_days=1"

    companion object {
        private const val CONNECT_TIMEOUT_MILLIS = 15_000
        private const val READ_TIMEOUT_MILLIS = 20_000
        private const val MAX_BODY_BYTES = 1 shl 20
        private const val MILLIS_PER_MINUTE = 60_000
        private const val TAG = "CoonWeather"
    }
}
