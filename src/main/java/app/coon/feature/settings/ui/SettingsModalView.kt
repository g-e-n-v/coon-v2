@file:Suppress("MagicNumber")

package app.coon.feature.settings.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import app.coon.R
import app.coon.core.designsystem.CoonTokens
import app.coon.core.designsystem.coonTokens
import app.coon.core.designsystem.observeTheme
import app.coon.core.ui.CoonModalView
import app.coon.core.ui.RIPPLE_MASK
import app.coon.core.ui.roundedShape

private const val MODAL_OPTION_HEIGHT = 72
private const val MODAL_OPTION_RADIUS = 24f

internal class SettingsModalView(
    context: Context,
    paneLabel: String,
    titleText: String,
) : CoonModalView(context) {
    init {
        title.text = titleText
        accessibilityPaneTitle = paneLabel
    }

    fun addOption(
        label: String,
        selected: Boolean,
        onClick: () -> Unit,
    ) {
        content.addView(OptionRow(label, selected, onClick), LinearLayout.LayoutParams(-1, MODAL_OPTION_HEIGHT))
    }

    fun addBody(value: String) {
        val body = text(value, muted = true).apply { setLineSpacing(0f, 1.3f) }
        body.observeTheme { body.setTextColor(it.mutedInk) }
        content.addView(body, LinearLayout.LayoutParams(-1, -2))
    }

    fun addFooterButton(
        label: String,
        accent: Boolean,
        onClick: () -> Unit,
    ) {
        super.addFooterButton(label, accent = accent, danger = false) {
            onClick()
            close()
        }
    }

    private inner class OptionRow(
        label: String,
        selected: Boolean,
        onClick: () -> Unit,
    ) : LinearLayout(context) {
        private val labelView = text(label, ink = selected, regular = selected)
        private val check = if (selected) icon(R.drawable.settings_check_bold, coonTokens(context).accent) else null

        init {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(12, 0, 12, 0)
            isClickable = true
            isFocusable = true
            addView(labelView, LayoutParams(0, -2, 1f))
            check?.let { addView(it, LayoutParams(28, 28)) }
            setOnClickListener {
                onClick()
                close()
            }
            refreshTheme(coonTokens(context))
            observeTheme(::refreshTheme)
        }

        fun refreshTheme(tokens: CoonTokens) {
            background =
                RippleDrawable(
                    ColorStateList.valueOf(tokens.modeControl.rippleInk),
                    roundedShape(MODAL_OPTION_RADIUS, 0x00000000),
                    roundedShape(MODAL_OPTION_RADIUS, RIPPLE_MASK),
                )
            labelView.setTextColor(tokens.ink)
            check?.imageTintList = ColorStateList.valueOf(tokens.accent)
        }
    }

    private fun text(
        value: String,
        ink: Boolean = false,
        muted: Boolean = false,
        regular: Boolean = false,
    ): TextView =
        TextView(context).apply {
            text = value
            textSize = 20f
            typeface =
                when {
                    regular -> resources.getFont(R.font.lexend_regular)
                    else -> resources.getFont(R.font.lexend_light)
                }
            val tokens = coonTokens(context)
            setTextColor(
                when {
                    ink -> tokens.ink
                    muted -> tokens.mutedInk
                    else -> tokens.ink
                },
            )
            includeFontPadding = false
        }

    private fun icon(
        resource: Int,
        tint: Int,
    ): ImageView =
        ImageView(context).apply {
            setImageResource(resource)
            imageTintList =
                ColorStateList
                    .valueOf(tint)
            importantForAccessibility = ImageView.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
}
