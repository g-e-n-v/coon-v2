package app.coon.feature.home.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView
import app.coon.R
import app.coon.core.designsystem.CoonTokens
import app.coon.core.designsystem.coonTokens
import app.coon.core.designsystem.observeTheme
import app.coon.feature.home.domain.VehicleControl
import app.coon.feature.home.domain.VehicleControlsPolicy

private const val TILE_PADDING = 16
private const val ICON_SIZE = 48
private const val TILE_RADIUS = 24f
private const val RIPPLE_ALPHA = 0x1f000000
private const val RGB_MASK = 0x00ffffff
private const val UNAVAILABLE_ALPHA = 0.5f
private const val LABEL_TEXT_SIZE = 20f
private const val LABEL_LINE_SPACING_MULTIPLIER = 1.1f
private const val BORDER_WIDTH = 1

internal class VehicleControlTile(
    context: Context,
    iconRes: Int,
    labelRes: Int,
    private val warning: Boolean,
    onClick: () -> Unit,
) : LinearLayout(context) {
    private val surface = HomeGlassDrawable(Color.TRANSPARENT, TILE_RADIUS)
    private val border =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = TILE_RADIUS
            setStroke(BORDER_WIDTH, Color.TRANSPARENT)
        }
    private val icon = ImageView(context)
    private val label = TextView(context)
    private var level: Int? = null
    private var pending = false
    private var enabledState = false
    private val labelText = context.getString(labelRes)

    init {
        orientation = VERTICAL
        gravity = Gravity.START
        setPadding(TILE_PADDING, TILE_PADDING, TILE_PADDING, TILE_PADDING)
        background = RippleDrawable(ColorStateList.valueOf(RIPPLE_ALPHA), surface, HomeGlassDrawable(Color.WHITE, TILE_RADIUS))
        foreground = border
        icon.setImageResource(iconRes)
        icon.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(icon, LayoutParams(ICON_SIZE, ICON_SIZE))
        addView(Space(context), LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        label.text = labelText
        label.textSize = LABEL_TEXT_SIZE
        label.typeface = resources.getFont(R.font.lexend_light)
        label.includeFontPadding = false
        label.letterSpacing = 0f
        label.setLineSpacing(0f, LABEL_LINE_SPACING_MULTIPLIER)
        label.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(
            label,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT),
        )
        isFocusable = true
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        setOnClickListener { onClick() }
        observeTheme(::refreshTheme)
        render(VehicleControl(VehicleControlsPolicy.LEVEL_OFF, enabled = false))
    }

    fun render(control: VehicleControl) {
        level = control.level
        pending = control.pending
        enabledState = control.enabled
        alpha = if (control.enabled) 1f else UNAVAILABLE_ALPHA
        isEnabled = control.enabled && !control.pending
        contentDescription =
            when {
                !control.enabled -> context.getString(R.string.vehicle_control_unavailable, labelText)
                control.pending -> context.getString(R.string.vehicle_control_pending, labelText)
                control.level != null && control.level > VehicleControlsPolicy.LEVEL_OFF ->
                    context.getString(R.string.vehicle_control_on, labelText)
                else -> context.getString(R.string.vehicle_control_off, labelText)
            }
        refreshTheme(coonTokens(context))
    }

    fun refreshTheme(tokens: CoonTokens) {
        val on = level != null && level!! > VehicleControlsPolicy.LEVEL_OFF
        val tone = if (warning) WarningTone else AccentTone
        surface.updateFill(
            when {
                on -> tone.fill(tokens)
                pending -> tokens.tile
                else -> tokens.tile
            },
        )
        border.setStroke(
            BORDER_WIDTH,
            when {
                on -> tone.border(tokens)
                pending -> tokens.warningBorder
                else -> Color.TRANSPARENT
            },
        )
        (background as RippleDrawable).setColor(ColorStateList.valueOf((tokens.ink and RGB_MASK) or RIPPLE_ALPHA))
        label.setTextColor(tokens.ink)
        icon.imageTintList =
            ColorStateList.valueOf(
                when {
                    on -> tone.ink(tokens)
                    else -> tokens.mutedInk
                },
            )
        icon.imageTintMode = android.graphics.PorterDuff.Mode.SRC_IN
    }

    private companion object {
        val AccentTone =
            object : Tone {
                override fun fill(tokens: CoonTokens) = tokens.glassTint

                override fun border(tokens: CoonTokens) = tokens.border

                override fun ink(tokens: CoonTokens) = tokens.accent
            }
        val WarningTone =
            object : Tone {
                override fun fill(tokens: CoonTokens) = tokens.warningTint

                override fun border(tokens: CoonTokens) = tokens.warningBorder

                override fun ink(tokens: CoonTokens) = tokens.warningInk
            }
    }

    private interface Tone {
        fun fill(tokens: CoonTokens): Int

        fun border(tokens: CoonTokens): Int

        fun ink(tokens: CoonTokens): Int
    }
}
