package app.coon.feature.settings.keymap

import app.coon.core.data.datasource.system.SessionRuntime
import app.coon.core.vehicle.VehicleLink
import app.coon.core.vehicle.VehiclePropertySpec
import app.coon.feature.settings.domain.SteeringAction

internal class SteeringActions(
    private val vehicleFactory: (SessionRuntime) -> VehicleLink,
    private val launch: (SteeringAction) -> Boolean,
    private val diagnostic: (String, Throwable?) -> Unit,
    runtimeFactory: () -> SessionRuntime,
    /** Giá trị hiện tại của sysprop VIDEO_REQUEST_AVM do AVM native công bố; -1 khi đọc lỗi. */
    private val avmVideoRequest: () -> Int = ::readVideoRequestAvm,
) {
    private val runtime by lazy(runtimeFactory)
    private var vehicle: VehicleLink? = null
    private var observing = false
    private var avmOpenHeuristic: Boolean? = null

    fun execute(action: SteeringAction) {
        when (action) {
            SteeringAction.GO_HOME -> {
                launch(action)
                runtime.dispatch {
                    if (readVehicle(PROP_GEAR) != GEAR_REVERSE && isAvmOpen()) writeVehicle(PROP_AVM_DISPLAY_SWITCH, AVM_COMMAND_HIDE)
                }
            }
            SteeringAction.CAMERA_360 -> runtime.dispatch { toggle360() }
            SteeringAction.OPEN_COON, SteeringAction.CAR_SETTINGS, SteeringAction.ANDROID_AUTO -> launch(action)
            else -> Unit
        }
    }

    private fun toggle360() {
        val video = avmVideoRequest()
        val showMode = if (video > 0) null else readVehicle(PROP_SHOW_MODE)
        val open =
            video > 0 ||
                showMode == AVM_SHOW_MANUAL ||
                showMode == AVM_SHOW_AUTO ||
                (showMode == null && (avmOpenHeuristic ?: false))
        diagnostic("toggle360 open=$open video=$video show=$showMode", null)
        if (open) {
            writeVehicle(PROP_AVM_DISPLAY_SWITCH, AVM_COMMAND_HIDE)
            avmOpenHeuristic = false
        } else {
            val launchPosted = launch(SteeringAction.CAMERA_360)
            if (launchPosted) avmOpenHeuristic = true
        }
    }

    /**
     * AVM tự công bố trạng thái hiển thị qua sysprop VIDEO_REQUEST_AVM
     * (AVMServiceImpl.getAvmCurrentStatus đọc cùng nguồn này), kể cả khi mở bởi
     * điều kiện xe như xinhan. INFO_ID_AVM_SHOW_MODE không phản ánh trạng thái đó
     * nên chỉ còn là nguồn phụ; heuristic launch chỉ dùng khi cả hai đều im lặng.
     */
    private fun isAvmOpen(): Boolean {
        val video = avmVideoRequest()
        if (video > 0) return true
        val showMode = readVehicle(PROP_SHOW_MODE)
        if (showMode != null) return showMode == AVM_SHOW_MANUAL || showMode == AVM_SHOW_AUTO
        return avmOpenHeuristic ?: false
    }

    private fun readVehicle(id: Int): Int? {
        val link = link() ?: return null
        return runCatching { link.readInt(id, AREA_GLOBAL) }
            .onFailure { diagnostic("vehicle read $id failed", it) }
            .getOrNull()
    }

    private fun writeVehicle(
        id: Int,
        value: Int,
    ) {
        val link = link() ?: return
        runCatching { link.writeInt(id, AREA_GLOBAL, value) }
            .onFailure { diagnostic("vehicle write $id failed", it) }
    }

    private fun link(): VehicleLink? {
        if (vehicle == null) vehicle = runCatching { vehicleFactory(runtime) }.getOrNull()
        val link = vehicle ?: return null
        if (!observing) {
            observing = true
            runCatching {
                link.observe(
                    listOf(
                        VehiclePropertySpec(PROP_SHOW_MODE, listOf(AREA_GLOBAL), VENDOR_PERMISSION, integer = true, static = true),
                        VehiclePropertySpec(PROP_GEAR, listOf(AREA_GLOBAL), VENDOR_PERMISSION, integer = true, static = true),
                    ),
                    onReading = {},
                    onPropertyError = { _, _ -> },
                    onConnected = {},
                    onDisconnected = {},
                    onSetupFailed = {},
                )
            }.onFailure { observing = false }
        }
        return link
    }

    private companion object {
        const val VENDOR_PERMISSION = "android.car.permission.CAR_VENDOR_EXTENSION"
        const val AREA_GLOBAL = 0
        const val PROP_SHOW_MODE = 557885032
        const val PROP_AVM_DISPLAY_SWITCH = 557885012
        const val PROP_GEAR = 0x11400401
        const val AVM_SHOW_MANUAL = 1
        const val AVM_SHOW_AUTO = 2
        const val AVM_COMMAND_HIDE = 4
        const val GEAR_REVERSE = 2
    }
}

private const val AVM_VIDEO_REQUEST_PROP = "VIDEO_REQUEST_AVM"

private fun readVideoRequestAvm(): Int =
    runCatching {
        val get =
            Class.forName("android.os.SystemProperties").getMethod("get", String::class.java, String::class.java)
        get.invoke(null, AVM_VIDEO_REQUEST_PROP, "-1") as? String
    }.getOrNull()?.toIntOrNull() ?: -1
