package app.coon.feature.home.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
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
import app.coon.feature.home.domain.ClimateControl
import app.coon.feature.home.domain.ClimateState

private const val CARD_PADDING = 24
private const val TILE_GAP = 16
private const val ICON_SIZE = 48
private const val DOT_WIDTH = 16
private const val DOT_HEIGHT = 4
private const val DOT_GAP = 4
private const val TILE_RADIUS = 24f
private const val RIPPLE_ALPHA = 0x1f000000
private const val RGB_MASK = 0x00ffffff
private const val UNAVAILABLE_ALPHA = 0.5f
private const val DOT_DIM_ALPHA = 0.15f
private const val SEAT_LEVEL_HIGH = 3
private const val SEAT_LEVEL_MEDIUM = 2
private const val SEAT_LEVEL_LOW = 1
private const val WIND_LEVEL_ON = 1

internal class ClimateCard(
    context: Context,
    onFace: () -> Unit,
    onLeg: () -> Unit,
    onSeatDriver: () -> Unit,
    onSeatPassenger: () -> Unit,
) : LinearLayout(context) {
    private val surface = HomeGlassDrawable(Color.TRANSPARENT, LARGE_PANEL_RADIUS)
    private val title = TextView(context)
    private val face = ClimateTile(context, R.drawable.ic_climate_face, R.string.climate_face, 1, onFace)
    private val leg = ClimateTile(context, R.drawable.ic_climate_leg, R.string.climate_leg, 1, onLeg)
    private val seatDriver =
        ClimateTile(context, R.drawable.ic_climate_seat_driver, R.string.climate_seat_driver, 3, onSeatDriver)
    private val seatPassenger =
        ClimateTile(context, R.drawable.ic_climate_seat_passenger, R.string.climate_seat_passenger, 3, onSeatPassenger)
    private val tiles = listOf(face, leg, seatDriver, seatPassenger)
    private var state = ClimateState()

    init {
        orientation = VERTICAL
        setPadding(CARD_PADDING, CARD_PADDING, CARD_PADDING, CARD_PADDING)
        background = surface
        clipChildren = false
        clipToPadding = false
        title.setText(R.string.climate_title)
        title.textSize = TITLE_TEXT_SIZE
        title.typeface = resources.getFont(R.font.lexend_light)
        title.includeFontPadding = false
        title.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(
            title,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT),
        )
        addView(
            LinearLayout(context).apply {
                orientation = HORIZONTAL
                tiles.forEachIndexed { index, tile ->
                    addView(
                        tile,
                        LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply {
                            if (index > 0) leftMargin = TILE_GAP
                        },
                    )
                }
            },
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT).apply { topMargin = TILE_GAP },
        )
        render(state)
        observeTheme(::refreshTheme)
        refreshTheme(coonTokens(context))
    }

    fun render(value: ClimateState) {
        state = value
        face.render(value.face, value.connected)
        leg.render(value.leg, value.connected)
        seatDriver.render(value.seatDriver, value.connected)
        seatPassenger.render(value.seatPassenger, value.connected)
    }

    fun refreshTheme(tokens: CoonTokens) {
        surface.updateFill(tokens.tile)
        title.setTextColor(tokens.mutedInk)
    }

    private companion object {
        const val TITLE_TEXT_SIZE = 20f
        const val LARGE_PANEL_RADIUS = 28f
    }
}

private class ClimateTile(
    context: Context,
    iconRes: Int,
    labelRes: Int,
    private val segmentCount: Int,
    onClick: () -> Unit,
) : LinearLayout(context) {
    private val surface = HomeGlassDrawable(Color.TRANSPARENT, TILE_RADIUS)
    private val icon = ImageView(context)
    private val dots =
        List(segmentCount) {
            View(context).apply {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
        }
    private val label = context.getString(labelRes)
    private var level: Int? = null
    private var pending = false
    private var connected = false

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER
        background =
            RippleDrawable(ColorStateList.valueOf(RIPPLE_ALPHA), surface, HomeGlassDrawable(Color.WHITE, TILE_RADIUS))
        icon.setImageResource(iconRes)
        icon.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(icon, LayoutParams(ICON_SIZE, ICON_SIZE))
        addView(
            LinearLayout(context).apply {
                orientation = HORIZONTAL
                dots.forEachIndexed { index, dot ->
                    if (index > 0) (dot.layoutParams as? MarginLayoutParams)?.leftMargin = DOT_GAP
                    addView(
                        dot,
                        LayoutParams(DOT_WIDTH, DOT_HEIGHT).apply { if (index > 0) leftMargin = DOT_GAP },
                    )
                }
            },
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { topMargin = DOT_GAP * 2 },
        )
        isFocusable = true
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        setOnClickListener { onClick() }
        observeTheme(::refreshTheme)
        render(ClimateControl(null), false)
    }

    fun render(
        control: ClimateControl,
        connected: Boolean,
    ) {
        level = control.level
        pending = control.pending
        this.connected = connected
        alpha = if (level == null) UNAVAILABLE_ALPHA else 1f
        isEnabled = connected && level != null
        val lit = level ?: 0
        dots.forEachIndexed { index, dot -> dot.alpha = if (index < lit) 1f else DOT_DIM_ALPHA }
        contentDescription =
            when {
                level == null -> context.getString(R.string.climate_unavailable, label)
                pending -> context.getString(R.string.climate_pending, label)
                else -> context.getString(R.string.climate_level_description, label, levelName(level))
            }
        refreshTheme(coonTokens(context))
    }

    fun refreshTheme(tokens: CoonTokens) {
        surface.updateFill(Color.TRANSPARENT)
        (background as RippleDrawable).setColor(ColorStateList.valueOf((tokens.ink and RGB_MASK) or RIPPLE_ALPHA))
        val current = level
        val on = current != null && current > 0
        icon.imageTintList =
            ColorStateList.valueOf(if (on) tokens.accent else tokens.mutedInk)
        val lit = current ?: 0
        dots.forEachIndexed { index, dot ->
            dot.background =
                android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                    cornerRadius = DOT_HEIGHT / 2f
                    setColor(if (index < lit) tokens.accent else tokens.mutedInk)
                }
            dot.alpha = if (index < lit) 1f else DOT_DIM_ALPHA
        }
    }

    private fun levelName(level: Int?): String =
        when (segmentCount) {
            1 ->
                when (level) {
                    WIND_LEVEL_ON -> context.getString(R.string.climate_level_on)
                    else -> context.getString(R.string.climate_level_off)
                }
            else ->
                when (level) {
                    SEAT_LEVEL_HIGH -> context.getString(R.string.climate_level_high)
                    SEAT_LEVEL_MEDIUM -> context.getString(R.string.climate_level_medium)
                    SEAT_LEVEL_LOW -> context.getString(R.string.climate_level_low)
                    else -> context.getString(R.string.climate_level_off)
                }
        }
}
