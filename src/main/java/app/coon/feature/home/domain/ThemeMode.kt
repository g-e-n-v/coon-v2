package app.coon.feature.home.domain

enum class ThemeMode {
    LIGHT,
    DARK,
    AUTO,
    ;

    fun next(): ThemeMode =
        when (this) {
            LIGHT -> DARK
            DARK -> AUTO
            AUTO -> LIGHT
        }
}
