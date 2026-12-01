package app.coon.feature.settings.keymap

import app.coon.feature.settings.domain.SteeringAction
import app.coon.feature.settings.domain.SteeringGesture
import app.coon.feature.settings.domain.SteeringGroup
import app.coon.feature.settings.domain.SteeringSlot

/**
 * Truy xuất gán phím theo (nhóm, cử chỉ) đọc trực tiếp prefs mỗi lần hỏi:
 * đổi gán trong Cài đặt có hiệu lực ngay trên event kế tiếp, không cần cache
 * invalidate. Giá trị thiếu/hỏng hội tụ về bộ mặc định của [SteeringSlot].
 */
class SteeringMapping(
    private val read: (group: String, gesture: String) -> String?,
) {
    fun action(
        group: SteeringGroup,
        gesture: SteeringGesture,
    ): SteeringAction {
        val stored =
            read(group.name, gesture.name)
                ?.let { runCatching { SteeringAction.valueOf(it) }.getOrNull() }
        return stored ?: default(group, gesture)
    }

    /**
     * Phím bị claim (KeyServer nuốt hành vi factory) chỉ khi có ít nhất một slot
     * gán hành động native. NONE/MEDIA_SOURCE không đủ điều kiện: MEDIA_SOURCE
     * chỉ thực thi được bởi hành vi factory của KeyServer (switchAudioSource),
     * nên phím có toàn slot NONE/MEDIA_SOURCE nhường nguyên event cho factory.
     */
    fun shouldClaim(group: SteeringGroup): Boolean = SteeringGesture.entries.any { action(group, it).isNative() }

    companion object {
        val DEFAULT_ACTION: Map<Pair<SteeringGroup, SteeringGesture>, SteeringAction> =
            SteeringSlot.DEFAULTS.associate { (it.group to it.gesture) to it.action }

        fun default(
            group: SteeringGroup,
            gesture: SteeringGesture,
        ): SteeringAction = DEFAULT_ACTION[group to gesture] ?: SteeringAction.NONE
    }
}

/** Hành động thực thi được ngay trong Coon, không cần đi qua KeyServer factory. */
fun SteeringAction.isNative(): Boolean = this != SteeringAction.NONE && this != SteeringAction.MEDIA_SOURCE
