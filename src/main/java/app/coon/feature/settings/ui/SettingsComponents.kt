@file:Suppress("MagicNumber")

package app.coon.feature.settings.ui

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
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

internal const val SETTINGS_ROW_RADIUS = 24f
internal const val SETTINGS_RGB_OPAQUE = 0xFF000000.toInt()
internal const val SETTINGS_TEXT_SIZE = 20f
internal const val SETTINGS_BUTTON_HEIGHT = 72
internal const val SETTINGS_BUTTON_PADDING_H = 32
internal const val SETTINGS_GAP_XS = 4
internal const val SETTINGS_GAP_SM = 12
internal const val SETTINGS_GAP_MD = 16

internal fun steeringGroupLabel(group: SteeringGroup): Int =
    when (group) {
        SteeringGroup.GELLY -> R.string.settings_steering_group_gelly
        SteeringGroup.MODE -> R.string.settings_steering_group_mode
    }

internal fun steeringGestureLabel(gesture: SteeringGesture): Int =
    when (gesture) {
        SteeringGesture.SINGLE -> R.string.settings_steering_press_single
        SteeringGesture.DOUBLE -> R.string.settings_steering_press_double
        SteeringGesture.LONG -> R.string.settings_steering_press_long
    }

internal val steeringActionOptions: List<Pair<SteeringAction, Int>> =
    listOf(
        SteeringAction.NONE to R.string.settings_steering_action_none,
        SteeringAction.MEDIA_SOURCE to R.string.settings_steering_action_media_source,
        SteeringAction.CAMERA_360 to R.string.settings_steering_action_camera_360,
        SteeringAction.OPEN_COON to R.string.settings_steering_action_open_coon,
        SteeringAction.CAR_SETTINGS to R.string.settings_steering_action_car_settings,
        SteeringAction.ANDROID_AUTO to R.string.settings_steering_action_android_auto,
        SteeringAction.GO_HOME to R.string.settings_steering_action_go_home,
    )

internal fun steeringActionLabel(action: SteeringAction): Int =
    steeringActionOptions.firstOrNull { it.first == action }?.second ?: R.string.settings_steering_action_none

