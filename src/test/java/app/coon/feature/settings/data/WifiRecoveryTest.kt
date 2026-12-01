package app.coon.feature.settings.data

import app.coon.feature.settings.data.WifiRecoverySessionPolicy.Signal
import app.coon.feature.settings.data.datasource.system.WifiRecovery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WifiRecoveryTest {
    @Test
    fun broadcastActionsMapToRecoverySignals() {
        assertEquals(Signal.BOOT, WifiRecovery.signal("android.intent.action.BOOT_COMPLETED"))
        assertEquals(Signal.ACTIVE, WifiRecovery.signal(WifiRecovery.ACTION_BOOT_HU))
        assertEquals(Signal.INACTIVE, WifiRecovery.signal(WifiRecovery.ACTION_SHUTDOWN_HU))
        assertNull(WifiRecovery.signal("android.intent.action.SCREEN_ON"))
    }
}
