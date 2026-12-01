package app.coon.feature.home.ui

import app.coon.core.ui.StateHolderCore
import app.coon.core.weather.data.WeatherRepository
import app.coon.core.weather.domain.WeatherSnapshot
import app.coon.feature.home.domain.AmbientClock
import java.util.TimeZone

data class AmbientStatusUiState(
    val clock: AmbientClock? = null,
    val weather: WeatherSnapshot? = null,
    val updatedAtMillis: Long? = null,
    val updatedAtToday: Boolean = false,
)

class AmbientStatusStateHolder(
    private val now: () -> Long,
    private val scheduleTick: (Long, () -> Unit) -> (() -> Unit),
    private val weather: WeatherRepository?,
    private val zone: TimeZone = TimeZone.getDefault(),
) : StateHolderCore<AmbientStatusUiState>(defaultState = { AmbientStatusUiState() }) {
    private var cancelTick: (() -> Unit)? = null

    override fun register(token: Int) {
        val cleanup =
            weather?.observe { record ->
                if (isCurrent(token) && record != null) {
                    publish(
                        state.copy(
                            weather = record.snapshot,
                            updatedAtMillis = record.fetchedAtMillis,
                            updatedAtToday = isToday(record.fetchedAtMillis),
                        ),
                    )
                }
            }
        cleanup?.let(::track)
        tick()
    }

    private fun tick() {
        if (!isActive) return
        publish(
            AmbientStatusUiState(
                AmbientClock.from(now(), zone),
                state.weather,
                state.updatedAtMillis,
                isToday(state.updatedAtMillis),
            ),
        )
        cancelTick?.invoke()
        cancelTick = scheduleTick(TICK_MILLIS, ::tick)
    }

    override fun onStop() {
        cancelTick?.invoke()
        cancelTick = null
    }

    override fun onDestroy() {
        cancelTick?.invoke()
        cancelTick = null
    }

    private fun isToday(updatedAtMillis: Long?): Boolean = updatedAtMillis != null && dayIndex(now()) == dayIndex(updatedAtMillis)

    private fun dayIndex(millis: Long): Long = (millis + zone.getOffset(millis)) / MILLIS_PER_DAY

    private companion object {
        const val TICK_MILLIS = 10_000L
        const val MILLIS_PER_DAY = 86_400_000L
    }
}
