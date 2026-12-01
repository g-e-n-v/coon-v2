@file:Suppress("MagicNumber")

package app.coon.feature.settings.ui

import android.content.Context
import android.content.res.ColorStateList
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import app.coon.R
import app.coon.core.designsystem.coonTokens
import app.coon.core.designsystem.observeTheme

private const val PLACEHOLDER_ICON = 64
private const val HEADING_SIZE = 36f
private const val GAP_LG = 32

/** Panel Display khi chưa có nội dung thật: icon + tiêu đề + chú thích. */
internal fun settingsPlaceholderPanel(context: Context): LinearLayout =
    LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        val icon =
            ImageView(context).apply {
                setImageResource(R.drawable.settings_widget_add_linear)
                importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
        addView(icon, LinearLayout.LayoutParams(PLACEHOLDER_ICON, PLACEHOLDER_ICON))
        val title =
            TextView(context).apply {
                textSize = HEADING_SIZE
                typeface = resources.getFont(R.font.lexend_medium)
                includeFontPadding = false
                setPadding(0, GAP_LG, 0, 0)
                text = context.getString(R.string.settings_display_title)
            }
        addView(title, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL })
        val caption =
            TextView(context).apply {
                textSize = SETTINGS_TEXT_SIZE
                typeface = resources.getFont(R.font.lexend_light)
                includeFontPadding = false
                setPadding(0, SETTINGS_GAP_MD, 0, 0)
                text = context.getString(R.string.settings_section_placeholder)
            }
        addView(caption, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL })
        observeTheme { tokens ->
            icon.imageTintList = ColorStateList.valueOf(tokens.faintInk)
            title.setTextColor(tokens.ink)
            caption.setTextColor(tokens.mutedInk)
        }
        icon.imageTintList = ColorStateList.valueOf(coonTokens(context).faintInk)
        title.setTextColor(coonTokens(context).ink)
        caption.setTextColor(coonTokens(context).mutedInk)
    }
