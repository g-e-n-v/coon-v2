package app.coon.app

import android.content.Context
import app.coon.core.connectivity.data.datasource.system.AndroidConnectivityDataSource
import app.coon.core.connectivity.data.datasource.system.ConnectivityDataSource
import app.coon.core.data.datasource.system.ForegroundSources
import app.coon.core.data.datasource.system.PackageInstallerDataSource
import app.coon.core.data.datasource.system.systemSessionRuntime
import app.coon.core.permissions.data.datasource.system.AndroidPackagePermissionsDataSource
import app.coon.core.permissions.domain.GrantInstallPermissionsUseCase
import app.coon.core.vehicle.AndroidVehicleLink
import app.coon.core.vehicle.VehicleSessionOwner
import app.coon.core.vehicle.VehicleSessionResources
import app.coon.core.weather.data.WeatherRepository
import app.coon.core.weather.data.WeatherRepositoryImpl
import app.coon.core.weather.data.datasource.local.WeatherLocalStore
import app.coon.core.weather.data.datasource.remote.OpenMeteoRemote
import app.coon.core.weather.data.datasource.system.AndroidLocationFixSource
import app.coon.feature.apps.data.AndroidApkInstaller
import app.coon.feature.apps.data.ApkInstaller
import app.coon.feature.apps.data.AppsRepositoryImpl
import app.coon.feature.apps.data.datasource.system.AndroidAppsDataSource
import app.coon.feature.home.data.datasource.system.AndroidClimateDataSource
import app.coon.feature.home.data.datasource.system.AndroidProjectionDataSource
import app.coon.feature.home.data.datasource.system.AndroidSystemThemeDataSource
import app.coon.feature.home.data.datasource.system.AndroidVehicleControlsDataSource
import app.coon.feature.home.data.datasource.system.AndroidVehicleStatusDataSource
import app.coon.feature.home.data.datasource.system.ClimateDataSource
import app.coon.feature.home.data.datasource.system.ProjectionDataSource
import app.coon.feature.home.data.datasource.system.SystemThemeDataSource
import app.coon.feature.home.data.datasource.system.VehicleControlsDataSource
import app.coon.feature.home.data.datasource.system.VehicleStatusDataSource
import app.coon.feature.home.domain.VehicleStatusVerification
import app.coon.feature.hub.data.HubRepositoryImpl
import app.coon.feature.settings.data.SettingsRepositoryImpl
import app.coon.feature.settings.keymap.SteeringKeymapController
import java.io.File

class AppContainer(
    context: Context,
) {
    private val appContext = context.applicationContext
    val packageInstaller by lazy { PackageInstallerDataSource(appContext) }
    private val packagePermissions by lazy { AndroidPackagePermissionsDataSource(appContext) }
    val grantInstallPermissions by lazy { GrantInstallPermissionsUseCase(packagePermissions) }
    val hub by lazy { HubRepositoryImpl(appContext, packageInstaller, grantInstallPermissions) }
    private val appsSource by lazy { AndroidAppsDataSource(appContext) }
    val apkInstaller: ApkInstaller by lazy {
        AndroidApkInstaller(appContext, appsSource, packagePermissions, packageInstaller, grantInstallPermissions)
    }
    val apps by lazy { AppsRepositoryImpl(appsSource, packagePermissions, packageInstaller) }
    val settingsRepository by lazy { SettingsRepositoryImpl(appContext) }
    val steeringKeymap by lazy { SteeringKeymapController(appContext) }

    private val vehicleSessions =
        VehicleSessionOwner {
            val runtime = systemSessionRuntime()
            VehicleSessionResources(runtime, AndroidVehicleLink(appContext, runtime))
        }
    private val androidSystemTheme by lazy { AndroidSystemThemeDataSource(vehicleSessions) }
    private val foregroundSources = ForegroundSources()
    private val connectivitySource = lazy { AndroidConnectivityDataSource(appContext, foregroundSources) }
    private val projectionSource = lazy { AndroidProjectionDataSource(appContext, foregroundSources) }
    private val androidVehicleStatus by lazy {
        AndroidVehicleStatusDataSource(
            vehicleSessions,
            VehicleStatusVerification(pressureKpa = true, rangeKm = true, odometerKm = true, outsideTemperatureC = true),
        )
    }
    private val androidClimate by lazy { AndroidClimateDataSource(vehicleSessions) }
    private val androidVehicleControls by lazy { AndroidVehicleControlsDataSource(vehicleSessions) }
    private val weatherSource =
        lazy {
            WeatherRepositoryImpl(
                connectivity = connectivitySource.value,
                location = AndroidLocationFixSource(appContext),
                remote = OpenMeteoRemote(),
                local = WeatherLocalStore(File(appContext.filesDir, WEATHER_FILE)),
                sources = foregroundSources,
            )
        }

    val systemTheme: SystemThemeDataSource get() = androidSystemTheme
    val connectivity: ConnectivityDataSource get() = connectivitySource.value
    val projection: ProjectionDataSource get() = projectionSource.value
    val vehicleStatus: VehicleStatusDataSource get() = androidVehicleStatus
    val climate: ClimateDataSource get() = androidClimate
    val vehicleControls: VehicleControlsDataSource get() = androidVehicleControls
    val weather: WeatherRepository get() = weatherSource.value

    fun startSystemSessions() = vehicleSessions.start()

    fun stopSystemSessions() {
        vehicleSessions.stop()
        foregroundSources.releaseAll()
    }

    private companion object {
        const val WEATHER_FILE = "weather.json"
    }
}
