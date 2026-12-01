package app.coon.feature.home.data.datasource.system

import app.coon.feature.home.domain.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemThemeDataSourceTest {
    @Test
    fun mapsDeviceModesWithoutResolvingAutoToBrightness() {
        assertEquals(ThemeMode.AUTO, themeModeFromSystem(538247429))
        assertEquals(ThemeMode.LIGHT, themeModeFromSystem(538247425))
        assertEquals(ThemeMode.DARK, themeModeFromSystem(538247426))
    }

    @Test
    fun unknownAndUnavailableModesHaveNoFallback() {
        assertNull(themeModeFromSystem(-1))
        assertNull(themeModeFromSystem(538247427))
        assertNull(themeModeFromSystem(Int.MAX_VALUE))
    }

    @Test
    fun cyclesFromTheCurrentDeviceModeAndVerifiesReadback() {
        var current = 538247425
        val read = { current }
        val write: (Int) -> Unit = { current = it }

        assertTrue(cycleSystemTheme(read, write))
        assertEquals(538247426, current)
        assertTrue(cycleSystemTheme(read, write))
        assertEquals(538247429, current)
        assertTrue(cycleSystemTheme(read, write))
        assertEquals(538247425, current)

        current = 538247426
        assertTrue(cycleSystemTheme(read, write))
        assertEquals(538247429, current)
    }

    @Test
    fun rejectsUnknownCurrentModeWithoutWriting() {
        var writes = 0

        assertFalse(cycleSystemTheme(read = { -1 }, write = { writes++ }))
        assertFalse(cycleSystemTheme(read = { 3 }, write = { writes++ }))
        assertEquals(0, writes)
    }

    @Test
    fun rejectsIgnoredOrDifferentReadback() {
        assertFalse(cycleSystemTheme(read = { 538247425 }, write = {}))

        var current = 538247425
        assertFalse(cycleSystemTheme(read = { current }, write = { current = 538247429 }))
        assertFalse(cycleSystemTheme(read = { current }, write = { current = -1 }))
    }

    @Test
    fun rejectsSecurityExceptionWhileReadingWithoutWriting() {
        var writes = 0

        assertFalse(cycleSystemTheme(read = { throw SecurityException() }, write = { writes++ }))
        assertEquals(0, writes)
    }

    @Test
    fun rejectsSecurityExceptionWhileWriting() {
        assertFalse(cycleSystemTheme(read = { 538247425 }, write = { throw SecurityException() }))
    }

    @Test
    fun rejectsSecurityExceptionWhileVerifyingReadback() {
        var reads = 0

        assertFalse(
            cycleSystemTheme(
                read = { if (reads++ == 0) 538247425 else throw SecurityException() },
                write = {},
            ),
        )
        assertEquals(2, reads)
    }
}
