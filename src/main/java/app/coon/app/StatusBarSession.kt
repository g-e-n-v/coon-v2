package app.coon.app

import app.coon.core.connectivity.data.datasource.system.ConnectivityDataSource
import app.coon.core.ui.SessionLifecycle
import app.coon.core.weather.data.WeatherRepository
import app.coon.feature.home.data.datasource.system.VehicleStatusDataSource
import kotlin.math.roundToInt

internal class StatusBarSession(
    private val weather: WeatherRepository,
    private val connectivity: ConnectivityDataSource,
    private val vehicle: VehicleStatusDataSource,
    val bar: CoonStatusBar,
) {
    private val cleanups = mutableListOf<() -> Unit>()
    private val lifecycle =
        SessionLifecycle(
            listOf(
                {
                    cleanups += weather.observe { record -> bar.renderWeather(record?.snapshot) }
                    cleanups += connectivity.observe(bar::updateConnectivity)
                    connectivity.refresh()
                    cleanups +=
                        vehicle.observe { state ->
                            bar.updateTemperature(state.status.outsideTemperatureC?.roundToInt())
                        }
                } to {
                    cleanups.asReversed().forEach { it() }
                    cleanups.clear()
                },
            ),
        )

    fun start() = lifecycle.start()

    fun stop() = lifecycle.stop()
}