internal class SettingsSwitch(
    context: Context,
) : View(context) {
    var value: Boolean = false
        private set
    private var knobX = 4f
    private var animator: ValueAnimator? = null
    private val track = Paint(Paint.ANTI_ALIAS_FLAG)
    private val knob = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        isClickable = true
        isFocusable = true
        observeTheme(::refreshTheme)
        refreshTheme(coonTokens(context))
    }

    fun setValue(newValue: Boolean) {
        if (value == newValue) return
        value = newValue
        animateKnob()
    }

    fun refreshTheme(tokens: CoonTokens) {
        track.color = if (value) tokens.accent else tokens.mutedInk
        knob.color = tokens.modeControl.selected
        invalidate()
    }

    override fun onMeasure(
        widthMeasureSpec: Int,
        heightMeasureSpec: Int,
    ) {
        setMeasuredDimension(72, 36)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawRoundRect(0f, 0f, 72f, 36f, 18f, 18f, track)
        canvas.drawCircle(knobX + 14f, 18f, 14f, knob)
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    private fun animateKnob() {
        val tokens = coonTokens(context)
        track.color = if (value) tokens.accent else tokens.mutedInk
        val target = (if (value) 72 - 28 - 4 else 4).toFloat()
        animator?.cancel()
        animator =
            ValueAnimator.ofFloat(knobX, target).apply {
                duration = 150L
                addUpdateListener {
                    knobX = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
    }
}

internal class SettingsNavTile(
    context: Context,
    val category: SettingsCategory,
    private val linearResource: Int,
    private val boldResource: Int,
    label: Int,
    onSelect: (SettingsCategory) -> Unit,
) : LinearLayout(context) {
    private val iconView = ImageView(context)
    private val labelView = TextView(context)
    private var active = false
    private val shape = GradientDrawable().apply { cornerRadius = 24f }

    init {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(12, 0, 12, 0)
        isClickable = true
        isFocusable = true
        val mask =
            GradientDrawable().apply {
                cornerRadius = 24f
                setColor(SETTINGS_RGB_OPAQUE)
            }
        background = RippleDrawable(ColorStateList.valueOf(coonTokens(context).modeControl.rippleInk), shape, mask)
        iconView.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(iconView, LinearLayout.LayoutParams(32, 32))
        labelView.textSize = 20f
        labelView.typeface = resources.getFont(R.font.lexend_light)
        labelView.includeFontPadding = false
        labelView.setPadding(12, 0, 0, 0)
        labelView.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        labelView.text = context.getString(label)
        addView(labelView, LinearLayout.LayoutParams(0, -2, 1f))
        contentDescription = context.getString(label)
        observeTheme(::refreshTheme)
        refreshTheme(coonTokens(context))
        setOnClickListener { onSelect(category) }
    }

    fun render(isActive: Boolean) {
        if (active == isActive) return
        active = isActive
        refreshTheme(coonTokens(context))
    }

    fun refreshTheme(tokens: CoonTokens) {
        iconView.setImageResource(if (active) boldResource else linearResource)
        iconView.imageTintList = ColorStateList.valueOf(if (active) tokens.ink else tokens.mutedInk)
        labelView.setTextColor(if (active) tokens.ink else tokens.mutedInk)
        shape.setColor(if (active) tokens.tile else Color.TRANSPARENT)
    }
}

internal class SettingsSlotRow(
    context: Context,
    val group: SteeringGroup,
    val gesture: SteeringGesture,
    onEdit: (SettingsSlotRow) -> Unit,
) : LinearLayout(context) {
    var slot: SteeringSlot = SteeringSlot(group, gesture, SteeringAction.NONE)
        private set

    private val press = TextView(context)
    private val actionText = TextView(context)
    private val chevron = ImageView(context)
    private val shape = GradientDrawable().apply { cornerRadius = SETTINGS_ROW_RADIUS }

    init {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(12, 0, 12, 0)
        press.textSize = SETTINGS_TEXT_SIZE
        press.typeface = resources.getFont(R.font.lexend_light)
        press.includeFontPadding = false
        press.text = context.getString(steeringGestureLabel(gesture))
        addView(press, LinearLayout.LayoutParams(0, -2, 1f))
        actionText.textSize = 20f
        actionText.typeface = resources.getFont(R.font.lexend_light)
        actionText.includeFontPadding = false
        addView(actionText, LinearLayout.LayoutParams(-2, -2))
        chevron.setImageResource(R.drawable.settings_chevron_linear)
        chevron.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(chevron, LinearLayout.LayoutParams(24, 24).apply { marginStart = 12 })
        observeTheme(::refreshTheme)
        refreshTheme(coonTokens(context))
        isClickable = true
        isFocusable = true
        setOnClickListener { onEdit(this) }
    }

    fun render(
        slot: SteeringSlot,
        unlocked: Boolean,
        actionLabel: String,
    ) {
        this.slot = slot
        isEnabled = unlocked
        alpha = if (unlocked) 1f else 0.4f
        actionText.text = actionLabel
        contentDescription =
            context.getString(
                R.string.settings_steering_slot_description,
                context.getString(steeringGroupLabel(group)),
                context.getString(steeringGestureLabel(gesture)),
                actionLabel,
            )
    }

    private fun refreshTheme(tokens: CoonTokens) {
        press.setTextColor(tokens.ink)
        actionText.setTextColor(tokens.mutedInk)
        chevron.imageTintList = ColorStateList.valueOf(tokens.mutedInk)
        background =
            RippleDrawable(
                ColorStateList.valueOf(tokens.modeControl.rippleInk),
                shape,
                GradientDrawable().apply {
                    setColor(SETTINGS_RGB_OPAQUE)
                    cornerRadius = SETTINGS_ROW_RADIUS
                },
            )
    }
}

internal fun settingsLabelsColumn(
    context: Context,
    title: Int,
    description: Int,
): LinearLayout =
    LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        val titleView =
            TextView(context).apply {
                tag = TAG_TITLE
                textSize = SETTINGS_TEXT_SIZE
                typeface = resources.getFont(R.font.lexend_light)
                includeFontPadding = false
                text = context.getString(title)
            }
        val descriptionView =
            TextView(context).apply {
                tag = TAG_DESCRIPTION
                textSize = SETTINGS_TEXT_SIZE
                typeface = resources.getFont(R.font.lexend_light)
                includeFontPadding = false
                text = context.getString(description)
            }
        observeTheme { tokens ->
            titleView.setTextColor(tokens.ink)
            descriptionView.setTextColor(tokens.mutedInk)
        }
        titleView.setTextColor(coonTokens(context).ink)
        descriptionView.setTextColor(coonTokens(context).mutedInk)
        addView(titleView)
        addView(descriptionView, LinearLayout.LayoutParams(-2, -2).apply { topMargin = 4 })
    }

internal fun settingsToggleRow(
    context: Context,
    title: Int,
    description: Int,
    switch: SettingsSwitch,
    onClick: () -> Unit,
): LinearLayout {
    val row = settingsRowContainer(context, onClick)
    row.addView(settingsLabelsColumn(context, title, description), LinearLayout.LayoutParams(0, -2, 1f))
    row.addView(switch, LinearLayout.LayoutParams(72, 36))
    switch.setOnClickListener { onClick() }
    return row
}

internal fun settingsValueRow(
    context: Context,
    title: Int,
    description: Int,
    value: TextView,
    onClick: () -> Unit,
): LinearLayout {
    val row = settingsRowContainer(context, onClick)
    row.addView(settingsLabelsColumn(context, title, description), LinearLayout.LayoutParams(0, -2, 1f))
    value.textSize = SETTINGS_TEXT_SIZE
    value.typeface = context.resources.getFont(R.font.lexend_light)
    value.includeFontPadding = false
    val chevron =
        ImageView(context).apply {
            setImageResource(R.drawable.settings_chevron_linear)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
    val tail =
        LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(value)
            addView(chevron, LinearLayout.LayoutParams(20, 20).apply { marginStart = 4 })
            observeTheme { tokens ->
                chevron.imageTintList = ColorStateList.valueOf(tokens.mutedInk)
                forEachSettingsTextView(this@apply) { it.setTextColor(tokens.mutedInk) }
            }
            chevron.imageTintList = ColorStateList.valueOf(coonTokens(context).mutedInk)
            forEachSettingsTextView(this) { it.setTextColor(coonTokens(context).mutedInk) }
        }
    row.addView(tail, LinearLayout.LayoutParams(-2, -2))
    return row
}

internal fun settingsRowContainer(
    context: Context,
    onClick: () -> Unit,
): LinearLayout =
    LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(12, 0, 12, 0)
        isClickable = true
        isFocusable = true
        background =
            RippleDrawable(
                ColorStateList.valueOf(coonTokens(context).modeControl.rippleInk),
                GradientDrawable().apply {
                    setColor(Color.TRANSPARENT)
                    cornerRadius = SETTINGS_ROW_RADIUS
                },
                GradientDrawable().apply {
                    setColor(SETTINGS_RGB_OPAQUE)
                    cornerRadius = SETTINGS_ROW_RADIUS
                },
            )
        setOnClickListener { onClick() }
    }

internal inline fun forEachSettingsTextView(
    parent: ViewGroup,
    action: (TextView) -> Unit,
) {
    for (index in 0 until parent.childCount) {
        (parent.getChildAt(index) as? TextView)?.let(action)
    }
}

internal const val TAG_TITLE = "title"

internal const val TAG_DESCRIPTION = "description"

internal const val SETTINGS_ROW_HEIGHT = 72

internal fun LinearLayout.rebindTexts(
    title: Int,
    description: Int,
) {
    forEachDescendantTextView { view ->
        when (view.tag) {
            TAG_TITLE -> view.text = view.context.getString(title)
            TAG_DESCRIPTION -> view.text = view.context.getString(description)
        }
    }
}

internal fun ViewGroup.forEachDescendantTextView(action: (TextView) -> Unit) {
    for (index in 0 until childCount) {
        when (val child = getChildAt(index)) {
            is TextView -> action(child)
            is ViewGroup -> child.forEachDescendantTextView(action)
        }
    }
}
