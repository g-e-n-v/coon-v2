package app.coon.feature.home.domain

import app.coon.R
import app.coon.core.weather.domain.WeatherSnapshot

data class SunEvent(
    val icon: Int,
    val label: Int,
    val minuteOfDay: Int?,
)

fun nextSunEvent(
    minuteOfDay: Int,
    weather: WeatherSnapshot?,
): SunEvent {
    if (weather != null) {
        val risen = minuteOfDay >= weather.sunriseMinute && minuteOfDay < weather.sunsetMinute
        return SunEvent(
            icon = if (risen) R.drawable.ic_sunset else R.drawable.ic_sunrise,
            label = if (risen) R.string.ambient_sunset else R.string.ambient_sunrise,
            minuteOfDay = if (risen) weather.sunsetMinute else weather.sunriseMinute,
        )
    }
    return SunEvent(
        icon = if (minuteOfDay < NOON_MINUTE) R.drawable.ic_sunrise else R.drawable.ic_sunset,
        label = R.string.ambient_sun_generic,
        minuteOfDay = null,
    )
}

private const val NOON_MINUTE = 720
