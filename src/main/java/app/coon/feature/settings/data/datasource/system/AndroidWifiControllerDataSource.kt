package app.coon.feature.settings.data.datasource.system

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log

@Suppress("DEPRECATION") // setWifiEnabled deprecated từ API 29; HU khoá API 28.
class AndroidWifiControllerDataSource(
    context: Context,
) {
    private val wifi =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    fun isEnabled(): Boolean =
        try {
            wifi.isWifiEnabled
        } catch (error: Exception) {
            Log.e(TAG, "read wifi state failed", error)
            false
        }

    fun enable(): Boolean =
        try {
            wifi.isWifiEnabled = true
            wifi.isWifiEnabled
        } catch (error: Exception) {
            Log.e(TAG, "enable wifi failed", error)
            false
        }

    private companion object {
        const val TAG = "CoonSettings"
    }
}
