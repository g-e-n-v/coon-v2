@file:Suppress("MagicNumber")

package app.coon.core.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.coon.R
import app.coon.core.designsystem.CoonTokens
import app.coon.core.designsystem.coonTokens
import app.coon.core.designsystem.observeTheme

private const val MODAL_WIDTH = 560
private const val MODAL_RADIUS = 28f
private const val MODAL_BUTTON_HEIGHT = 64
private const val MODAL_BUTTON_RADIUS = 20f

/**
 * Khung modal dùng chung: scrim + panel 560 giữa màn (header icon/tiêu đề/subtitle + divider +
 * nội dung cuộn được + footer nút). Feature tự đổ nội dung; modal phủ toàn màn qua [ModalHost].
 */
open class CoonModalView(
    context: Context,
) : FrameLayout(context) {
    var onDismiss: (() -> Unit)? = null
    var onScrimTap: (() -> Unit)? = null
    val icon = ImageView(context)
    val title = TextView(context)
    val subtitle = TextView(context)
    val content = LinearLayout(context)
    val footer = LinearLayout(context)

    private val footerButtons = mutableListOf<FooterButton>()
    private val divider = View(context)
    private val panel = panel(context)

    init {
        observeTheme(::refreshTheme)
        repaintChrome(coonTokens(context))
        isClickable = true
        isFocusable = true
        setOnClickListener { onScrimTap?.invoke() ?: close() }
        addView(panel, LayoutParams(MODAL_WIDTH, LayoutParams.WRAP_CONTENT, Gravity.CENTER))
    }

    /** Bật icon bên trái tiêu đề (mặc định ẩn). */
    fun showHeaderIcon(resource: Int) {
        icon.setImageResource(resource)
        icon.imageTintList = ColorStateList.valueOf(coonTokens(context).mutedInk)
        icon.visibility = View.VISIBLE
    }

    fun addFooterButton(
        label: String,
        accent: Boolean = false,
        danger: Boolean = false,
        onClick: () -> Unit,
    ) {
        val button = FooterButton(label, accent, danger, onClick)
        footerButtons += button
        footer.visibility = View.VISIBLE
        footer.addView(button, LinearLayout.LayoutParams(-2, MODAL_BUTTON_HEIGHT).apply { marginStart = 24 })
    }

    fun clearFooterButtons() {
        footer.removeAllViews()
        footerButtons.clear()
        footer.visibility = View.GONE
    }

    open fun refreshTheme(tokens: CoonTokens) {
        repaintChrome(tokens)
    }

    private fun repaintChrome(tokens: CoonTokens) {
        setBackgroundColor(tokens.modalScrim)
        panel.background = roundedShape(MODAL_RADIUS, tokens.modalPanel).apply { setStroke(1, tokens.border) }
        if (icon.imageTintList != null) icon.imageTintList = ColorStateList.valueOf(tokens.mutedInk)
        title.setTextColor(tokens.ink)
        subtitle.setTextColor(tokens.mutedInk)
        divider.setBackgroundColor(tokens.border)
        footerButtons.forEach { it.refreshTheme(tokens) }
    }

    private inner class FooterButton(
        label: String,
        private val accent: Boolean,
        private val danger: Boolean,
        onClick: () -> Unit,
    ) : TextView(context) {
        init {
            text = label
            textSize = 20f
            typeface = resources.getFont(R.font.lexend_regular)
            gravity = Gravity.CENTER
            includeFontPadding = false
            minWidth = MODAL_BUTTON_HEIGHT
            setPadding(24, 0, 24, 0)
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
            refreshTheme(coonTokens(context))
        }

        fun refreshTheme(tokens: CoonTokens) {
            setTextColor(
                when {
                    danger -> tokens.modeControl.accents[3]
                    accent -> tokens.accent
                    else -> tokens.ink
                },
            )
            background =
                RippleDrawable(
                    ColorStateList.valueOf(tokens.modeControl.rippleInk),
                    roundedShape(MODAL_BUTTON_RADIUS, if (danger) tokens.tint(tokens.modeControl.accents[3]) else tokens.glassTint),
                    roundedShape(MODAL_BUTTON_RADIUS, RIPPLE_MASK),
                )
        }
    }

    fun close() {
        onDismiss?.invoke()
        onDismiss = null
        (parent as? ViewGroup)?.removeView(this)
    }

    private fun panel(context: Context): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
            setOnClickListener { }
            addView(header(context))
            addView(
                divider,
                LinearLayout.LayoutParams(-1, 1).apply { setMargins(0, 16, 0, 16) },
            )
            content.orientation = LinearLayout.VERTICAL
            addView(
                ScrollView(context).apply {
                    isVerticalScrollBarEnabled = false
                    addView(content)
                },
                LinearLayout.LayoutParams(-1, -2),
            )
            footer.gravity = Gravity.END or Gravity.CENTER_VERTICAL
            footer.visibility = View.GONE
            addView(footer, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 16 })
        }

    private fun header(context: Context): LinearLayout {
        icon.visibility = View.GONE
        icon.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        title.apply {
            textSize = 24f
            typeface = resources.getFont(R.font.lexend_light)
            includeFontPadding = false
            maxLines = 2
        }
        subtitle.apply {
            textSize = 20f
            typeface = resources.getFont(R.font.lexend_light)
            includeFontPadding = false
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            visibility = View.GONE
        }
        val labels =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(16, 0, 0, 0)
                addView(title)
                addView(subtitle, LinearLayout.LayoutParams(-1, 32))
            }
        return LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(icon, LinearLayout.LayoutParams(56, 56))
            addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
        }
    }
}
