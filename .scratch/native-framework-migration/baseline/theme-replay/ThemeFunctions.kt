package app.coon.feature.home.data.datasource.system
import android.app.UiModeManager
import app.coon.feature.home.domain.ThemeMode
internal fun themeModeFromSystem(value: Int): ThemeMode? =
    when (value) {
        UiModeManager.MODE_NIGHT_NO -> ThemeMode.LIGHT
        UiModeManager.MODE_NIGHT_YES -> ThemeMode.DARK
        UiModeManager.MODE_NIGHT_AUTO -> ThemeMode.AUTO
        else -> null
    }

internal fun cycleSystemTheme(
    read: () -> Int,
    write: (Int) -> Unit,
): Boolean =
    try {
        val next = themeModeFromSystem(read())?.next()
        if (next == null) {
            false
        } else {
            val target =
                when (next) {
                    ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                    ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
                    ThemeMode.AUTO -> UiModeManager.MODE_NIGHT_AUTO
                }
            write(target)
            read() == target
        }
    } catch (_: SecurityException) {
        false
    }
