@file:Suppress("MagicNumber")

package app.coon.feature.settings.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import app.coon.R
import app.coon.core.designsystem.CoonTokens
import app.coon.core.designsystem.coonTokens
import app.coon.core.designsystem.observeTheme

private const val BANNER_ICON = 28

/**
 * Cảnh báo "Cần cập nhật AutoKeyServer" của mục Phím vô lăng: icon + cặp dòng
 * chữ + nút Mở Hub, nền warning-tint. Ẩn khi bản vá cho app.coon đã cài.
 */
internal fun settingsBanner(
    context: Context,
    onOpenHub: () -> Unit,
): LinearLayout {
    val banner =
        LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(SETTINGS_GAP_MD, SETTINGS_GAP_MD, SETTINGS_GAP_MD, SETTINGS_GAP_MD)
        }
    val icon =
        ImageView(context).apply {
            setImageResource(R.drawable.settings_info_circle_linear)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
    banner.addView(icon, LinearLayout.LayoutParams(BANNER_ICON, BANNER_ICON))
    banner.addView(bannerLabels(context), LinearLayout.LayoutParams(0, -2, 1f))
    val openHub = bannerOpenHubButton(context, onOpenHub)
    banner.addView(openHub, LinearLayout.LayoutParams(-2, SETTINGS_BUTTON_HEIGHT))

    fun paint(tokens: CoonTokens) {
        icon.imageTintList = ColorStateList.valueOf(tokens.warningInk)
        openHub.setTextColor(tokens.warningInk)
        openHub.background = bannerButtonBackground(tokens)
        openHub.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, bannerChevron(context), null)
    }
    banner.observeTheme(::paint)
    paint(coonTokens(context))
    return banner
}

private fun bannerLabels(context: Context): LinearLayout {
    val labels =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(SETTINGS_GAP_MD, 0, SETTINGS_GAP_MD, 0)
        }
    val title =
        TextView(context).apply {
            textSize = SETTINGS_TEXT_SIZE
            typeface = resources.getFont(R.font.lexend_regular)
            includeFontPadding = false
            text = context.getString(R.string.settings_steering_patch_title)
        }
    val description =
        TextView(context).apply {
            textSize = SETTINGS_TEXT_SIZE
            typeface = resources.getFont(R.font.lexend_light)
            includeFontPadding = false
            setPadding(0, SETTINGS_GAP_XS, 0, 0)
            text = context.getString(R.string.settings_steering_patch_description)
        }
    labels.addView(title)
    labels.addView(description)

    fun paint(tokens: CoonTokens) {
        title.setTextColor(tokens.ink)
        description.setTextColor(tokens.mutedInk)
    }
    labels.observeTheme(::paint)
    paint(coonTokens(context))
    return labels
}

private fun bannerOpenHubButton(
    context: Context,
    onOpenHub: () -> Unit,
): TextView =
    TextView(context).apply {
        gravity = Gravity.CENTER
        minHeight = SETTINGS_BUTTON_HEIGHT
        minWidth = SETTINGS_BUTTON_HEIGHT
        setPadding(SETTINGS_BUTTON_PADDING_H, 0, SETTINGS_BUTTON_PADDING_H, 0)
        typeface = resources.getFont(R.font.lexend_regular)
        isClickable = true
        isFocusable = true
        setOnClickListener { onOpenHub() }
        compoundDrawablePadding = SETTINGS_GAP_SM
        text = context.getString(R.string.settings_steering_open_hub)
    }

private fun bannerChevron(context: Context): android.graphics.drawable.Drawable {
    val drawable = context.getDrawable(R.drawable.settings_chevron_linear)!!.mutate()
    drawable.setTint(coonTokens(context).warningInk)
    drawable.setBounds(0, 0, 24, 24)
    return drawable
}

private fun bannerButtonBackground(tokens: CoonTokens): RippleDrawable =
    RippleDrawable(
        ColorStateList.valueOf(tokens.modeControl.rippleInk),
        GradientDrawable().apply {
            setColor(tokens.tile)
            cornerRadius = 20f
            setStroke(1, tokens.warningBorder)
        },
        GradientDrawable().apply {
            setColor(SETTINGS_RGB_OPAQUE)
            cornerRadius = 20f
        },
    )
