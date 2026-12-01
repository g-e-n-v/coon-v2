package app.coon.feature.apps.data.datasource.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.lang.reflect.Method

class BatteryWhitelistMethodTest {
    private class NameVariant {
        @Suppress("UnusedParameter")
        fun addPowerSaveWhitelistAppName(packageName: String) = Unit

        @Suppress("UnusedParameter")
        fun removePowerSaveWhitelistAppName(packageName: String) = Unit
    }

    private class AppVariant {
        @Suppress("UnusedParameter")
        fun addPowerSaveWhitelistApp(packageName: String) = Unit

        @Suppress("UnusedParameter")
        fun removePowerSaveWhitelistApp(packageName: String) = Unit
    }

    private class Neither {
        @Suppress("UnusedParameter")
        fun unrelated(value: Int) = Unit
    }

    @Test fun prefersNameVariantWhenPresent() {
        assertEquals("addPowerSaveWhitelistAppName", BatteryWhitelist.method(NameVariant(), true).name)
        assertEquals("removePowerSaveWhitelistAppName", BatteryWhitelist.method(NameVariant(), false).name)
    }

    @Test fun fallsBackToAppVariantWhenNameMissing() {
        val add: Method = BatteryWhitelist.method(AppVariant(), true)
        val remove: Method = BatteryWhitelist.method(AppVariant(), false)
        assertEquals("addPowerSaveWhitelistApp", add.name)
        assertEquals("removePowerSaveWhitelistApp", remove.name)
        assertEquals(listOf(String::class.java), add.parameterTypes.toList())
    }

    @Test fun rejectsControllerWithoutWhitelistMethods() {
        assertThrows(IllegalStateException::class.java) { BatteryWhitelist.method(Neither(), true) }
        assertThrows(IllegalStateException::class.java) { BatteryWhitelist.method(Neither(), false) }
    }
}
