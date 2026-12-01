package app.coon.feature.home.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import app.coon.R
import app.coon.core.connectivity.domain.ConnectionState
import app.coon.core.connectivity.domain.ConnectionStatus
import app.coon.core.connectivity.domain.labelResource
import app.coon.core.designsystem.CoonTokens
import app.coon.core.designsystem.coonTokens
import app.coon.core.designsystem.observeTheme

private const val TILE_PADDING = 16
private const val ICON_SIZE = 48
private const val TILE_RADIUS = 24f
private const val RIPPLE_ALPHA = 0x1f000000
private const val RGB_MASK = 0x00ffffff

internal class ConnectivityTile(
    context: Context,
    private val wifi: Boolean,
    onClick: () -> Unit,
) : LinearLayout(context) {
    private val surface = HomeGlassDrawable(Color.TRANSPARENT, TILE_RADIUS)
    private val icon = ImageView(context)
    private val title = text(24f)
    private val subtitle = text(20f).apply { typeface = Typeface.create("monospace", Typeface.NORMAL) }
    private var state = ConnectionState(ConnectionStatus.UNKNOWN)

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(TILE_PADDING, TILE_PADDING, TILE_PADDING, TILE_PADDING)
        background =
            RippleDrawable(ColorStateList.valueOf(RIPPLE_ALPHA), surface, HomeGlassDrawable(Color.WHITE, TILE_RADIUS))
        icon.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(icon, LayoutParams(ICON_SIZE, ICON_SIZE))
        addView(
            LinearLayout(context).apply {
                orientation = VERTICAL
                addView(title, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
                addView(subtitle, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            },
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = TILE_PADDING },
        )
        isFocusable = true
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        setOnClickListener { onClick() }
        observeTheme(::refreshTheme)
        render(state)
    }

    fun render(value: ConnectionState) {
        state = value
        val connected = value.status == ConnectionStatus.CONNECTED
        val label = context.getString(if (wifi) R.string.connectivity_wifi else R.string.connectivity_bluetooth)
        title.text = value.status.labelResource()?.let(context::getString) ?: (value.name ?: label)
        subtitle.text = value.ipv4
        subtitle.visibility = if (wifi && connected && value.ipv4 != null) View.VISIBLE else View.GONE
        icon.setImageResource(
            when {
                !wifi -> R.drawable.ic_bluetooth
                value.status == ConnectionStatus.OFF -> R.drawable.ic_wifi_off
                else -> R.drawable.ic_wifi
            },
        )
        contentDescription =
            listOfNotNull(label, title.text.toString(), value.ipv4.takeIf { wifi && connected }).joinToString(" ")
        refreshTheme(coonTokens(context))
    }

    fun refreshTheme(tokens: CoonTokens) {
        surface.updateFill(tokens.tile)
        (background as RippleDrawable).setColor(ColorStateList.valueOf((tokens.ink and RGB_MASK) or RIPPLE_ALPHA))
        title.setTextColor(if (state.status == ConnectionStatus.CONNECTED) tokens.ink else tokens.mutedInk)
        subtitle.setTextColor(tokens.mutedInk)
        icon.imageTintList =
            ColorStateList.valueOf(
                if (state.status == ConnectionStatus.OFF ||
                    state.status == ConnectionStatus.UNKNOWN
                ) {
                    tokens.mutedInk
                } else {
                    tokens.accent
                },
            )
    }

    private fun text(size: Float) =
        TextView(context).apply {
            textSize = size
            typeface = resources.getFont(R.font.lexend_light)
            includeFontPadding = false
            setSingleLine()
            ellipsize = TextUtils.TruncateAt.END
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
}
