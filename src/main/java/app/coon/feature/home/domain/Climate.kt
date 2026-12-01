package app.coon.feature.home.domain

/**
 * Nguồn chuẩn của Điều hòa là xe; Coon không lưu preference và không áp giá trị khi launch.
 * level == null nghĩa là chưa đọc được giá trị hợp lệ — control bị khóa.
 */
data class ClimateControl(
    val level: Int?,
    val pending: Boolean = false,
)

data class ClimateState(
    val connected: Boolean = false,
    val face: ClimateControl = ClimateControl(null),
    val leg: ClimateControl = ClimateControl(null),
    val seatDriver: ClimateControl = ClimateControl(null),
    val seatPassenger: ClimateControl = ClimateControl(null),
)

/**
 * Hợp đồng API OEM IHU689G (xem .scratch/home-climate/research-hu-api.md, đã hash-verified AdapterAPIImpl):
 * hướng gió là một bitmask phía app (mặt=1, chân=2, kính=4) trên cùng cấp quạt; làm mát ghế là
 * hai area độc lập 0..3 với chu kỳ OEM 0→3→2→1→0 (tắt→cao→vừa→thấp→tắt).
 */
object ClimatePolicy {
    const val DIRECTION_FACE_BIT = 1
    const val DIRECTION_LEG_BIT = 2
    const val DIRECTION_WINDOW_BIT = 4
    const val SEAT_LEVEL_COUNT = 4

    fun hasFace(direction: Int): Boolean = direction and DIRECTION_FACE_BIT != 0

    fun hasLeg(direction: Int): Boolean = direction and DIRECTION_LEG_BIT != 0

    fun nextSeatLevel(current: Int): Int =
        if (current in 0 until SEAT_LEVEL_COUNT) (current + SEAT_LEVEL_COUNT - 1) % SEAT_LEVEL_COUNT else 0

    fun toggleFace(direction: Int): Int? = toggleBit(direction, DIRECTION_FACE_BIT)

    fun toggleLeg(direction: Int): Int? = toggleBit(direction, DIRECTION_LEG_BIT)

    private fun toggleBit(
        direction: Int,
        bit: Int,
    ): Int? {
        val next =
            if (direction and bit != 0) {
                direction and bit.inv()
            } else {
                direction or bit
            }
        return next.takeIf { it != 0 } // OEM không biểu diễn trạng thái cả mặt lẫn chân đều tắt
    }
}
