package app.coon.feature.home.ui

import android.content.Context
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import app.coon.R
import app.coon.core.designsystem.CoonTokens
import app.coon.core.designsystem.coonTokens
import app.coon.core.designsystem.observeTheme
import kotlin.math.roundToInt

internal class CarDecorCard(
    context: Context,
    private val onPaintChanged: (Int) -> Unit,
) : ViewGroup(context) {
    private val surface = HomeGlassDrawable(Color.TRANSPARENT, CARD_CORNER_RADIUS)
    private val artwork =
        ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_XY
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
    var paintIndex: Int = 0
        private set

    init {
        background = surface
        clipChildren = false
        clipToPadding = false
        addView(artwork)
        isFocusable = true
        isClickable = true
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        setOnClickListener {
            setPaint((paintIndex + 1) % ARTWORK.size)
            onPaintChanged(paintIndex)
        }
        setPaint(0)
        observeTheme(::refreshTheme)
        refreshTheme(coonTokens(context))
    }

    fun setPaint(index: Int) {
        val selected = index.coerceIn(0, ARTWORK.lastIndex)
        if (paintIndex != selected || artwork.drawable == null) {
            paintIndex = selected
            artwork.setImageResource(ARTWORK[selected])
        }
        contentDescription =
            context.getString(R.string.car_paint_cycle_description, context.getString(LABELS[paintIndex]))
    }

    fun refreshTheme(tokens: CoonTokens) {
        surface.updateFill(tokens.tile)
    }

    override fun onMeasure(
        widthMeasureSpec: Int,
        heightMeasureSpec: Int,
    ) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
        val drawable = artwork.drawable
        val scale = ARTWORK_MAX_WIDTH / drawable.intrinsicWidth
        artwork.measure(
            MeasureSpec.makeMeasureSpec((drawable.intrinsicWidth * scale).roundToInt(), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec((drawable.intrinsicHeight * scale).roundToInt(), MeasureSpec.EXACTLY),
        )
    }

    override fun onLayout(
        changed: Boolean,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    ) {
        val imageLeft = ((width - artwork.measuredWidth) / 2f).roundToInt()
        artwork.layout(imageLeft, ARTWORK_TOP_OFFSET, imageLeft + artwork.measuredWidth, ARTWORK_TOP_OFFSET + artwork.measuredHeight)
    }

    private companion object {
        const val CARD_CORNER_RADIUS = 28f
        const val ARTWORK_MAX_WIDTH = 672f
        const val ARTWORK_TOP_OFFSET = -40

        val LABELS =
            intArrayOf(
                R.string.car_paint_white,
                R.string.car_paint_red,
                R.string.car_paint_gray,
                R.string.car_paint_blue,
                R.string.car_paint_silver,
            )
        val ARTWORK =
            intArrayOf(
                R.drawable.coolray_white,
                R.drawable.coolray_red,
                R.drawable.coolray_gray,
                R.drawable.coolray_blue,
                R.drawable.coolray_silver,
            )
    }
}
