package app.coon.feature.home.data.datasource.system

import app.coon.feature.home.domain.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class FrameworkThemeCharacterizationTest {
    @Test
    fun selectedAutoIsVendorEnumIndependentOfFrameworkEffectiveBrightness() {
        assertEquals(ThemeMode.AUTO, themeModeFromSystem(538247429))
        assertEquals(ThemeMode.LIGHT, themeModeFromSystem(538247425))
        assertEquals(ThemeMode.DARK, themeModeFromSystem(538247426))
    }

    @Test
    fun rawVhalFrameworkModesAndLegacyAutoAreNotVendorSelectedContract() {
        for (value in listOf(0, 1, 2, 3, 538247427)) {
            assertThrows(IllegalStateException::class.java) { themeModeFromSystem(value) }
        }
    }
}
