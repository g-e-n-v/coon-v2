package app.coon.feature.settings.data.datasource.local

import android.content.Context

class CoonSettingsLocalDataSource(
    context: Context,
) {
    private val prefs =
        context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun autoStartEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_START, DEFAULT_AUTO_START)

    fun setAutoStartEnabled(value: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_START, value).apply()
    }

    fun wifiBootEnabled(): Boolean = prefs.getBoolean(KEY_WIFI_BOOT, DEFAULT_WIFI_BOOT)

    fun setWifiBootEnabled(value: Boolean) {
        prefs.edit().putBoolean(KEY_WIFI_BOOT, value).apply()
    }

    fun steeringAction(
        group: String,
        gesture: String,
    ): String? = prefs.getString(steeringKey(group, gesture), null)

    fun setSteeringAction(
        group: String,
        gesture: String,
        action: String,
    ) {
        prefs.edit().putString(steeringKey(group, gesture), action).apply()
    }

    fun clearSteeringActions() {
        val editor = prefs.edit()
        prefs.all.keys
            .filter { it.startsWith(KEY_STEERING_PREFIX) }
            .forEach { editor.remove(it) }
        editor.apply()
    }

    private fun steeringKey(
        group: String,
        gesture: String,
    ): String = KEY_STEERING_PREFIX + group + "_" + gesture

    companion object {
        internal const val DEFAULT_AUTO_START = true

        // Mặc định tắt: checklist §4 cấm tự điều khiển radio theo nguồn xe,
        // chỉ bật lại Wi-Fi khi người dùng chọn trong Cài đặt.
        internal const val DEFAULT_WIFI_BOOT = false

        private const val PREFERENCES = "coon_settings"
        private const val KEY_AUTO_START = "autostart_enabled"
        private const val KEY_WIFI_BOOT = "wifi_boot_enabled"
        private const val KEY_STEERING_PREFIX = "steering_action_"
    }
}
