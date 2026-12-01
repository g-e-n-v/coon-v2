package app.coon.app

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.FrameLayout
import app.coon.core.designsystem.CoonTokens
import app.coon.core.designsystem.NativeStageDrawable
import app.coon.core.designsystem.coonTokens
import app.coon.core.designsystem.observeTheme
import app.coon.core.ui.ModalHost

private const val STAGE_RAIL_WIDTH = 120
private const val STAGE_STATUS_BAR_HEIGHT = 56

internal class CoonStage(
    context: Context,
    navigate: (Int) -> Unit,
) : ViewGroup(context),
    ModalHost {
    val rail = CoonRail(context, navigate)
    val statusBar = CoonStatusBar(context)
    val content = FrameLayout(context)
    private var overlay: View? = null
    private var insetLeft = 0
    private var insetTop = 0
    private var insetRight = 0
    private var insetBottom = 0

    init {
        addView(rail)
        addView(statusBar)
        addView(content)
        observeTheme(::refreshTheme)
        refreshTheme(coonTokens(context))
    }

    fun refreshTheme(tokens: CoonTokens) {
        background = NativeStageDrawable(tokens.stage)
    }

    fun setStatusBarVisible(visible: Boolean) {
        val target = if (visible) View.VISIBLE else View.GONE
        if (statusBar.visibility != target) {
            statusBar.visibility = target
            requestLayout()
        }
    }

    fun show(view: View?) {
        if (content.childCount == 1 && content.getChildAt(0) === view) return
        content.removeAllViews()
        if (view != null) {
            content.addView(view, FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }
    }

    override fun attach(view: View) {
        if (overlay === view) return
        clearOverlay()
        overlay = view
        addView(view, FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        requestLayout()
    }

    override fun detach(view: View) {
        if (overlay === view) clearOverlay()
    }

    private fun clearOverlay() {
        val current = overlay ?: return
        removeView(current)
        overlay = null
        requestLayout()
    }

    @Suppress("DEPRECATION") // WindowInsets.getInsets (replacement) is API 30+; HU runs API 28.
    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        val left = insets.systemWindowInsetLeft
        val top = insets.systemWindowInsetTop
        val right = insets.systemWindowInsetRight
        val bottom = insets.systemWindowInsetBottom
        val horizontalChanged = insetLeft != left || insetRight != right
        val verticalChanged = insetTop != top || insetBottom != bottom
        if (horizontalChanged || verticalChanged) {
            insetLeft = left
            insetTop = top
            insetRight = right
            insetBottom = bottom
            requestLayout()
        }
        return insets.consumeSystemWindowInsets()
    }

    override fun onMeasure(
        widthMeasureSpec: Int,
        heightMeasureSpec: Int,
    ) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(width, height)
        val safeWidth = (width - insetLeft - insetRight).coerceAtLeast(0)
        val safeHeight = (height - insetTop - insetBottom).coerceAtLeast(0)
        val statusVisible = statusBar.visibility == View.VISIBLE
        val statusHeight = if (statusVisible) STAGE_STATUS_BAR_HEIGHT else 0
        val paneHeight = (safeHeight - statusHeight).coerceAtLeast(0)
        rail.measure(
            MeasureSpec.makeMeasureSpec(STAGE_RAIL_WIDTH, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(safeHeight, MeasureSpec.EXACTLY),
        )
        statusBar.measure(
            MeasureSpec.makeMeasureSpec((safeWidth - STAGE_RAIL_WIDTH).coerceAtLeast(0), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(STAGE_STATUS_BAR_HEIGHT, MeasureSpec.EXACTLY),
        )
        content.measure(
            MeasureSpec.makeMeasureSpec((safeWidth - STAGE_RAIL_WIDTH).coerceAtLeast(0), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(paneHeight, MeasureSpec.EXACTLY),
        )
        overlay?.measure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
        )
    }

    override fun onLayout(
        changed: Boolean,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    ) {
        val railRight = insetLeft + STAGE_RAIL_WIDTH
        val paneRight = (width - insetRight).coerceAtLeast(railRight)
        val safeBottom = (height - insetBottom).coerceAtLeast(insetTop)
        rail.layout(insetLeft, insetTop, railRight, safeBottom)
        val statusVisible = statusBar.visibility == View.VISIBLE
        val statusHeight = if (statusVisible) STAGE_STATUS_BAR_HEIGHT else 0
        if (statusVisible) {
            statusBar.layout(railRight, insetTop, paneRight, insetTop + STAGE_STATUS_BAR_HEIGHT)
        }
        val contentTop = (insetTop + statusHeight).coerceAtMost(safeBottom)
        content.layout(railRight, contentTop, paneRight, safeBottom)
        overlay?.layout(0, 0, width, height)
    }
}
