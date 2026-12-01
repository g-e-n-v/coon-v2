package app.coon.feature.settings.keymap

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import app.coon.MainActivity
import app.coon.core.data.datasource.system.SessionRuntime
import app.coon.core.data.datasource.system.systemSessionRuntime
import app.coon.core.vehicle.AndroidVehicleLink
import app.coon.core.vehicle.VehicleLink
import app.coon.feature.settings.data.datasource.local.CoonSettingsLocalDataSource
import app.coon.feature.settings.domain.SteeringAction
import app.coon.feature.settings.domain.SteeringGesture
import app.coon.feature.settings.domain.SteeringGroup
import java.util.concurrent.Executor
import java.util.concurrent.Executors

class SteeringKeymapController(
    context: Context,
    private val worker: Executor = Executors.newSingleThreadExecutor(),
    vehicleFactory: (SessionRuntime) -> VehicleLink = { AndroidVehicleLink(context.applicationContext, it) },
    runtimeFactory: () -> SessionRuntime = ::systemSessionRuntime,
) {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val mapping = SteeringMapping(CoonSettingsLocalDataSource(context)::steeringAction)
    private val detector =
        SteeringGestureDetector(
            slotMapped = { group, gesture -> mapping.action(group, gesture).isNative() },
            onGesture = { group, gesture -> onGesture(group, gesture) },
        )
    private val actions =
        SteeringActions(
            vehicleFactory = vehicleFactory,
            launch = ::launch,
            diagnostic = { message, error ->
                if (error == null) Log.i(TAG, message) else Log.w(TAG, message, error)
            },
            runtimeFactory = runtimeFactory,
        )

    fun dispatch(
        group: SteeringGroup,
        state: Int,
    ) {
        detector.onState(group, state)
    }

    fun shouldClaim(group: SteeringGroup): Boolean = mapping.shouldClaim(group)

    private fun onGesture(
        group: SteeringGroup,
        gesture: SteeringGesture,
    ) {
        val action = mapping.action(group, gesture)
        Log.i(TAG, "key=$group gesture=$gesture -> $action")
        if (!action.isNative()) return
        worker.execute { actions.execute(action) }
    }

    private fun launch(action: SteeringAction): Boolean =
        startActivity {
            when (action) {
                SteeringAction.GO_HOME -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                SteeringAction.CAMERA_360 -> Intent().setClassName(AVM_PACKAGE, AVM_ACTIVITY)
                SteeringAction.OPEN_COON -> Intent(appContext, MainActivity::class.java)
                SteeringAction.CAR_SETTINGS -> Intent().setClassName(CAR_SETTINGS_PACKAGE, CAR_SETTINGS_ACTIVITY)
                SteeringAction.ANDROID_AUTO -> appContext.packageManager.getLaunchIntentForPackage(ANDROID_AUTO_PACKAGE)
                else -> null
            }?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    private fun startActivity(intent: () -> Intent?): Boolean {
        val resolved = intent() ?: return false
        main.post {
            runCatching { appContext.startActivity(resolved) }
                .onFailure { Log.w(TAG, "startActivity failed for $resolved") }
        }
        return true
    }

    private companion object {
        const val TAG = "CoonSteering"
        const val AVM_PACKAGE = "com.ecarx.parking"
        const val AVM_ACTIVITY = "com.ecarx.parking.MainAvmActivity"
        const val CAR_SETTINGS_PACKAGE = "com.flyme.auto.settings"
        const val CAR_SETTINGS_ACTIVITY = "com.flyme.auto.settings.SettingsActivity"
        const val ANDROID_AUTO_PACKAGE = "com.google.android.projection.gearhead"
    }
}
