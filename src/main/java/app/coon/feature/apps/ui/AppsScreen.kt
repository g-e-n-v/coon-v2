@file:Suppress("MagicNumber", "TooManyFunctions", "LargeClass")

package app.coon.feature.apps.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.coon.R
import app.coon.core.designsystem.CoonTokens
import app.coon.core.designsystem.coonTokens
import app.coon.core.designsystem.observeTheme
import app.coon.core.permissions.domain.AppOpEntry
import app.coon.core.ui.ModalHost
import app.coon.core.ui.RIPPLE_MASK
import app.coon.core.ui.roundedShape
import app.coon.feature.apps.domain.ApkInstallView
import app.coon.feature.apps.domain.AppAction
import app.coon.feature.apps.domain.AppKind
import app.coon.feature.apps.domain.AppOperation
import app.coon.feature.apps.domain.InstalledApp

internal const val DETAIL_RADIUS = 28f
internal const val DETAIL_MARGIN = 16
internal const val DETAIL_PADDING = 24
internal const val SECTION_GAP = 16
internal const val TITLE_SIZE = 32f
internal const val LABEL_SIZE = 22f
internal const val BODY_SIZE = 20f
internal const val SMALL_SIZE = 16f
internal const val DETAIL_ICON = 96
internal const val DETAIL_NAME_SIZE = 30f
internal const val ACTION_ROW_HEIGHT = 88
internal const val BUTTON_RADIUS = 14f
private const val LIST_WIDTH = 440
private const val ROW_RADIUS = 24f
private const val GROUP_HEIGHT = 48
private const val LIST_ICON = 60
private const val LIST_NAME_SIZE = 20f

class AppsCallbacks(
    val onRetry: () -> Unit,
    val onOpen: (String) -> Unit,
    val onAction: (AppAction, String) -> Unit,
    val onSelect: (String) -> Unit,
    val onConfirm: () -> Unit,
    val onClose: () -> Unit,
    val onPermissionToggle: (String, Boolean) -> Unit,
    val onGrantMissing: () -> Unit,
    val onApkInstall: () -> Unit,
    val onOpEdit: (AppOpEntry) -> Unit,
    val onAppOpMode: (Int, Int) -> Unit,
    val onBatteryExempt: (Boolean) -> Unit,
)

