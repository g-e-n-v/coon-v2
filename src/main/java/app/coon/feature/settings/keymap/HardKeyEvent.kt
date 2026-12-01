package app.coon.feature.settings.keymap

import app.coon.feature.settings.domain.SteeringGroup

/**
 * Trạng thái event thô mà KeyServer đã vá forward qua ordered broadcast
 * `ACTION_HARD_KEY_EVENT` (extras: `key` = home|mode, `state` = int).
 * LongClick (4) không bao giờ xuất hiện trên dây — KeyServer không phát,
 * Coon tự đo ngưỡng giữ lâu.
 */
object HardKeyState {
    const val PRESS = 1
    const val RELEASE = 2
    const val CLICK = 3

    val ALL = intArrayOf(PRESS, RELEASE, CLICK)
}

/** Phím cứng trên dây ↔ nhóm trong UI Cài đặt. GELLY trên phím mang nhãn GEELY. */
enum class SteeringKey(
    val wire: String,
    val group: SteeringGroup,
) {
    HOME("home", SteeringGroup.GELLY),
    MODE("mode", SteeringGroup.MODE),
    ;

    companion object {
        fun fromWire(value: String?): SteeringKey? = entries.firstOrNull { it.wire == value }
    }
}

/** Hằng số dùng chung cho detector; khớp ngưỡng 0x4b0 mà KeyServer factory tự đo. */
object SteeringKeyTiming {
    const val LONG_PRESS_MS = 1200L
    const val DOUBLE_WINDOW_MS = 300L
    const val TRAILING_CLICK_GUARD_MS = 900L
}
