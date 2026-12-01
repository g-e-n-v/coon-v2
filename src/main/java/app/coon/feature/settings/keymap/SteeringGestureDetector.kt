package app.coon.feature.settings.keymap

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import app.coon.feature.settings.domain.SteeringGesture
import app.coon.feature.settings.domain.SteeringGroup

/**
 * Phân loại event thô của KeyServer đã vá thành SINGLE/DOUBLE/LONG.
 *
 * Event thật trên IHU689G (đo trên xe):
 *  - nhấn ngắn: PRESS(1) rồi CLICK(3) ~100ms sau, **không** có RELEASE(2).
 *  - giữ lâu: PRESS(1), thả mới có RELEASE(2), rồi một CLICK(3) rác ~0.5s sau.
 *
 * Khác detector của coon-lab cũ: SINGLE chỉ đợi cửa sổ double khi slot DOUBLE
 * của phím đó được gán hành động; nếu không, CLICK hợp lệ bắn SINGLE ngay —
 * nhấn đơn không có độ trễ 300ms. Tham chiếu [slotMapped] đọc mapping mới nhất
 * mỗi event nên đổi gán trong Cài đặt có hiệu lực tức thì.
 */
class SteeringGestureDetector(
    private val slotMapped: (SteeringGroup, SteeringGesture) -> Boolean,
    private val onGesture: (SteeringGroup, SteeringGesture) -> Unit,
    private val scheduler: Scheduler = Scheduler.REAL,
) {
    /** Đồng hồ monotonic + delayed callback; thay được để test thời gian ảo. */
    interface Scheduler {
        fun now(): Long

        fun post(
            runnable: Runnable,
            delayMs: Long,
        )

        fun cancel(runnable: Runnable)

        object REAL : Scheduler {
            private val handler = Handler(Looper.getMainLooper())

            // Monotonic: HU resync đồng hồ wall từ GPS/NTP, làm guard cửa sổ kéo giãn thất thường.
            override fun now(): Long = SystemClock.elapsedRealtime()

            override fun post(
                runnable: Runnable,
                delayMs: Long,
            ) {
                handler.postDelayed(runnable, delayMs)
            }

            override fun cancel(runnable: Runnable) {
                handler.removeCallbacks(runnable)
            }
        }
    }

    private class Track {
        var pressArmed = false
        var releasedSincePress = false
        var longFired = false
        var guardUntil = 0L
        var pendingSingle: Runnable? = null
        var pendingLong: Runnable? = null
    }

    private val tracks = mutableMapOf<SteeringGroup, Track>()

    fun onState(
        group: SteeringGroup,
        state: Int,
    ) {
        val track = tracks.getOrPut(group) { Track() }
        when (state) {
            HardKeyState.PRESS -> onPress(group, track)
            HardKeyState.CLICK -> onClick(group, track)
            HardKeyState.RELEASE -> onRelease(track)
        }
    }

    private fun onPress(
        group: SteeringGroup,
        track: Track,
    ) {
        track.pressArmed = true
        track.releasedSincePress = false
        track.longFired = false
        val pending = track.pendingSingle
        if (pending != null) {
            cancelSingle(track)
            track.pressArmed = false
            fire(group, SteeringGesture.DOUBLE)
            return
        }
        if (slotMapped(group, SteeringGesture.LONG)) armLong(group, track)
    }

    private fun onClick(
        group: SteeringGroup,
        track: Track,
    ) {
        if (scheduler.now() < track.guardUntil) {
            track.guardUntil = 0L
            return
        }
        if (!track.pressArmed || track.releasedSincePress) return
        // Chỉ click thuộc về lần press hiện tại được huỷ long-timer; click rác
        // sau long (đã bị guard nuốt ở nhánh trên) không được chạm timer mới.
        cancelLong(track)
        track.pressArmed = false
        if (slotMapped(group, SteeringGesture.DOUBLE)) {
            track.pendingSingle =
                Runnable {
                    track.pendingSingle = null
                    if (slotMapped(group, SteeringGesture.SINGLE)) fire(group, SteeringGesture.SINGLE)
                }.also { scheduler.post(it, SteeringKeyTiming.DOUBLE_WINDOW_MS) }
        } else if (slotMapped(group, SteeringGesture.SINGLE)) {
            fire(group, SteeringGesture.SINGLE)
        }
    }

    private fun onRelease(track: Track) {
        // RELEASE trùng lặp không được gia hạn guard trailing-click.
        if (track.releasedSincePress) return
        track.releasedSincePress = true
        cancelLong(track)
        if (track.longFired) track.guardUntil = scheduler.now() + SteeringKeyTiming.TRAILING_CLICK_GUARD_MS
    }

    private fun armLong(
        group: SteeringGroup,
        track: Track,
    ) {
        cancelLong(track)
        track.pendingLong =
            Runnable {
                track.pendingLong = null
                track.pressArmed = false
                track.longFired = true
                fire(group, SteeringGesture.LONG)
            }.also { scheduler.post(it, SteeringKeyTiming.LONG_PRESS_MS) }
    }

    private fun cancelSingle(track: Track) {
        track.pendingSingle?.let { scheduler.cancel(it) }
        track.pendingSingle = null
    }

    private fun cancelLong(track: Track) {
        track.pendingLong?.let { scheduler.cancel(it) }
        track.pendingLong = null
    }

    private fun fire(
        group: SteeringGroup,
        gesture: SteeringGesture,
    ) {
        onGesture(group, gesture)
    }
}
