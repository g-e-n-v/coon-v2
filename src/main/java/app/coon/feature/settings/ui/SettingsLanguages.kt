package app.coon.feature.settings.ui

import android.content.Context
import app.coon.R

internal data class LanguageOption(
    val tag: String,
    val label: Int,
)

internal fun languageOptions(): List<LanguageOption> =
    listOf(
        LanguageOption("vi", R.string.settings_language_vi),
        LanguageOption("en", R.string.settings_language_en),
        LanguageOption("zh", R.string.settings_language_zh),
    )

internal fun languageLabel(
    context: Context,
    tag: String?,
): String {
    if (tag == null) return ""
    val option = languageOptions().firstOrNull { languageMatches(it.tag, tag) } ?: return tag
    return context.getString(option.label)
}

internal fun languageMatches(
    option: String,
    tag: String?,
): Boolean = tag != null && (tag == option || tag.startsWith("$option-"))
