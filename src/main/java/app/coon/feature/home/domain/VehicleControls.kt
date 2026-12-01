package app.coon.feature.home.domain

enum class VehicleControlKey {
    HILL_DESCENT,
    AUTO_HOLD,
    ESC_OFF,
    INTERIOR_LIGHT,
    WIRELESS_CHARGE,
}

/**
 * Nguồn chuẩn của các điều khiển này là xe; Coon không lưu preference.
 * level == null nghĩa là chưa đọc được giá trị hợp lệ.
 * enabled theo panel OEM (BaseFuncLiveData.mActive): chỉ true khi property status == 0
 * (status 1 = gate ACC/engine khi tắt máy, status 3 = gate config).
 */
data class VehicleControl(
    val level: Int?,
    val pending: Boolean = false,
    val enabled: Boolean = false,
)

data class VehicleControlsState(
    val connected: Boolean = false,
    val hillDescent: VehicleControl = VehicleControl(null),
    val autoHold: VehicleControl = VehicleControl(null),
    val escOff: VehicleControl = VehicleControl(null),
    val interiorLight: VehicleControl = VehicleControl(null),
    val wirelessCharge: VehicleControl = VehicleControl(null),
) {
    operator fun get(key: VehicleControlKey): VehicleControl =
        when (key) {
            VehicleControlKey.HILL_DESCENT -> hillDescent
            VehicleControlKey.AUTO_HOLD -> autoHold
            VehicleControlKey.ESC_OFF -> escOff
            VehicleControlKey.INTERIOR_LIGHT -> interiorLight
            VehicleControlKey.WIRELESS_CHARGE -> wirelessCharge
        }
}

object VehicleControlsPolicy {
    const val LEVEL_OFF = 0
    const val LEVEL_ON = 1

    fun toggle(current: Int): Int = if (current > LEVEL_OFF) LEVEL_OFF else LEVEL_ON
}
