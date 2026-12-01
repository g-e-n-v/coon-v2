package app.coon

import android.app.Application
import android.content.IntentFilter
import app.coon.app.AppContainer
import app.coon.feature.settings.data.datasource.system.BootCompleteReceiver
import app.coon.feature.settings.data.datasource.system.WifiRecovery

class CoonApplication : Application() {
    val container by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        registerReceiver(
            BootCompleteReceiver(),
            IntentFilter().apply {
                addAction(WifiRecovery.ACTION_BOOT_HU)
                addAction(WifiRecovery.ACTION_SHUTDOWN_HU)
            },
        )
    }
}
