package app.coon.feature.home.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import app.coon.R
import app.coon.core.designsystem.CoonTokens
import app.coon.core.designsystem.coonTokens
import app.coon.core.designsystem.observeTheme
import app.coon.feature.home.domain.ProjectionStatus

private const val TILE_PADDING = 24
private const val ICON_SIZE = 48
private const val TILE_RADIUS = 24f
private const val LABEL_SIZE = 24f
private const val STATUS_SIZE = 20f
private const val CONNECTED_ALPHA = 255
private const val DISCONNECTED_ALPHA = 140
private const val RIPPLE_ALPHA = 0x1f000000
private const val RGB_MASK = 0x00ffffff
private const val TAG = "CoonProjection"

internal class ProjectionTile(
    context: Context,
    private val nameRes: Int,
    iconRes: Int,
    private val onClick: () -> Unit,
) : LinearLayout(context) {
    private val surface = HomeGlassDrawable(Color.TRANSPARENT, TILE_RADIUS)
    private val icon =
        ImageView(context).apply {
            setImageResource(iconRes)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
    private val label = text(LABEL_SIZE)
    private val status = text(STATUS_SIZE)
    private val desaturated = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
    private var connected = false

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(TILE_PADDING, TILE_PADDING, TILE_PADDING, TILE_PADDING)
        background =
            RippleDrawable(ColorStateList.valueOf(RIPPLE_ALPHA), surface, HomeGlassDrawable(Color.WHITE, TILE_RADIUS))
        addView(icon, LayoutParams(ICON_SIZE, ICON_SIZE))
        addView(
            LinearLayout(context).apply {
                orientation = VERTICAL
                addView(label, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
                addView(status, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            },
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = TILE_PADDING },
        )
        isFocusable = true
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        setOnClickListener { onClick() }
        observeTheme(::refreshTheme)
        render(ProjectionStatus.DISCONNECTED)
    }

    fun render(value: ProjectionStatus) {
        Log.d(TAG, "render ${context.getString(nameRes)} -> $value")
        connected = value == ProjectionStatus.CONNECTED
        label.text = context.getString(nameRes)
        status.text =
            context.getString(
                if (connected) R.string.connectivity_connected else R.string.connectivity_disconnected,
            )
        contentDescription = "${label.text} ${status.text}"
        refreshTheme(coonTokens(context))
    }

    fun refreshTheme(tokens: CoonTokens) {
        surface.updateFill(tokens.tile)
        (background as RippleDrawable).setColor(ColorStateList.valueOf((tokens.ink and RGB_MASK) or RIPPLE_ALPHA))
        label.setTextColor(if (connected) tokens.ink else tokens.mutedInk)
        status.setTextColor(tokens.mutedInk)
        icon.imageAlpha = if (connected) CONNECTED_ALPHA else DISCONNECTED_ALPHA
        icon.colorFilter = if (connected) null else desaturated
    }

    private fun text(size: Float) =
        TextView(context).apply {
            textSize = size
            typeface = resources.getFont(R.font.lexend_regular)
            includeFontPadding = false
            setSingleLine()
            ellipsize = TextUtils.TruncateAt.END
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
}
