package app.coon.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import app.coon.R
import app.coon.core.connectivity.data.datasource.system.ConnectivityDataSource
import app.coon.core.ui.SessionLifecycle
import app.coon.core.ui.StateHolderCore
import app.coon.core.weather.data.WeatherRepository
import app.coon.feature.home.data.datasource.system.ClimateDataSource
import app.coon.feature.home.data.datasource.system.ProjectionDataSource
import app.coon.feature.home.data.datasource.system.SystemThemeDataSource
import app.coon.feature.home.data.datasource.system.VehicleControlsDataSource
import app.coon.feature.home.data.datasource.system.VehicleStatusDataSource
import app.coon.feature.home.domain.ProjectionTarget
import app.coon.feature.home.ui.AmbientStatusStateHolder
import app.coon.feature.home.ui.ClimateStateHolder
import app.coon.feature.home.ui.HomeEvent
import app.coon.feature.home.ui.HomeScreen
import app.coon.feature.home.ui.HomeStateHolder
import app.coon.feature.home.ui.VehicleControlsStateHolder
import app.coon.feature.home.ui.VehicleStatusStateHolder
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

class HomeSession(
    private val context: Context,
    source: SystemThemeDataSource,
    connectivity: ConnectivityDataSource,
    projection: ProjectionDataSource,
    vehicleSource: VehicleStatusDataSource,
    climateSource: ClimateDataSource,
    controlsSource: VehicleControlsDataSource,
    weatherSource: WeatherRepository,
    onPaintChanged: (Int) -> Unit,
) : Session {
    private val holder = HomeStateHolder(source, connectivity, projection)
    private val vehicle = VehicleStatusStateHolder(vehicleSource)
    private val climate = ClimateStateHolder(climateSource)
    private val controls = VehicleControlsStateHolder(controlsSource)
    private val ambient =
        AmbientStatusStateHolder(
            now = System::currentTimeMillis,
            scheduleTick = { delay, action ->
                val task = Runnable(action)
                handler.postDelayed(task, delay)
                val cancel: () -> Unit = { handler.removeCallbacks(task) }
                cancel
            },
            weather = weatherSource,
        )
    private val distanceFormat = NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN"))
    private val consumptionFormat =
        NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).apply {
            minimumFractionDigits = 1
            maximumFractionDigits = 1
        }
    private val handler = Handler(Looper.getMainLooper())
    override val screen =
        HomeScreen(
            context,
            holder::cycleTheme,
            onPaintChanged,
            holder::openWifi,
            holder::openBluetooth,
            { holder.onProjectionTileClicked(ProjectionTarget.ANDROID_AUTO) },
            { holder.onProjectionTileClicked(ProjectionTarget.CARPLAY) },
            climate::toggleFace,
            climate::toggleLeg,
            { climate.cycleSeat(true) },
            { climate.cycleSeat(false) },
            controls::toggle,
        )
    private val lifecycle: SessionLifecycle =
        SessionLifecycle(
            listOf(
                {
                    holder.startRendering(screen::render)
                    holder.observeEvents(::drainEvents)
                } to holder::stop,
                { startVehicle() } to vehicle::stop,
                {
                    climate.startRendering(screen.climateCard::render)
                } to climate::stop,
                {
                    controls.startRendering(screen::renderControls)
                } to controls::stop,
                {
                    ambient.observeState(screen.ambientCard::render)
                    ambient.start()
                } to ambient::stop,
            ),
        )

    override fun start() {
        lifecycle.start()
        drainEvents()
    }

    private fun startVehicle() {
        var reportedErrors = emptyList<String>()
        vehicle.startRendering { state ->
            val status = state.status
            screen.vehicleCard.render(
                listOf(status.frontLeftKpa, status.frontRightKpa, status.rearLeftKpa, status.rearRightKpa),
                status.rangeKm?.toInt(),
                status.fuelPercent,
                status.odometerKm?.let { distanceFormat.format(it.toDouble()) },
                status.subtotalLitresPer100Km?.let { consumptionFormat.format(it.toDouble()) },
            )
            screen.ambientCard.renderOutsideTemperature(status.outsideTemperatureC?.roundToInt())
            state.integrationErrors.filterNot(reportedErrors::contains).forEach { Log.e("CoonVehicleStatus", it) }
            reportedErrors = state.integrationErrors
        }
    }

    fun refreshConnectivity() {
        holder.refreshConnectivity()
    }

    private fun drainEvents() = holder.drainEvents(::handleEvent)

    private fun handleEvent(event: HomeEvent) {
        try {
            when (event) {
                HomeEvent.OpenWifi -> context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                HomeEvent.OpenBluetooth -> context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                is HomeEvent.OpenProjection -> context.startActivity(projectionIntent(event.target))
                HomeEvent.ProjectionNeedsCable ->
                    Toast.makeText(context, R.string.projection_prompt_usb, Toast.LENGTH_SHORT).show()
            }
        } catch (error: ActivityNotFoundException) {
            Log.e("CoonConnectivity", "Unable to handle Home connectivity event: $event", error)
        }
    }

    private fun projectionIntent(target: ProjectionTarget): Intent {
        val className =
            when (target) {
                ProjectionTarget.ANDROID_AUTO -> "com.njda.adapter.view.AutoMainActivity"
                ProjectionTarget.CARPLAY -> "com.njda.adapter.view.CarplayMainActivity"
            }
        return Intent().setClassName("com.njda.adapter", className).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    override fun stop() = lifecycle.stop()

    override fun destroy() {
        lifecycle.destroy()
        holder.destroy()
        vehicle.destroy()
        climate.destroy()
        controls.destroy()
        ambient.destroy()
    }
}

internal fun <S> StateHolderCore<S>.startRendering(render: (S) -> Unit) {
    start()
    observeState(render)
}
