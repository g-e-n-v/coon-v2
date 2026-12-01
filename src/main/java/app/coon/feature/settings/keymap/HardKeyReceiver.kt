package app.coon.feature.settings.keymap

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import app.coon.CoonApplication

/**
 * Nhận event phím vô lăng thô do KeyServer đã vá forward qua ordered broadcast
 * [ACTION_HARD_KEY_EVENT] (extras `key`/`state`). Claim bằng resultCode != 0 để
 * nuốt hành vi factory; không claim thì Bridge trong KeyServer chạy onDisposeDefault.
 *
 * Manifest khai báo `android:permission="android.permission.INTERACT_ACROSS_USERS_FULL"`
 * (signature, KeyServer giữ sẵn từ factory) nên app lạ không thể spoof broadcast
 * để ghi VHAL; adb root vẫn giả lập được để debug.
 */
class HardKeyReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != ACTION_HARD_KEY_EVENT) return
        val key =
            SteeringKey.fromWire(intent.getStringExtra(EXTRA_KEY))
        if (key == null) {
            Log.w(TAG, "malformed key=${intent.getStringExtra(EXTRA_KEY)}")
            return
        }
        val state = intent.getIntExtra(EXTRA_STATE, -1)
        if (state !in HardKeyState.ALL) {
            Log.w(TAG, "malformed state=$state key=$key")
            return
        }

        val app = context.applicationContext as? CoonApplication ?: return
        val keymap = app.container.steeringKeymap
        if (!keymap.shouldClaim(key.group)) return
        resultCode = RESULT_CLAIMED
        keymap.dispatch(key.group, state)
    }

    private companion object {
        private const val TAG = "CoonSteering"

        /** Ordered-broadcast result code đánh dấu event đã bị Coon claim. */
        const val RESULT_CLAIMED = 1

        const val ACTION_HARD_KEY_EVENT = "app.coon.intent.action.HARD_KEY_EVENT"
        const val EXTRA_KEY = "key"
        const val EXTRA_STATE = "state"
    }
}
