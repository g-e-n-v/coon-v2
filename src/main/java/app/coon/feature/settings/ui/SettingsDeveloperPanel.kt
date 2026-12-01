package app.coon.feature.settings.ui

import android.content.Context
import android.widget.LinearLayout
import app.coon.R

/** Panel Chế độ nhà phát triển: ba dòng bật tắt wifi-boot và ADB wifi/usb. */
internal class SettingsDeveloperPanel(
    context: Context,
    onWifiBoot: (Boolean) -> Unit,
    onAdbWifi: (Boolean) -> Unit,
    onAdbUsb: (Boolean) -> Unit,
) : LinearLayout(context) {
    private val wifiBootSwitch = SettingsSwitch(context)
    private val adbWifiSwitch = SettingsSwitch(context)
    private val adbUsbSwitch = SettingsSwitch(context)
    private val wifiBootRow =
        settingsToggleRow(
            context,
            R.string.settings_developer_wifi_boot_title,
            R.string.settings_developer_wifi_boot_description,
            wifiBootSwitch,
        ) { onWifiBoot(!wifiBootSwitch.value) }
    private val adbWifiRow =
        settingsToggleRow(
            context,
            R.string.settings_developer_adb_wifi_title,
            R.string.settings_developer_adb_wifi_description,
            adbWifiSwitch,
        ) { onAdbWifi(!adbWifiSwitch.value) }
    private val adbUsbRow =
        settingsToggleRow(
            context,
            R.string.settings_developer_adb_usb_title,
            R.string.settings_developer_adb_usb_description,
            adbUsbSwitch,
        ) { onAdbUsb(!adbUsbSwitch.value) }

    init {
        orientation = VERTICAL
        addView(wifiBootRow, LayoutParams(-1, SETTINGS_ROW_HEIGHT))
        addView(adbWifiRow, LayoutParams(-1, SETTINGS_ROW_HEIGHT))
        addView(adbUsbRow, LayoutParams(-1, SETTINGS_ROW_HEIGHT))
    }

    fun render(state: SettingsUiState) {
        wifiBootSwitch.setValue(state.wifiBoot)
        adbWifiSwitch.setValue(state.adbWifi)
        adbUsbSwitch.setValue(state.adbUsb)
    }

    fun rebindLocale() {
        wifiBootRow.rebindTexts(
            R.string.settings_developer_wifi_boot_title,
            R.string.settings_developer_wifi_boot_description,
        )
        adbWifiRow.rebindTexts(
            R.string.settings_developer_adb_wifi_title,
            R.string.settings_developer_adb_wifi_description,
        )
        adbUsbRow.rebindTexts(
            R.string.settings_developer_adb_usb_title,
            R.string.settings_developer_adb_usb_description,
        )
    }
}
