@file:Suppress("MagicNumber")

package app.coon.feature.settings.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import app.coon.R
import app.coon.core.designsystem.CoonTokens
import app.coon.core.designsystem.coonTokens
import app.coon.core.designsystem.observeTheme
import app.coon.feature.settings.domain.SteeringAction
import app.coon.feature.settings.domain.SteeringGesture
import app.coon.feature.settings.domain.SteeringGroup
import app.coon.feature.settings.domain.SteeringSlot

private const val BANNER_RADIUS = 24f
private const val WHEEL_RADIUS = 24f
private const val GROUP_GAP = 32
private const val DISABLED_ALPHA = 0.4f

/**
 * Panel Phím vô lăng: banner cảnh báo, hai nhóm slot, ảnh vô lăng + overlay
 * chip, nút reset. Modal slot/reset do caller mở qua [showSlotModal] và
 * [showResetModal] để panel không phải tự quản ModalHost.
 */
internal class SettingsSteeringPanel(
    context: Context,
    onOpenHub: () -> Unit,
    onSteeringAction: (SteeringGroup, SteeringGesture, SteeringAction) -> Unit,
    onSteeringReset: () -> Unit,
    private val showSlotModal: (SettingsSlotRow) -> Unit,
    private val showResetModal: () -> Unit,
) : LinearLayout(context) {
    private val banner = settingsBanner(context, onOpenHub)
    private val slotRows =
        SteeringSlot.DEFAULTS.map { slot ->
            SettingsSlotRow(context, slot.group, slot.gesture, showSlotModal)
        }
    private val steeringGroups = buildSteeringGroups()
    private val wheel =
        ImageView(context).apply {
            WheelAsset.load(this)
            scaleType = ImageView.ScaleType.FIT_CENTER
            clipToOutline = true
            outlineProvider =
                object : android.view.ViewOutlineProvider() {
                    override fun getOutline(
                        view: View,
                        outline: android.graphics.Outline,
                    ) {
                        outline.setRoundRect(0, 0, view.width, view.height, WHEEL_RADIUS)
                    }
                }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
    private val wheelOverlay = SteeringWheelOverlay(context)
    private val wheelBox =
        FrameLayout(context).apply {
            addView(wheel, FrameLayout.LayoutParams(WHEEL_WIDTH, WHEEL_HEIGHT))
            addView(wheelOverlay, FrameLayout.LayoutParams(WHEEL_WIDTH, WHEEL_HEIGHT))
            contentDescription = context.getString(R.string.settings_steering_wheel_image)
        }
    private val steeringContent =
        LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(steeringGroups, LinearLayout.LayoutParams(0, -2, 1f))
            addView(wheelBox, LinearLayout.LayoutParams(WHEEL_WIDTH, WHEEL_HEIGHT).apply { leftMargin = SETTINGS_GAP_MD })
        }
    private val resetButton = buildResetButton()

    init {
        orientation = VERTICAL
        addView(banner, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = SETTINGS_GAP_MD })
        addView(steeringContent, LinearLayout.LayoutParams(-1, -2))
        addView(View(context), LinearLayout.LayoutParams(1, 0, 1f))
        addView(resetButton, LinearLayout.LayoutParams(-2, SETTINGS_BUTTON_HEIGHT))
        paintBanner(coonTokens(context))
        banner.observeTheme(::paintBanner)
    }

    fun render(state: SettingsUiState) {
        banner.visibility = if (state.steeringUnlocked) View.GONE else View.VISIBLE
        val contentAlpha = if (state.steeringUnlocked) 1f else DISABLED_ALPHA
        steeringContent.alpha = contentAlpha
        resetButton.isEnabled = state.steeringUnlocked
        resetButton.alpha = contentAlpha
        slotRows.forEach { row ->
            val slot = state.steeringSlots.first { it.group == row.group && it.gesture == row.gesture }
            row.render(slot, state.steeringUnlocked, context.getString(steeringActionLabel(slot.action)))
        }
    }

    fun rebindLocale() {
        resetButton.text = context.getString(R.string.settings_steering_reset)
    }

    private fun paintBanner(tokens: CoonTokens) {
        banner.background =
            GradientDrawable().apply {
                setColor(tokens.warningTint)
                cornerRadius = BANNER_RADIUS
            }
    }

    private fun buildSteeringGroups(): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            listOf(
                SteeringGroup.GELLY to R.string.settings_steering_group_gelly,
                SteeringGroup.MODE to R.string.settings_steering_group_mode,
            ).forEach { (group, label) ->
                addView(buildGroupHeader(label))
                slotRows.filter { it.group == group }.forEach { row ->
                    addView(row, LinearLayout.LayoutParams(-1, SETTINGS_ROW_HEIGHT))
                }
                if (group == SteeringGroup.GELLY) {
                    addView(View(context), LinearLayout.LayoutParams(-1, GROUP_GAP))
                }
            }
        }

    private fun buildGroupHeader(label: Int): TextView =
        TextView(context).apply {
            textSize = SETTINGS_TEXT_SIZE
            typeface = resources.getFont(R.font.lexend_light)
            includeFontPadding = false
            setPadding(SETTINGS_GAP_SM, 0, SETTINGS_GAP_SM, SETTINGS_GAP_XS + SETTINGS_GAP_XS)
            text = context.getString(label)
            observeTheme { setTextColor(it.mutedInk) }
            setTextColor(coonTokens(context).mutedInk)
        }

    private fun buildResetButton(): TextView =
        TextView(context).apply {
            gravity = Gravity.CENTER
            minHeight = SETTINGS_BUTTON_HEIGHT
            setPadding(SETTINGS_BUTTON_PADDING_H, 0, SETTINGS_BUTTON_PADDING_H, 0)
            isClickable = true
            isFocusable = true
            typeface = resources.getFont(R.font.lexend_regular)
            compoundDrawablePadding = SETTINGS_GAP_SM
            setOnClickListener { showResetModal() }
            text = context.getString(R.string.settings_steering_reset)
            contentDescription = context.getString(R.string.settings_steering_reset)
            observeTheme { tokens ->
                setTextColor(tokens.accent)
                setCompoundDrawables(tinted(R.drawable.settings_restart_linear, 24, tokens.accent), null, null, null)
            }
            val tokens = coonTokens(context)
            setTextColor(tokens.accent)
            setCompoundDrawables(tinted(R.drawable.settings_restart_linear, 24, tokens.accent), null, null, null)
        }

    private fun tinted(
        resource: Int,
        size: Int,
        color: Int,
    ): android.graphics.drawable.Drawable {
        val drawable = context.getDrawable(resource)!!.mutate()
        drawable.setTint(color)
        drawable.setBounds(0, 0, size, size)
        return drawable
    }
}

