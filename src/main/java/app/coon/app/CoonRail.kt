package app.coon.app

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import app.coon.R
import app.coon.core.designsystem.CoonTokens
import app.coon.core.designsystem.coonTokens
import app.coon.core.designsystem.observeTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val RAIL_WIDTH = 120
private const val TILE_SIZE = 76
private const val ICON_SIZE = 40
private const val GROUP_HEIGHT = 488
private const val ROW_OFFSET = 6
private const val ROW_STEP = 100
private const val TINT_DURATION = 150L
private const val CLOCK_HEIGHT = 128
private const val CLOCK_TOP = 24
private const val CLOCK_MINUTE_START = 3
private const val CLOCK_TEXT_END = 5

internal class CoonRail(
    context: Context,
    private val navigate: (Int) -> Unit,
) : ViewGroup(context) {
    private val labels =
        intArrayOf(
            R.string.home_title,
            R.string.apps_title,
            R.string.hub_title,
            R.string.settings_title,
            R.string.vehicle_info_title,
        )
    private val linear =
        intArrayOf(
            R.drawable.ic_rail_home_linear,
            R.drawable.ic_rail_apps_linear,
            R.drawable.ic_rail_hub_linear,
            R.drawable.ic_rail_settings_linear,
            R.drawable.ic_rail_vehicle_info_linear,
        )
    private val bold =
        intArrayOf(
            R.drawable.ic_rail_home_bold,
            R.drawable.ic_rail_apps_bold,
            R.drawable.ic_rail_hub_bold,
            R.drawable.ic_rail_settings_bold,
            R.drawable.ic_rail_vehicle_info_bold,
        )
    private var selectedIndex = -1
    private val tiles = Array(5) { index -> RailTile(context, index).also(::addView) }
    private val clock =
        TextView(context).apply {
            gravity = Gravity.CENTER
            textSize = 56f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            includeFontPadding = false
            visibility = View.GONE
        }
    private val clockTick =
        object : Runnable {
            override fun run() {
                updateClock()
                if (isAttachedToWindow && clock.visibility == View.VISIBLE) postDelayed(this, 1000L)
            }
        }

    init {
        addView(clock)
        observeTheme(::refreshTheme)
        refreshTheme(coonTokens(context))
    }

    fun refreshTheme(tokens: CoonTokens) {
        clock.setTextColor(tokens.ink)
        updateClock()
    }

    private fun updateClock() {
        val now = Date()
        val locale = Locale.forLanguageTag("vi-VN")
        val hour = SimpleDateFormat("HH", locale).format(now)
        val minute = SimpleDateFormat("mm", locale).format(now)
        val value = android.text.SpannableString("$hour\n$minute")
        value.setSpan(android.text.style.ForegroundColorSpan(coonTokens(context).mutedInk), CLOCK_MINUTE_START, CLOCK_TEXT_END, 0)
        clock.text = value
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        removeCallbacks(clockTick)
        if (clock.visibility == View.VISIBLE) post(clockTick)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(clockTick)
        super.onDetachedFromWindow()
    }

    fun select(index: Int) {
        if (selectedIndex == index) return
        val previous = selectedIndex
        selectedIndex = index
        clock.visibility = if (index == Destination.HOME.ordinal) View.GONE else View.VISIBLE
        removeCallbacks(clockTick)
        if (clock.visibility == View.VISIBLE && isAttachedToWindow) post(clockTick)
        tiles.getOrNull(previous)?.render()
        tiles.getOrNull(index)?.render()
    }

    override fun onMeasure(
        widthMeasureSpec: Int,
        heightMeasureSpec: Int,
    ) {
        setMeasuredDimension(RAIL_WIDTH, MeasureSpec.getSize(heightMeasureSpec))
        clock.measure(
            MeasureSpec.makeMeasureSpec(RAIL_WIDTH, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(CLOCK_HEIGHT, MeasureSpec.EXACTLY),
        )
        tiles.forEach {
            it.measure(
                MeasureSpec.makeMeasureSpec(TILE_SIZE, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(TILE_SIZE, MeasureSpec.EXACTLY),
            )
        }
    }

    override fun onLayout(
        changed: Boolean,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    ) {
        clock.layout(0, CLOCK_TOP, RAIL_WIDTH, CLOCK_TOP + CLOCK_HEIGHT)
        val first = (height - GROUP_HEIGHT) / 2 + ROW_OFFSET
        val inset = (RAIL_WIDTH - TILE_SIZE) / 2
        tiles.forEachIndexed { index, tile ->
            val tileTop = first + index * ROW_STEP
            tile.layout(inset, tileTop, inset + TILE_SIZE, tileTop + TILE_SIZE)
        }
    }

    private inner class RailTile(
        context: Context,
        private val index: Int,
    ) : FrameLayout(context) {
        private val icon = ImageView(context)
        private val tile = GradientDrawable().apply { cornerRadius = 24f }
        private var iconResource = 0
        private var tint = 0
        private var targetTint: Int? = null
        private var tileColor = Color.TRANSPARENT
        private var targetTileColor = Color.TRANSPARENT
        private val evaluator = ArgbEvaluator()
        private var animator: ValueAnimator? = null

        init {
            isClickable = true
            isFocusable = true
            contentDescription = context.getString(labels[index])
            background = tile
            addView(icon, LayoutParams(ICON_SIZE, ICON_SIZE, Gravity.CENTER))
            icon.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            setOnClickListener { navigate(index) }
            observeTheme { render() }
        }

        fun render() {
            val tokens = coonTokens(context)
            val active = index == selectedIndex
            isSelected = active
            val resource = if (active) bold[index] else linear[index]
            if (iconResource != resource) {
                iconResource = resource
                icon.setImageResource(resource)
            }
            val fill = if (active) tokens.tile else tokens.tile and 0x00FFFFFF
            val pressedFill = evaluator.evaluate(0.12f, fill, tokens.ink) as Int
            animateTint(
                if (active || isPressed) tokens.ink else tokens.mutedInk,
                if (isPressed) pressedFill else fill,
            )
        }

        override fun dispatchSetPressed(pressed: Boolean) {
            super.dispatchSetPressed(pressed)
            render()
        }

        private fun animateTint(
            target: Int,
            fill: Int,
        ) {
            if (targetTint == target && targetTileColor == fill) return
            targetTint = target
            targetTileColor = fill
            animator?.cancel()
            if (tint == 0 || !isAttachedToWindow) {
                tint = target
                icon.imageTintList = ColorStateList.valueOf(target)
                tileColor = fill
                tile.setColor(fill)
            } else {
                val fromTint = tint
                val fromFill = tileColor
                animator =
                    ValueAnimator.ofFloat(0f, 1f).apply {
                        duration = TINT_DURATION
                        addUpdateListener {
                            val fraction = it.animatedValue as Float
                            tint = evaluator.evaluate(fraction, fromTint, target) as Int
                            tileColor = evaluator.evaluate(fraction, fromFill, fill) as Int
                            icon.imageTintList = ColorStateList.valueOf(tint)
                            tile.setColor(tileColor)
                        }
                        start()
                    }
            }
        }

        override fun onDetachedFromWindow() {
            animator?.cancel()
            targetTint = null
            super.onDetachedFromWindow()
        }
    }
}
