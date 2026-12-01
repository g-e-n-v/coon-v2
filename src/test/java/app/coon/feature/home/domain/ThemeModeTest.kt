package app.coon.feature.home.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeModeTest {
    @Test
    fun cyclesThroughLightDarkAndAuto() {
        assertEquals(ThemeMode.DARK, ThemeMode.LIGHT.next())
        assertEquals(ThemeMode.AUTO, ThemeMode.DARK.next())
        assertEquals(ThemeMode.LIGHT, ThemeMode.AUTO.next())
    }
}
