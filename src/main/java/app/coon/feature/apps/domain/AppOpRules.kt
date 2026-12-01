package app.coon.feature.apps.domain

object AppOpRules {
    const val MODE_ALLOWED = 0
    const val MODE_IGNORED = 1
    const val MODE_ERRORED = 2
    const val MODE_DEFAULT = 3
    const val MODE_FOREGROUND = 4

    /** Thứ tự mode trong modal chọn: Cho phép, Bỏ qua, Mặc định, Từ chối, Chỉ nền trước. */
    val SELECTABLE_MODES = listOf(MODE_ALLOWED, MODE_IGNORED, MODE_DEFAULT, MODE_ERRORED, MODE_FOREGROUND)
}
