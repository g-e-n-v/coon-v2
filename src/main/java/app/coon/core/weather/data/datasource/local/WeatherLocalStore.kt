package app.coon.core.weather.data.datasource.local

import app.coon.core.weather.domain.WeatherRecord
import app.coon.core.weather.domain.WeatherSnapshot
import java.io.File

class WeatherLocalStore(
    private val file: File,
) {
    fun load(): WeatherRecord? =
        file.takeIf(File::exists)?.let { source ->
            runCatching { WeatherRecordCodec.decode(source.readText()) }.getOrNull()
        }

    fun save(record: WeatherRecord) {
        runCatching {
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(WeatherRecordCodec.encode(record))
            if (!tmp.renameTo(file)) {
                file.delete()
                tmp.renameTo(file)
            }
        }
    }
}

internal object WeatherRecordCodec {
    fun encode(record: WeatherRecord): String {
        val snapshot = record.snapshot
        return buildString {
            appendLine("$VERSION=$VERSION_VALUE")
            appendLine("$LATITUDE=${record.latitude}")
            appendLine("$LONGITUDE=${record.longitude}")
            appendLine("$FETCHED_AT=${record.fetchedAtMillis}")
            appendLine("$OBSERVED_AT=${record.observedAtMillis}")
            appendLine("$CODE=${snapshot.code}")
            appendLine("$IS_DAY=${if (snapshot.isDay) 1 else 0}")
            appendLine("$SUNRISE=${snapshot.sunriseMinute}")
            appendLine("$SUNSET=${snapshot.sunsetMinute}")
            appendLine("$PRECIPITATION=${snapshot.precipitationMm}")
        }
    }

    fun decode(text: String): WeatherRecord? =
        runCatching {
            val fields = parseFields(text)
            require(fields[VERSION] == VERSION_VALUE)
            val snapshot =
                WeatherSnapshot(
                    code = fields.getValue(CODE).toInt(),
                    isDay = fields.getValue(IS_DAY).toInt() == 1,
                    sunriseMinute = fields.getValue(SUNRISE).toInt(),
                    sunsetMinute = fields.getValue(SUNSET).toInt(),
                    precipitationMm = fields.getValue(PRECIPITATION).toDouble(),
                )
            WeatherRecord(
                snapshot = snapshot,
                fetchedAtMillis = fields.getValue(FETCHED_AT).toLong(),
                observedAtMillis = fields.getValue(OBSERVED_AT).toLong(),
                latitude = fields.getValue(LATITUDE).toDouble(),
                longitude = fields.getValue(LONGITUDE).toDouble(),
            )
        }.getOrNull()

    private fun parseFields(text: String): Map<String, String> {
        val fields = mutableMapOf<String, String>()
        for (line in text.lines()) {
            val separator = line.indexOf('=')
            if (separator > 0) {
                fields[line.substring(0, separator)] = line.substring(separator + 1)
            }
        }
        return fields
    }

    private const val VERSION = "v"
    private const val VERSION_VALUE = "1"
    private const val LATITUDE = "lat"
    private const val LONGITUDE = "lon"
    private const val FETCHED_AT = "fetched"
    private const val OBSERVED_AT = "observed"
    private const val CODE = "code"
    private const val IS_DAY = "day"
    private const val SUNRISE = "sunrise"
    private const val SUNSET = "sunset"
    private const val PRECIPITATION = "precip"
}
