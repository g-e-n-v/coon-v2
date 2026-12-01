@file:Suppress("MagicNumber")

package app.coon.feature.hub.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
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
import app.coon.core.ui.roundedShape

internal fun Context.hubText(
    value: CharSequence,
    size: Float = 20f,
    muted: Boolean = false,
    regular: Boolean = false,
    mono: Boolean = false,
): TextView =
    TextView(this).apply {
        text = value
        textSize = size
        typeface =
            when {
                mono -> Typeface.MONOSPACE
                regular -> resources.getFont(R.font.lexend_regular)
                else -> resources.getFont(R.font.lexend_light)
            }
        setTextColor(if (muted) coonTokens(this@hubText).mutedInk else coonTokens(this@hubText).ink)
        includeFontPadding = false
        gravity = Gravity.CENTER_VERTICAL
    }

internal fun Context.hubShape(
    color: Int,
    radius: Float = 24f,
): GradientDrawable = roundedShape(radius, color)

internal fun Context.hubIcon(
    resource: Int,
    size: Int = 28,
): ImageView =
    ImageView(this).apply {
        setImageResource(resource)
        imageTintList = ColorStateList.valueOf(coonTokens(this@hubIcon).mutedInk)
        layoutParams = LinearLayout.LayoutParams(size, size)
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

internal fun Context.hubButton(
    label: String,
    icon: Int = 0,
    ink: Int? = null,
    tint: Int? = null,
    danger: Boolean = false,
    height: Int = 72,
    onClick: () -> Unit,
): TextView =
    hubText(label, regular = true).apply {
        val tokens = coonTokens(this@hubButton)
        val color = ink ?: if (danger) tokens.modeControl.accents[3] else tokens.accent
        setTextColor(color)
        setPadding(if (height <= 56) 16 else 24, 0, if (height <= 56) 16 else 24, 0)
        minHeight = height
        minWidth = height
        gravity = Gravity.CENTER
        val backgroundColor =
            when {
                danger -> tokens.tint(tokens.modeControl.accents[3])
                tint != null -> tokens.tint(tint)
                else -> tokens.glassTint
            }
        typeface = resources.getFont(R.font.lexend_regular)
        background = RippleDrawable(ColorStateList.valueOf(tokens.modeControl.rippleInk), hubShape(backgroundColor, 20f), null)
        if (icon != 0) {
            val drawable = getDrawable(icon)!!.mutate()
            drawable.setTint(color)
            drawable.setBounds(0, 0, 24, 24)
            setCompoundDrawables(drawable, null, null, null)
            compoundDrawablePadding = 8
        }
        isFocusable = true
        setOnClickListener { onClick() }
    }

internal fun HubCardAction.labelResource(): Int =
    when (this) {
        HubCardAction.INSTALL -> R.string.hub_install
        HubCardAction.UPDATE -> R.string.hub_update
        HubCardAction.UNINSTALL -> R.string.hub_uninstall
        HubCardAction.REMOVE_UPDATES -> R.string.hub_remove_updates
        HubCardAction.BLOCKED -> R.string.hub_blocked
    }

internal fun HubCardAction.iconResource(): Int =
    when (this) {
        HubCardAction.INSTALL -> R.drawable.hub_download_minimalistic_linear
        HubCardAction.UPDATE -> R.drawable.hub_refresh_linear
        else -> R.drawable.hub_trash_bin_trash_linear
    }

internal class HubRowView(
    context: Context,
    private val columns: Int = 3,
    private val gap: Int = 24,
) : ViewGroup(context) {
    override fun onMeasure(
        widthMeasureSpec: Int,
        heightMeasureSpec: Int,
    ) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val slot = ((width - gap * (columns - 1)) / columns).coerceAtLeast(0)
        var content = 0
        for (index in 0 until childCount) {
            getChildAt(index).measure(
                MeasureSpec.makeMeasureSpec(slot, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
            )
            content = maxOf(content, getChildAt(index).measuredHeight)
        }
        for (index in 0 until childCount) {
            getChildAt(index).measure(
                MeasureSpec.makeMeasureSpec(slot, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(content, MeasureSpec.EXACTLY),
            )
        }
        setMeasuredDimension(width, resolveSize(content, heightMeasureSpec))
    }

    override fun onLayout(
        changed: Boolean,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    ) {
        var x = 0
        for (index in 0 until childCount) {
            val child = getChildAt(index)
            child.layout(x, 0, x + child.measuredWidth, child.measuredHeight)
            x += child.measuredWidth + gap
        }
    }
}

internal class HubCardView(
    context: Context,
    initialModel: HubCardModel,
    private val onAction: (String) -> Unit,
    private val onRemoveUpdates: (String) -> Unit,
) : LinearLayout(context) {
    var model: HubCardModel = initialModel
        private set
    val icon = context.hubIcon(R.drawable.hub_box_linear, 56)
    private val titleText: TextView
    private val packageText: TextView
    private val summaryText: TextView
    private val divider = View(context).apply { setBackgroundColor(coonTokens(context).border) }
    private var iconBitmapSet = false
    private var themed: CoonTokens? = null
    private val metadata: HubFlowView
    private val tagsFlow: HubFlowView
    private val footer: LinearLayout

    init {
        orientation = VERTICAL
        setPadding(24, 24, 24, 24)
        val header =
            LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
            }
        header.addView(icon)
        val title =
            LinearLayout(context).apply {
                orientation = VERTICAL
                setPadding(16, 0, 0, 0)
            }
        titleText = singleLine()
        packageText = singleLine(muted = true)
        title.addView(titleText)
        title.addView(packageText)
        header.addView(title, LayoutParams(0, 56, 1f))
        addView(header)
        summaryText = singleLine(muted = true)
        addView(summaryText, LayoutParams(-1, 44))
        metadata = HubFlowView(context, gap = 24, rowGap = 4).apply { minimumHeight = 48 }
        addView(metadata, LayoutParams(-1, -2).apply { topMargin = 4 })
        addView(View(context), LayoutParams(1, 0, 1f))
        addView(divider, LayoutParams(-1, 1).apply { topMargin = 16 })
        footer =
            LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 16, 0, 0)
            }
        tagsFlow = HubFlowView(context)
        addView(footer, LayoutParams(-1, 72))
        bind(initialModel)
        observeTheme(::refreshTheme)
    }

    fun onIconBitmapSet() {
        iconBitmapSet = true
    }

    fun bind(value: HubCardModel) {
        if (value.iconUrl != model.iconUrl) iconBitmapSet = false
        model = value
        background = context.hubShape(coonTokens(context).tile)
        titleText.text = value.name
        packageText.text = value.packageName
        summaryText.text = value.summary
        rebuildMetadata(value)
        rebuildTags(value)
        rebuildFooter(value)
    }

    fun refreshTheme(tokens: CoonTokens) {
        if (themed === tokens) return
        themed = tokens
        titleText.setTextColor(tokens.ink)
        packageText.setTextColor(tokens.mutedInk)
        summaryText.setTextColor(tokens.mutedInk)
        divider.setBackgroundColor(tokens.border)
        if (!iconBitmapSet) icon.imageTintList = ColorStateList.valueOf(tokens.mutedInk)
        bind(model)
    }

    private fun rebuildMetadata(value: HubCardModel) {
        metadata.removeAllViews()
        listOf(
            R.drawable.hub_calendar_linear to value.dateText,
            R.drawable.hub_history_2_linear to value.versionText,
            R.drawable.hub_sd_card_linear to value.sizeText,
        ).forEach { (resource, text) ->
            if (text != null) {
                val item =
                    LinearLayout(context).apply {
                        gravity = Gravity.CENTER_VERTICAL
                    }
                item.addView(context.hubIcon(resource, 24))
                item.addView(singleLine(text, muted = true, mono = true), LayoutParams(-2, 40).apply { marginStart = 8 })
                metadata.addView(item)
            }
        }
    }

    private fun rebuildTags(value: HubCardModel) {
        tagsFlow.removeAllViews()
        val tokens = coonTokens(context)
        value.tags.forEach { tag ->
            val ink =
                when (tag) {
                    context.getString(R.string.hub_tag_system) -> tokens.accent
                    context.getString(R.string.hub_tag_map) -> tokens.modeControl.accents[3]
                    context.getString(R.string.hub_tag_audio) -> tokens.modeControl.accents[1]
                    context.getString(R.string.hub_tag_entertainment) -> tokens.modeControl.accents[2]
                    else -> tokens.mutedInk
                }
            tagsFlow.addView(
                context.hubText(tag, regular = true).apply {
                    setTextColor(ink)
                    gravity = Gravity.CENTER
                    setPadding(8, 0, 8, 0)
                    background = context.hubShape(tokens.tint(ink), 16f)
                },
                LayoutParams(-2, 32),
            )
        }
    }

    private fun rebuildFooter(value: HubCardModel) {
        footer.removeAllViews()
        footer.addView(tagsFlow, LayoutParams(0, -2, 1f).apply { marginEnd = 12 })
        val eco = coonTokens(context).modeControl.accents[1]
        val isUpdate = value.action == HubCardAction.UPDATE
        val button =
            context.hubButton(
                context.getString(value.action.labelResource()),
                value.action.iconResource(),
                ink = if (isUpdate) eco else null,
                tint = if (isUpdate) eco else null,
                danger = value.action == HubCardAction.UNINSTALL || value.action == HubCardAction.REMOVE_UPDATES,
                height = 56,
                onClick = { onAction(model.packageName) },
            )
        button.isEnabled = value.action != HubCardAction.BLOCKED
        button.alpha = if (button.isEnabled) 1f else 0.55f
        button.contentDescription = context.getString(R.string.hub_action_name, button.text, value.name)
        footer.addView(button, LayoutParams(-2, 56))
        value.secondaryAction?.let { action ->
            val secondary =
                context.hubButton(
                    context.getString(action.labelResource()),
                    action.iconResource(),
                    danger = true,
                    height = 56,
                    onClick = { onRemoveUpdates(model.packageName) },
                )
            secondary.contentDescription =
                context.getString(R.string.hub_action_name, context.getString(action.labelResource()), value.name)
            footer.addView(secondary, LayoutParams(-2, 56).apply { marginStart = 12 })
        }
    }

    private fun singleLine(
        value: String = "",
        muted: Boolean = false,
        mono: Boolean = false,
    ): TextView =
        context.hubText(value, muted = muted, mono = mono).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
}
