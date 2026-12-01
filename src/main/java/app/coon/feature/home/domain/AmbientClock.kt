package app.coon.feature.home.domain

import java.util.Calendar
import java.util.TimeZone

data class AmbientClock(
    val hour: Int,
    val minute: Int,
    val minuteOfDay: Int,
    val weekdayIndex: Int,
    val dayOfMonth: Int,
    val month: Int,
    val year: Int,
) {
    companion object {
        fun from(
            epochMillis: Long,
            zone: TimeZone,
        ): AmbientClock {
            val calendar = Calendar.getInstance(zone).apply { timeInMillis = epochMillis }
            val hour = calendar.get(Calendar.HOUR_OF_DAY)
            val minute = calendar.get(Calendar.MINUTE)
            return AmbientClock(
                hour = hour,
                minute = minute,
                minuteOfDay = hour * MINUTES_PER_HOUR + minute,
                weekdayIndex = calendar.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY,
                dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH),
                month = calendar.get(Calendar.MONTH) + MONTH_OFFSET,
                year = calendar.get(Calendar.YEAR),
            )
        }

        private const val MINUTES_PER_HOUR = 60
        private const val MONTH_OFFSET = 1
    }
}
