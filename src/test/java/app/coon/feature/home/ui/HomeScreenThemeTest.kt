package app.coon.feature.home.ui

import app.coon.R
import app.coon.feature.home.domain.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeScreenThemeTest {
    @Test
    fun loadingLabelDoesNotRetainPreviouslyConfirmedMode() {
        for (mode in ThemeMode.entries) {
            val confirmed = HomeUiState.Content(mode)
            assertEquals(
                when (mode) {
                    ThemeMode.LIGHT -> R.string.theme_light
                    ThemeMode.DARK -> R.string.theme_dark
                    ThemeMode.AUTO -> R.string.theme_auto
                },
                confirmed.themeLabelResource(),
            )
            assertEquals(R.string.vehicle_value_unavailable, HomeUiState.Loading().themeLabelResource())
        }
    }
}