/**
 * Chip GELLY/MODE + đường chỉ vị trí phím vẽ đè lên ảnh vô lăng. Tọa độ giữ
 * nguyên như SVG của prototype (viewBox 1372×1146) rồi scale theo bề ngang
 * view, nên giữ được đúng bố cục ảnh gốc.
 */
private class SteeringWheelOverlay(
    context: Context,
) : View(context) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
        }
    private val label =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
        }
    private val rect = RectF()
    private var tokens: CoonTokens? = null

    init {
        observeTheme(::refresh)
        refresh(coonTokens(context))
    }

    fun refresh(tokens: CoonTokens) {
        this.tokens = tokens
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val t = tokens ?: return
        val s = scale()
        val chipStroke = CHIP_STROKE * s
        fill.color = t.tile
        stroke.color = t.accent
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = LEADER_STROKE * s
        canvas.drawLine(GELLY_X * s, GELLY_LINE_TOP * s, GELLY_X * s, GELLY_DOT_Y * s, stroke)
        canvas.drawLine(MODE_X * s, MODE_DOT_Y * s, MODE_X * s, MODE_LINE_BOTTOM * s, stroke)
        dot(canvas, GELLY_X * s, GELLY_DOT_Y * s, DOT_RADIUS * s, chipStroke, t)
        dot(canvas, MODE_X * s, MODE_DOT_Y * s, DOT_RADIUS * s, chipStroke, t)
        chip(canvas, (GELLY_X - CHIP_HALF_WIDTH) * s, CHIP_TOP_GELLY * s, chipStroke)
        chip(canvas, (MODE_X - CHIP_HALF_WIDTH) * s, CHIP_TOP_MODE * s, chipStroke)
        label.color = t.ink
        label.textSize = LABEL_SIZE * s
        val metrics = label.fontMetrics
        val centeredBaseline = (metrics.ascent + metrics.descent) / 2
        canvas.drawText(context.getString(R.string.settings_steering_group_gelly), GELLY_X * s, GELLY_LABEL_Y * s - centeredBaseline, label)
        canvas.drawText(context.getString(R.string.settings_steering_group_mode), MODE_X * s, MODE_LABEL_Y * s - centeredBaseline, label)
    }

    private fun dot(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        ringStroke: Float,
        tokens: CoonTokens,
    ) {
        fill.style = Paint.Style.FILL
        fill.color = tokens.accent
        canvas.drawCircle(cx, cy, radius, fill)
        stroke.style = Paint.Style.STROKE
        stroke.color = tokens.tile
        stroke.strokeWidth = ringStroke
        canvas.drawCircle(cx, cy, radius, stroke)
    }

    private fun chip(
        canvas: Canvas,
        left: Float,
        top: Float,
        chipStroke: Float,
    ) {
        val tokens = tokens ?: return
        rect.set(left, top, left + CHIP_WIDTH * scale(), top + CHIP_HEIGHT * scale())
        fill.style = Paint.Style.FILL
        fill.color = tokens.tile
        canvas.drawRoundRect(rect, CHIP_RADIUS * scale(), CHIP_RADIUS * scale(), fill)
        stroke.style = Paint.Style.STROKE
        stroke.color = tokens.accent
        stroke.strokeWidth = chipStroke
        canvas.drawRoundRect(rect, CHIP_RADIUS * scale(), CHIP_RADIUS * scale(), stroke)
    }

    private fun scale(): Float = width / SVG_WIDTH.toFloat()

    private companion object {
        // Tọa độ SVG gốc từ prototype settings (viewBox 1372×1146).
        const val SVG_WIDTH = 1372f
        const val GELLY_X = 1049f
        const val MODE_X = 1062f
        const val GELLY_LINE_TOP = 401f
        const val GELLY_DOT_Y = 508f
        const val MODE_DOT_Y = 665f
        const val MODE_LINE_BOTTOM = 780f
        const val DOT_RADIUS = 20f
        const val CHIP_WIDTH = 300f
        const val CHIP_HEIGHT = 96f
        const val CHIP_RADIUS = 48f
        const val CHIP_HALF_WIDTH = CHIP_WIDTH / 2
        const val CHIP_TOP_GELLY = 328f
        const val CHIP_TOP_MODE = 780f
        const val GELLY_LABEL_Y = 376f
        const val MODE_LABEL_Y = 828f
        const val LABEL_SIZE = 64f
        const val LEADER_STROKE = 10f
        const val CHIP_STROKE = 6f
    }
}
