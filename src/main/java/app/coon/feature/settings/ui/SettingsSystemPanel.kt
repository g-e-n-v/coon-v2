package app.coon.feature.settings.ui

import android.content.Context
import android.widget.LinearLayout
import android.widget.TextView
import app.coon.R

/**
 * Panel Hệ thống: dòng chọn ngôn ngữ + tự khởi động. Gọi [onLanguageClick]
 * với tag hiện tại khi dòng ngôn ngữ được chạm.
 */
internal class SettingsSystemPanel(
    context: Context,
    onLanguageClick: (String?) -> Unit,
    onAutoStart: (Boolean) -> Unit,
) : LinearLayout(context) {
    private val languageValue = TextView(context)
    private var languageTag: String? = null
    private val languageRow =
        settingsValueRow(
            context,
            R.string.settings_language_title,
            R.string.settings_language_description,
            languageValue,
        ) { onLanguageClick(languageTag) }
    private val autoStartSwitch = SettingsSwitch(context)
    private val autoStartRow =
        settingsToggleRow(
            context,
            R.string.settings_autostart_title,
            R.string.settings_autostart_description,
            autoStartSwitch,
        ) { onAutoStart(!autoStartSwitch.value) }

    init {
        orientation = VERTICAL
        addView(languageRow, LayoutParams(-1, SETTINGS_ROW_HEIGHT))
        addView(autoStartRow, LayoutParams(-1, SETTINGS_ROW_HEIGHT))
    }

    fun render(
        languageTag: String?,
        autoStart: Boolean,
    ) {
        this.languageTag = languageTag
        languageValue.text = languageLabel(context, languageTag)
        autoStartSwitch.setValue(autoStart)
    }

    fun rebindLocale() {
        languageRow.rebindTexts(R.string.settings_language_title, R.string.settings_language_description)
        autoStartRow.rebindTexts(R.string.settings_autostart_title, R.string.settings_autostart_description)
    }
}
