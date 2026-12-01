package app.coon.feature.settings.data.datasource.system

@Suppress("MagicNumber")
class AndroidAdbDataSource(
    private val properties: AndroidSystemPropertiesDataSource,
) {
    fun wifiEnabled(): Boolean = properties.get(PORT_PROPERTY)?.toIntOrNull()?.let { it > 0 } ?: false

    fun setWifiEnabled(enabled: Boolean): Boolean {
        properties.set(PORT_PROPERTY, if (enabled) PORT_ENABLED else PORT_DISABLED)
        properties.set(RESTART_PROPERTY, RESTART_ADBD)
        return wifiEnabled()
    }

    fun usbEnabled(): Boolean = properties.get(USB_MODE_PROPERTY)?.toIntOrNull()?.let { it > 0 } ?: false

    fun setUsbEnabled(enabled: Boolean): Boolean {
        properties.set(USB_MODE_PROPERTY, if (enabled) "1" else "0")
        return usbEnabled()
    }

    private companion object {
        const val PORT_PROPERTY = "persist.adb.tcp.port"
        const val PORT_ENABLED = "5555"
        const val PORT_DISABLED = "-1"
        const val RESTART_PROPERTY = "ctl.restart"
        const val RESTART_ADBD = "adbd"
        const val USB_MODE_PROPERTY = "persist.sys.adb_enabled"
    }
}