/** Màn Ứng dụng master-detail kiểu Stagelight: trái danh sách app, phải chi tiết + quyền + AppOps. */
class AppsScreen(
    context: Context,
    private val icons: AppIcons,
    private val callbacks: AppsCallbacks,
    private val modalHost: ModalHost,
) : FrameLayout(context) {
    private val title =
        TextView(context).apply {
            textSize = TITLE_SIZE
            typeface = resources.getFont(R.font.lexend_medium)
            includeFontPadding = false
            text = context.getString(R.string.apps_title)
        }
    private val subtitle = TextView(context)
    private val listBody = FrameLayout(context)
    private val listScroll =
        ScrollView(context).apply {
            isFillViewport = true
            contentDescription = context.getString(R.string.apps_title)
            addView(listBody, FrameLayout.LayoutParams(-1, -2))
        }
    private val listPane =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 24, 8, 24)
            addView(title, LinearLayout.LayoutParams(-2, -2))
            addView(subtitle, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 6 })
            addView(listScroll, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = 16 })
        }
    private val detail = AppsDetailPane(context, icons, callbacks)
    private val detailPane =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            clipToOutline = true
            outlineProvider =
                object : android.view.ViewOutlineProvider() {
                    override fun getOutline(
                        view: View,
                        outline: android.graphics.Outline,
                    ) {
                        outline.setRoundRect(0, 0, view.width, view.height, DETAIL_RADIUS)
                    }
                }
            addView(detail)
        }
    private val root =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(listPane, LinearLayout.LayoutParams(LIST_WIDTH, -1))
            addView(
                detailPane,
                LinearLayout.LayoutParams(0, -1, 1f).apply {
                    setMargins(DETAIL_MARGIN, DETAIL_MARGIN, DETAIL_MARGIN, DETAIL_MARGIN)
                },
            )
        }
    private var state: AppsUiState = AppsUiState.Loading
    private var forceRender = false
    private var modal: AppsModalView? = null
    private var renderedApps: List<InstalledApp>? = null
    private var renderedSelected: String? = null
    private val modalCallbacks =
        AppsModalCallbacks(
            onConfirm = callbacks.onConfirm,
            onClose = callbacks.onClose,
            onApkInstall = callbacks.onApkInstall,
            onAppOpMode = callbacks.onAppOpMode,
        )

    init {
        addView(root, LayoutParams(-1, -1))
        observeTheme(::refreshTheme)
        refreshTheme(coonTokens(context))
    }

    fun render(value: AppsUiState) {
        val previous = state
        val rerenderAll = forceRender
        state = value
        if (!rerenderAll && previous == value) return
        forceRender = false
        subtitle.text =
            when (value) {
                is AppsUiState.Content -> context.getString(R.string.apps_count, value.apps.size)
                else -> context.getString(R.string.apps_list_description)
            }
        subtitle.setTextColor(coonTokens(context).mutedInk)
        val scope = renderScopes(previous as? AppsUiState.Content, value as? AppsUiState.Content, rerenderAll)
        if (scope.list) {
            invalidateChangedIcons(previous as? AppsUiState.Content, value as? AppsUiState.Content)
            renderListBody()
        }
        if (scope.detail) detail.render(value as? AppsUiState.Content)
        renderModal(scope.modal)
    }

    /** Phạm vi cần vẽ lại: list đổi khi apps/selected đổi; detail kế thừa list; modal chỉ theo 3 lớp modal. */
    private fun renderScopes(
        prev: AppsUiState.Content?,
        next: AppsUiState.Content?,
        rerenderAll: Boolean,
    ): RenderScope {
        val crossedContent = (prev == null) != (next == null)
        val list = rerenderAll || crossedContent || prev?.apps != next?.apps || prev?.selected != next?.selected
        val detail =
            list ||
                prev?.permissions != next?.permissions ||
                prev?.appOps != next?.appOps ||
                prev?.signature != next?.signature ||
                prev?.batteryExempt != next?.batteryExempt
        val modal =
            rerenderAll ||
                crossedContent ||
                prev?.operation != next?.operation ||
                prev?.appOps?.selectedOp != next?.appOps?.selectedOp ||
                prev?.apk != next?.apk
        return RenderScope(list, detail, modal)
    }

    private class RenderScope(
        val list: Boolean,
        val detail: Boolean,
        val modal: Boolean,
    )

    fun refreshTheme(tokens: CoonTokens) {
        title.setTextColor(tokens.ink)
        subtitle.setTextColor(tokens.mutedInk)
        detailPane.background =
            GradientDrawable().apply {
                setColor(tokens.tile)
                cornerRadius = DETAIL_RADIUS
                setStroke(1, tokens.border)
            }
        forceRender = true
        renderedApps = null
        render(state)
    }

    fun handleBack(): Boolean {
        if (modal == null) return false
        callbacks.onClose()
        return true
    }

    fun closeModal() {
        modal?.close()
        modal = null
    }

    // region list (trái)

    private fun renderListBody() {
        val content = state as? AppsUiState.Content
        if (content != null && renderedApps == content.apps) {
            updateSelectionHighlight(renderedSelected, content.selected)
            renderedSelected = content.selected
            return
        }
        val y = listScroll.scrollY
        listBody.removeAllViews()
        when (val value = state) {
            is AppsUiState.Loading ->
                listBody.addView(appsCenteredText(context, context.getString(R.string.apps_loading)), LayoutParams(-1, -1))
            is AppsUiState.Error -> listBody.addView(errorPanel(tokens = coonTokens(context)), LayoutParams(-1, -1))
            is AppsUiState.Content -> listBody.addView(listPanel(value.apps), LayoutParams(-1, -2))
        }
        renderedApps = content?.apps
        renderedSelected = content?.selected
        listScroll.post { listScroll.scrollTo(0, y.coerceAtLeast(0)) }
    }

    private fun updateSelectionHighlight(
        previous: String?,
        current: String?,
    ) {
        if (previous == current) return
        val tokens = coonTokens(context)
        listOfNotNull(previous, current).distinct().forEach { pkg ->
            rowFor(pkg)?.let { row -> row.background = rowBackground(pkg == current, tokens) }
        }
    }

    private fun rowFor(packageName: String): View? {
        for (panelIndex in 0 until listBody.childCount) {
            val panel = listBody.getChildAt(panelIndex) as? LinearLayout ?: continue
            for (rowIndex in 0 until panel.childCount) {
                val row = panel.getChildAt(rowIndex)
                if (row.tag == packageName) return row
            }
        }
        return null
    }

    private fun rowBackground(
        selected: Boolean,
        tokens: CoonTokens,
    ): RippleDrawable =
        RippleDrawable(
            ColorStateList.valueOf(tokens.modeControl.rippleInk),
            roundedShape(ROW_RADIUS, if (selected) tokens.tint(tokens.accent) else 0x00000000),
            roundedShape(ROW_RADIUS, RIPPLE_MASK),
        )

    private fun invalidateChangedIcons(
        prev: AppsUiState.Content?,
        next: AppsUiState.Content?,
    ) {
        if (prev == null || next == null) return
        val before = prev.apps.associate { it.packageName to it.versionCode }
        next.apps.forEach { app -> if (before[app.packageName] != app.versionCode) icons.invalidate(app.packageName) }
        val kept = next.apps.map { it.packageName }.toSet()
        (before.keys - kept).forEach(icons::invalidate)
    }

    /** Danh sách đơn cột kiểu Stagelight: icon + tên (to) + package + version, nhóm theo loại. */
    private fun listPanel(apps: List<InstalledApp>): LinearLayout {
        val tokens = coonTokens(context)
        val panel =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, 0, 0, 8)
            }
        val counts = apps.groupingBy { it.kind }.eachCount()
        var group: AppKind? = null
        val selected = (state as? AppsUiState.Content)?.selected
        apps.forEach { app ->
            if (app.kind != group) {
                group = app.kind
                panel.addView(
                    groupRow(groupLabel(app.kind), counts.getValue(app.kind), tokens),
                    LinearLayout.LayoutParams(-1, GROUP_HEIGHT),
                )
            }
            panel.addView(
                listRow(app, selected == app.packageName, tokens),
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = 2 },
            )
        }
        return panel
    }

    private fun groupRow(
        label: Int,
        count: Int,
        tokens: CoonTokens,
    ): LinearLayout =
        LinearLayout(context).apply {
            setPadding(12, 12, 12, 4)
            addView(
                TextView(context).apply {
                    text = context.getString(R.string.apps_group_label, context.getString(label), count)
                    textSize = SMALL_SIZE
                    typeface = resources.getFont(R.font.lexend_light)
                    includeFontPadding = false
                    setTextColor(tokens.ink)
                },
            )
        }

    private fun listRow(
        app: InstalledApp,
        selected: Boolean,
        tokens: CoonTokens,
    ): LinearLayout {
        val icon = ImageView(context)
        icons.bind(app.packageName, icon)
        return LinearLayout(context).apply {
            tag = app.packageName
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(12, 14, 12, 14)
            isClickable = true
            isFocusable = true
            background = rowBackground(selected, tokens)
            setOnClickListener { callbacks.onSelect(app.packageName) }
            addView(icon, LinearLayout.LayoutParams(LIST_ICON, LIST_ICON))
            addView(
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(
                        appsCardText(
                            context,
                            app.label,
                            LIST_NAME_SIZE,
                            inkColor = if (app.enabled) tokens.ink else tokens.faintInk,
                        ),
                    )
                    addView(
                        appsCardText(context, app.packageName, SMALL_SIZE, inkColor = tokens.mutedInk),
                        LinearLayout.LayoutParams(-1, -2).apply { topMargin = 2 },
                    )
                    addView(
                        appsCardText(context, app.versionName ?: app.versionCode.toString(), SMALL_SIZE, inkColor = tokens.faintInk),
                        LinearLayout.LayoutParams(-1, -2).apply { topMargin = 2 },
                    )
                },
                LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = 24 },
            )
        }
    }

    // endregion

    // region dùng chung

    private fun errorPanel(tokens: CoonTokens): View =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            addView(appsCenteredText(context, context.getString(R.string.apps_load_error), tokens))
            addView(
                retryButton(tokens),
                LinearLayout.LayoutParams(-2, 64).apply { topMargin = 24 },
            )
        }

    private fun retryButton(tokens: CoonTokens): TextView =
        TextView(context).apply {
            text = context.getString(R.string.apps_retry)
            textSize = BODY_SIZE
            typeface = resources.getFont(R.font.lexend_light)
            includeFontPadding = false
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            setOnClickListener { callbacks.onRetry() }
            background =
                RippleDrawable(
                    ColorStateList.valueOf(tokens.modeControl.rippleInk),
                    roundedShape(BUTTON_RADIUS, tokens.glassTint),
                    roundedShape(BUTTON_RADIUS, RIPPLE_MASK),
                )
        }

    private fun renderModal(changed: Boolean) {
        val content = state as? AppsUiState.Content
        val opModal = content?.appOps?.takeIf { it.selectedOp != null }
        val modalState = opModal ?: content?.apk ?: content?.operation
        if (modalState == null) {
            if (modal != null) {
                modal?.close()
                modal = null
            }
            return
        }
        val existing = modal
        if (existing != null && !changed) return
        val view =
            existing ?: AppsModalView(context, modalCallbacks).also { created ->
                created.onScrimTap = { callbacks.onClose() }
                created.onDismiss = {
                    modalHost.detach(created)
                    if (modal === created) modal = null
                }
                modal = created
                modalHost.attach(created)
            }
        when (modalState) {
            is AppOpsState -> view.renderAppOpModes(requireNotNull(modalState.selectedOp))
            is ApkInstallView -> view.renderApk(modalState)
            is AppOperation -> {
                val target = content?.apps?.firstOrNull { it.packageName == modalState.packageName }
                view.renderOperation(modalState.copy(label = target?.label ?: modalState.label))
            }
        }
    }

    private fun groupLabel(kind: AppKind): Int =
        when (kind) {
            AppKind.USER -> R.string.apps_group_user
            AppKind.UPDATED_SYSTEM -> R.string.apps_group_updated_system
            AppKind.SYSTEM -> R.string.apps_group_system
        }

    // endregion
}
