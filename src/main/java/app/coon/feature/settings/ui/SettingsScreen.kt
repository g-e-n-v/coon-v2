@file:Suppress("MagicNumber")

package app.coon.feature.settings.ui

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import app.coon.R
import app.coon.core.designsystem.CoonTokens
import app.coon.core.designsystem.coonTokens
import app.coon.core.designsystem.observeTheme
import app.coon.core.ui.ModalHost
import app.coon.feature.settings.domain.SteeringAction
import app.coon.feature.settings.domain.SteeringGesture
import app.coon.feature.settings.domain.SteeringGroup

private const val ROOT_PADDING_H = 32
private const val ROOT_PADDING_BOTTOM = 32
private const val NAV_WIDTH = 320
private const val NAV_ITEM_HEIGHT = 72
private const val DETAIL_RADIUS = 28f
private const val DETAIL_PADDING = 24
private const val GAP_LG = 32

/**
 * Composition của màn Cài đặt: rail nav + detail chứa panel của từng category
 * (panel là view riêng trong cùng package) và quản lý modal. Toàn bộ nội dung
 * panel sống trong SettingsSystemPanel / SettingsSteeringPanel /
 * SettingsDeveloperPanel.
 */
class SettingsScreen(
    context: Context,
    private val callbacks: Callbacks,
    private val modalHost: ModalHost,
) : ViewGroup(context) {
    interface Callbacks {
        fun onCategory(category: SettingsCategory)

        fun onLanguage(tag: String)

        fun onAutoStart(enabled: Boolean)

        fun onWifiBoot(enabled: Boolean)

        fun onAdbWifi(enabled: Boolean)

        fun onAdbUsb(enabled: Boolean)

        fun onSteeringAction(
            group: SteeringGroup,
            gesture: SteeringGesture,
            action: SteeringAction,
        )

        fun onSteeringReset()

        fun onOpenHub()
    }

    private var modal: SettingsModalView? = null

    private val navTiles =
        listOf(
            SettingsNavTile(
                context,
                SettingsCategory.SYSTEM,
                R.drawable.settings_cpu_linear,
                R.drawable.settings_cpu_bold,
                R.string.settings_system_title,
                callbacks::onCategory,
            ),
            SettingsNavTile(
                context,
                SettingsCategory.DISPLAY,
                R.drawable.settings_display_linear,
                R.drawable.settings_display_bold,
                R.string.settings_display_title,
                callbacks::onCategory,
            ),
            SettingsNavTile(
                context,
                SettingsCategory.STEERING,
                R.drawable.settings_gamepad_linear,
                R.drawable.settings_gamepad_bold,
                R.string.settings_steering_title,
                callbacks::onCategory,
            ),
            SettingsNavTile(
                context,
                SettingsCategory.DEVELOPER,
                R.drawable.settings_code_linear,
                R.drawable.settings_code_bold,
                R.string.settings_developer_title,
                callbacks::onCategory,
            ),
        )
    private val nav =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            navTiles.forEachIndexed { index, tile ->
                addView(tile, LinearLayout.LayoutParams(-1, NAV_ITEM_HEIGHT).apply { topMargin = if (index == 0) 0 else SETTINGS_GAP_XS })
            }
        }
    private val detail =
        FrameLayout(context).apply {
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
        }
    private val systemPanel =
        SettingsSystemPanel(
            context,
            onLanguageClick = ::showLanguageModal,
            onAutoStart = callbacks::onAutoStart,
        )
    private val placeholderPanel = settingsPlaceholderPanel(context)
    private val steeringPanel =
        SettingsSteeringPanel(
            context,
            onOpenHub = callbacks::onOpenHub,
            onSteeringAction = callbacks::onSteeringAction,
            onSteeringReset = callbacks::onSteeringReset,
            showSlotModal = ::showSlotModal,
            showResetModal = ::showResetModal,
        )
    private val developerPanel =
        SettingsDeveloperPanel(
            context,
            onWifiBoot = callbacks::onWifiBoot,
            onAdbWifi = callbacks::onAdbWifi,
            onAdbUsb = callbacks::onAdbUsb,
        )
    private val panels =
        mapOf(
            SettingsCategory.SYSTEM to systemPanel,
            SettingsCategory.DISPLAY to placeholderPanel,
            SettingsCategory.STEERING to steeringPanel,
            SettingsCategory.DEVELOPER to developerPanel,
        )

    init {
        addView(nav)
        addView(detail)
        panels.values.forEach { panel ->
            detail.addView(panel)
            panel.visibility = View.GONE
        }
        observeTheme(::refreshTheme)
        refreshTheme(coonTokens(context))
    }

    fun render(state: SettingsUiState) {
        navTiles.forEach { it.render(it.category == state.category) }
        panels.forEach { (category, panel) ->
            panel.visibility = if (category == state.category) View.VISIBLE else View.GONE
        }
        systemPanel.render(state.languageTag, state.autoStart)
        developerPanel.render(state)
        steeringPanel.render(state)
    }

    fun refreshTheme(tokens: CoonTokens) {
        detail.background =
            GradientDrawable().apply {
                setColor(tokens.tile)
                cornerRadius = DETAIL_RADIUS
                setStroke(1, tokens.border)
            }
    }

    fun handleLocaleChange() {
        systemPanel.rebindLocale()
        developerPanel.rebindLocale()
        steeringPanel.rebindLocale()
    }

    fun handleBack(): Boolean {
        val open = modal ?: return false
        open.close()
        modal = null
        return true
    }

    fun closeModal() {
        modal?.close()
    }

    private fun showLanguageModal(currentTag: String?) {
        val modalView =
            openModal(
                context.getString(R.string.settings_language_picker_label),
                context.getString(R.string.settings_language_picker_title),
            )
        languageOptions().forEach { option ->
            modalView.addOption(
                context.getString(option.label),
                languageMatches(option.tag, currentTag),
            ) { callbacks.onLanguage(option.tag) }
        }
    }

    private fun showSlotModal(row: SettingsSlotRow) {
        val title =
            context.getString(
                R.string.settings_steering_slot_description,
                context.getString(steeringGroupLabel(row.group)),
                context.getString(steeringGestureLabel(row.gesture)),
                context.getString(steeringActionLabel(row.slot.action)),
            )
        val modalView =
            openModal(
                context.getString(R.string.settings_steering_action_picker_label),
                title,
            )
        steeringActionOptions.forEach { (action, label) ->
            modalView.addOption(context.getString(label), action == row.slot.action) {
                callbacks.onSteeringAction(row.group, row.gesture, action)
            }
        }
    }

    private fun showResetModal() {
        val modalView =
            openModal(
                context.getString(R.string.settings_steering_reset_confirm_label),
                context.getString(R.string.settings_steering_reset_confirm_title),
            )
        modalView.addBody(context.getString(R.string.settings_steering_reset_confirm_body))
        modalView.addFooterButton(context.getString(R.string.settings_cancel), accent = false) { }
        modalView.addFooterButton(context.getString(R.string.settings_steering_reset_confirm_reset), accent = true) {
            callbacks.onSteeringReset()
        }
    }

    private fun openModal(
        label: String,
        title: String,
    ): SettingsModalView {
        handleBack()
        val modalView = SettingsModalView(context, label, title)
        modalView.onDismiss = {
            modalHost.detach(modalView)
            modal = null
        }
        modal = modalView
        modalHost.attach(modalView)
        return modalView
    }

    override fun onMeasure(
        widthMeasureSpec: Int,
        heightMeasureSpec: Int,
    ) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
        val paneWidth = measuredWidth - ROOT_PADDING_H * 2
        val paneHeight = (measuredHeight - ROOT_PADDING_BOTTOM).coerceAtLeast(0)
        val detailWidth = (paneWidth - NAV_WIDTH - GAP_LG).coerceAtLeast(0)
        val innerWidth = (detailWidth - DETAIL_PADDING * 2).coerceAtLeast(0)
        val innerHeight = (paneHeight - DETAIL_PADDING * 2).coerceAtLeast(0)
        nav.measure(
            MeasureSpec.makeMeasureSpec(NAV_WIDTH, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(paneHeight, MeasureSpec.EXACTLY),
        )
        detail.measure(
            MeasureSpec.makeMeasureSpec(detailWidth, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(paneHeight, MeasureSpec.EXACTLY),
        )
        panels.values.forEach { panel ->
            panel.measure(
                MeasureSpec.makeMeasureSpec(innerWidth, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(innerHeight, MeasureSpec.EXACTLY),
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
        val paneHeight = (height - ROOT_PADDING_BOTTOM).coerceAtLeast(0)
        nav.layout(ROOT_PADDING_H, 0, ROOT_PADDING_H + NAV_WIDTH, paneHeight)
        val detailLeft = ROOT_PADDING_H + NAV_WIDTH + GAP_LG
        detail.layout(detailLeft, 0, detailLeft + detail.measuredWidth, paneHeight)
        panels.values.forEach { panel ->
            panel.layout(DETAIL_PADDING, DETAIL_PADDING, DETAIL_PADDING + panel.measuredWidth, DETAIL_PADDING + panel.measuredHeight)
        }
    }
}
