@file:Suppress("MagicNumber", "TooManyFunctions", "LargeClass")

package app.coon.feature.apps.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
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
import app.coon.core.permissions.domain.AppPermission
import app.coon.core.permissions.domain.PermissionAccess
import app.coon.core.permissions.domain.PermissionRules
import app.coon.core.ui.RIPPLE_MASK
import app.coon.core.ui.roundedShape
import app.coon.feature.apps.domain.AppAction
import app.coon.feature.apps.domain.AppKind
import app.coon.feature.apps.domain.InstalledApp
import app.coon.feature.apps.domain.VitalApps

/** Pane chi tiết (phải) của Ứng dụng: header, hành động, quyền và AppOps của app đang chọn. */
internal class AppsDetailPane(
    context: Context,
    private val icons: AppIcons,
    private val callbacks: AppsCallbacks,
) : FrameLayout(context) {
    /** null khi Loading/Error hoặc chưa chọn app: hiện placeholder. */
    private var appOpsExpanded = false
    private var scroll: ScrollView? = null
    private var renderedSelection: String? = null

    fun render(content: AppsUiState.Content?) {
        val tokens = coonTokens(context)
        val selected = content?.selected?.let { name -> content.apps.firstOrNull { it.packageName == name } }
        val selection = selected?.packageName
        val sameSelection = selection != null && selection == renderedSelection
        if (!sameSelection) appOpsExpanded = false
        val view = scroller()
        val y = view.scrollY
        view.removeAllViews()
        view.addView(
            if (selected == null) {
                detailPlaceholder()
            } else {
                detailPanel(selected, content, tokens)
            },
            FrameLayout.LayoutParams(-1, -2),
        )
        if (sameSelection) {
            view.post { view.scrollTo(0, y) }
        } else {
            view.scrollTo(0, 0)
        }
        renderedSelection = selection
    }

    private fun scroller(): ScrollView {
        val existing = scroll
        if (existing != null) return existing
        return ScrollView(context)
            .apply {
                isFillViewport = true
                scroll = this
            }.also { addView(it, FrameLayout.LayoutParams(-1, -1)) }
    }

    private fun detailPlaceholder(): View =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(DETAIL_PADDING, DETAIL_PADDING * 6, DETAIL_PADDING, DETAIL_PADDING)
            addView(appsCenteredText(context, context.getString(R.string.apps_detail_placeholder)))
        }

    private fun detailPanel(
        app: InstalledApp,
        content: AppsUiState.Content,
        tokens: CoonTokens,
    ): LinearLayout {
        val panel =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(DETAIL_PADDING, DETAIL_PADDING, DETAIL_PADDING, DETAIL_PADDING + 32)
            }
        panel.addView(detailHeader(app, tokens))
        panel.addView(
            infoRows(app, content, tokens),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = SECTION_GAP },
        )
        if (!VitalApps.isVital(app.packageName)) {
            panel.addView(
                actionSection(app, tokens),
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = SECTION_GAP },
            )
        } else {
            panel.addView(
                appsBodyText(context, context.getString(R.string.apps_vital_note), tokens),
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = SECTION_GAP },
            )
        }
        panel.addView(
            permissionsHeading(app, tokens),
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = SECTION_GAP * 2 + 8
                bottomMargin = SECTION_GAP
            },
        )
        content.permissions?.let { panel.addView(permissionsSection(it, tokens)) }
        panel.addView(
            appOpsGroup(content, tokens),
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = SECTION_GAP * 2 + 8
                bottomMargin = SECTION_GAP
            },
        )
        return panel
    }

    /** Nhóm AppOps thu gọn được: heading đếm số op, click mở/đóng; mặc định đóng. */
    private fun appOpsGroup(
        content: AppsUiState.Content,
        tokens: CoonTokens,
    ): LinearLayout {
        val group =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
            }

        fun fill() {
            group.removeAllViews()
            group.addView(
                appOpsHeading(content.appOps, tokens) {
                    appOpsExpanded = !appOpsExpanded
                    fill()
                },
            )
            if (appOpsExpanded) content.appOps?.let { group.addView(appOpsSection(it, content.batteryExempt, tokens)) }
        }
        fill()
        return group
    }

    /** Heading AppOps thu gọn được: chevron xuống khi đóng, lên khi mở, nhãn kèm số op. */
    private fun appOpsHeading(
        appOps: AppOpsState?,
        tokens: CoonTokens,
        onToggle: () -> Unit,
    ): LinearLayout {
        val count = appOps?.items?.takeUnless { appOps.error }?.size
        val label =
            if (count != null) {
                context.getString(R.string.apps_group_label, "AppOps", count)
            } else {
                "AppOps"
            }
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            minimumHeight = 56
            setPadding(4, 12, 4, 12)
            background =
                RippleDrawable(
                    ColorStateList.valueOf(tokens.modeControl.rippleInk),
                    roundedShape(BUTTON_RADIUS, 0x00000000),
                    roundedShape(BUTTON_RADIUS, RIPPLE_MASK),
                )
            addView(appsHeading(context, label, tokens), LinearLayout.LayoutParams(0, -2, 1f))
            addView(
                ImageView(context).apply {
                    setImageResource(R.drawable.settings_chevron_linear)
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    imageTintList = ColorStateList.valueOf(tokens.ink)
                    rotation = if (appOpsExpanded) 270f else 90f
                },
                LinearLayout.LayoutParams(28, 28),
            )
            setOnClickListener { onToggle() }
        }
    }

    /** Header kiểu Stagelight: icon trái, tên + package bên phải (tên trên, package dưới). */
    private fun detailHeader(
        app: InstalledApp,
        tokens: CoonTokens,
    ): LinearLayout {
        val icon = ImageView(context)
        icons.bind(app.packageName, icon)
        val labels =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                addView(
                    TextView(context).apply {
                        text = app.label
                        textSize = DETAIL_NAME_SIZE
                        typeface = resources.getFont(R.font.lexend_medium)
                        includeFontPadding = false
                        maxLines = 2
                        ellipsize = TextUtils.TruncateAt.END
                        setTextColor(if (app.enabled) tokens.ink else tokens.faintInk)
                    },
                )
                addView(
                    TextView(context).apply {
                        text = app.packageName
                        textSize = SMALL_SIZE
                        typeface = resources.getFont(R.font.lexend_light)
                        includeFontPadding = false
                        setTextColor(tokens.mutedInk)
                    },
                    LinearLayout.LayoutParams(-1, -2).apply { topMargin = 4 },
                )
            }
        return LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(icon, LinearLayout.LayoutParams(DETAIL_ICON, DETAIL_ICON))
            addView(labels, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = SECTION_GAP })
        }
    }

    /** Card thông tin kiểu Stagelight: label trái xám, value phải trắng. */
    private fun infoRows(
        app: InstalledApp,
        content: AppsUiState.Content,
        tokens: CoonTokens,
    ): LinearLayout {
        val section =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                background = roundedShape(BUTTON_RADIUS, tokens.modeControl.inset)
                setPadding(DETAIL_PADDING - 8, DETAIL_PADDING - 10, DETAIL_PADDING - 8, DETAIL_PADDING - 10)
            }
        section.addView(
            infoRow(
                context.getString(R.string.apps_info_version),
                app.versionName ?: app.versionCode.toString(),
                tokens,
            ),
            LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 10 },
        )
        section.addView(
            infoRow(context.getString(R.string.apps_info_type), context.getString(appKindLabel(app.kind)), tokens),
            LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 10 },
        )
        content.signature?.let { (subject, fingerprint) ->
            section.addView(
                infoRow(context.getString(R.string.apps_info_signature), subject, tokens),
                LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 10 },
            )
            section.addView(
                infoRow(context.getString(R.string.apps_info_signer), fingerprint, tokens),
            )
        }
        return section
    }

    private fun infoRow(
        label: String,
        value: String,
        tokens: CoonTokens,
    ): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(
                TextView(context).apply {
                    text = label
                    textSize = BODY_SIZE
                    typeface = resources.getFont(R.font.lexend_light)
                    includeFontPadding = false
                    setTextColor(tokens.mutedInk)
                },
                LinearLayout.LayoutParams(0, -2, 1f),
            )
            addView(
                TextView(context).apply {
                    text = value
                    textSize = BODY_SIZE
                    typeface = resources.getFont(R.font.lexend_light)
                    includeFontPadding = false
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    gravity = Gravity.END
                    setTextColor(tokens.ink)
                },
                LinearLayout.LayoutParams(0, -2, 1f),
            )
        }

    /** Hàng nút kiểu Stagelight: một hàng ngang, nút chữ nhật bo 14, màu theo hành động. */
    private fun actionSection(
        app: InstalledApp,
        tokens: CoonTokens,
    ): LinearLayout {
        val section = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val buttonParams =
            LinearLayout.LayoutParams(0, ACTION_ROW_HEIGHT, 1f).apply {
                marginStart = 4
                marginEnd = 4
            }
        section.addView(
            actionButton(context.getString(lifecycleLabel(app)), false, true, tokens) {
                callbacks.onAction(if (app.enabled) AppAction.DISABLE else AppAction.ENABLE, app.packageName)
            },
            buttonParams,
        )
        uninstallLabel(app)?.let { label ->
            val action =
                if (app.kind == AppKind.USER) AppAction.UNINSTALL else AppAction.REMOVE_UPDATES
            section.addView(
                actionButton(label, true, true, tokens) {
                    callbacks.onAction(action, app.packageName)
                },
                buttonParams,
            )
        }
        section.addView(
            actionButton(context.getString(R.string.apps_action_force_stop), false, true, tokens) {
                callbacks.onAction(AppAction.FORCE_STOP, app.packageName)
            },
            buttonParams,
        )
        section.addView(
            actionButton(context.getString(R.string.apps_action_open), false, app.launchable, true, tokens) {
                callbacks.onOpen(app.packageName)
            },
            buttonParams,
        )
        return section
    }

    private fun actionButton(
        label: String,
        danger: Boolean,
        enabled: Boolean,
        tokens: CoonTokens,
        onClick: () -> Unit,
    ): TextView = actionButton(label, danger, enabled, false, tokens, onClick)

    private fun actionButton(
        label: String,
        danger: Boolean,
        enabled: Boolean,
        filled: Boolean,
        tokens: CoonTokens,
        onClick: () -> Unit,
    ): TextView =
        TextView(context).apply {
            text = label
            textSize = BODY_SIZE
            typeface = resources.getFont(R.font.lexend_light)
            includeFontPadding = false
            gravity = Gravity.CENTER
            maxLines = 2
            setPadding(8, 8, 8, 8)
            isClickable = enabled
            isFocusable = enabled
            if (enabled) {
                setOnClickListener { onClick() }
                setTextColor(
                    when {
                        filled -> tokens.modeControl.selected
                        danger -> tokens.modeControl.accents[3]
                        else -> tokens.ink
                    },
                )
                background =
                    RippleDrawable(
                        ColorStateList.valueOf(tokens.modeControl.rippleInk),
                        roundedShape(
                            BUTTON_RADIUS,
                            when {
                                filled -> tokens.accent
                                danger -> tokens.tint(tokens.modeControl.accents[3])
                                else -> tokens.glassTint
                            },
                        ),
                        roundedShape(BUTTON_RADIUS, RIPPLE_MASK),
                    )
            } else {
                alpha = 0.4f
                setTextColor(tokens.mutedInk)
                background =
                    GradientDrawable().apply {
                        setColor(tokens.glassTint)
                        cornerRadius = BUTTON_RADIUS
                    }
            }
        }

    private fun lifecycleLabel(app: InstalledApp): Int = if (app.enabled) R.string.apps_action_disable else R.string.apps_action_enable

    private fun uninstallLabel(app: InstalledApp): String? =
        when (app.kind) {
            AppKind.USER -> context.getString(R.string.apps_action_uninstall)
            AppKind.UPDATED_SYSTEM -> context.getString(R.string.apps_action_remove_updates)
            else -> null
        }

    private fun permissionsSection(
        permissions: PermissionsState,
        tokens: CoonTokens,
    ): LinearLayout {
        val section =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
            }
        when {
            permissions.error -> section.addView(appsBodyText(context, context.getString(R.string.apps_permissions_error), tokens))
            permissions.items == null -> {
                section.addView(appsBodyText(context, context.getString(R.string.apps_permissions_loading), tokens))
            }
            permissions.items.isEmpty() -> {
                section.addView(appsBodyText(context, context.getString(R.string.apps_permissions_none), tokens))
            }
            else -> {
                val vital = VitalApps.isVital(permissions.packageName)
                addPermissionSummary(section, permissions, tokens)
                addPermissionItems(section, permissions.items, vital, tokens)
                addPermissionExtras(section, permissions, tokens)
            }
        }
        return section
    }

    /** Hàng tiêu đề quyền: heading trái, nút "Cho phép tất cả" phải (justify between). */
    private fun permissionsHeading(
        app: InstalledApp,
        tokens: CoonTokens,
    ): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(
                appsHeading(context, context.getString(R.string.apps_permissions_title), tokens),
                LinearLayout.LayoutParams(0, -2, 1f),
            )
            if (!VitalApps.isVital(app.packageName)) {
                addView(grantAllButton(tokens), LinearLayout.LayoutParams(-2, 48))
            }
        }

    private fun addPermissionItems(
        section: LinearLayout,
        items: List<AppPermission>,
        vital: Boolean,
        tokens: CoonTokens,
    ) {
        items.forEachIndexed { index, permission ->
            section.addView(
                permissionRow(permission, vital, tokens),
                LinearLayout.LayoutParams(-1, -2).apply {
                    if (index > 0) topMargin = 12
                },
            )
        }
    }

    /** Dòng đếm quyền "Đã cấp X/Y · tổng Z quyền" ngay dưới heading, màu accent như thiết kế tham chiếu. */
    private fun addPermissionSummary(
        section: LinearLayout,
        permissions: PermissionsState,
        tokens: CoonTokens,
    ) {
        val items = permissions.items
        val granted = items?.count { PermissionRules.access(it) != PermissionAccess.DENIED } ?: return
        section.addView(
            appsCardText(
                context,
                context.getString(
                    R.string.apps_permissions_summary,
                    granted,
                    items.size,
                    permissions.declaredTotal ?: items.size,
                ),
                BODY_SIZE,
                inkColor = tokens.accent,
            ),
            LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 12 },
        )
    }

    private fun addPermissionExtras(
        section: LinearLayout,
        permissions: PermissionsState,
        tokens: CoonTokens,
    ) {
        if (permissions.actionError) {
            section.addView(
                appsBodyText(context, context.getString(R.string.apps_permissions_action_error), tokens),
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8 },
            )
        }
        permissions.grantedCount?.let { count ->
            val text =
                when {
                    count > 0 -> context.getString(R.string.apps_permissions_granted_all, count)
                    else -> context.getString(R.string.apps_permissions_granted_none)
                }
            section.addView(
                appsBodyText(context, text, tokens),
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8 },
            )
        }
    }

    /** Cột nhãn 2 dòng dùng chung cho các dòng điều khiển: title đậm + phụ đề nhỏ. */
    private fun labelsColumn(
        title: String,
        subtitle: String,
        subtitleInk: Int,
        tokens: CoonTokens,
    ): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(appsCardText(context, title, BODY_SIZE, inkColor = tokens.ink))
            addView(
                appsCardText(context, subtitle, BODY_SIZE, inkColor = subtitleInk),
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = 2 },
            )
        }

    /** Nút text tròn (ripple không nền) dùng chung cho grant/revoke/choose. */
    private fun textButton(
        label: String,
        ink: Int,
        tokens: CoonTokens,
        startPad: Int = 16,
        endPad: Int = 16,
        onClick: () -> Unit,
    ): TextView =
        TextView(context).apply {
            text = label
            textSize = BODY_SIZE
            typeface = resources.getFont(R.font.lexend_light)
            includeFontPadding = false
            gravity = Gravity.CENTER
            setTextColor(ink)
            setPadding(startPad, 0, endPad, 0)
            isClickable = true
            isFocusable = true
            background =
                RippleDrawable(
                    ColorStateList.valueOf(tokens.modeControl.rippleInk),
                    roundedShape(BUTTON_RADIUS, 0x00000000),
                    roundedShape(BUTTON_RADIUS, RIPPLE_MASK),
                )
            setOnClickListener { onClick() }
        }

    /** Khung dòng điều khiển: nền pill + padding chuẩn, nhãn trái + nút phải tuỳ chọn. */
    private fun controlRow(
        leading: View,
        trailing: View?,
        tokens: CoonTokens,
        trailingMarginEnd: Int = 0,
    ): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedShape(BUTTON_RADIUS, tokens.modeControl.inset)
            setPadding(16, 12, 16, 12)
            addView(leading, LinearLayout.LayoutParams(0, -2, 1f))
            if (trailing != null) {
                addView(trailing, LinearLayout.LayoutParams(-2, ACTION_ROW_HEIGHT / 2).apply { marginEnd = trailingMarginEnd })
            }
        }

    private fun permissionRow(
        permission: AppPermission,
        vital: Boolean,
        tokens: CoonTokens,
    ): LinearLayout {
        val access = PermissionRules.access(permission)
        val denied = access == PermissionAccess.DENIED
        val subtitle =
            when {
                access == PermissionAccess.GRANTED || access == PermissionAccess.APPOP -> context.getString(accessLabel(access))
                permission.appOpAllowed == true -> context.getString(R.string.apps_permission_denied)
                else ->
                    context.getString(
                        R.string.apps_permission_access_label,
                        context.getString(R.string.apps_permission_denied),
                        context.getString(R.string.apps_permission_appop_blocked),
                    )
            }
        return controlRow(
            labelsColumn(permission.name, subtitle, if (denied) tokens.dangerInk else tokens.mutedInk, tokens),
            if (vital) {
                null
            } else {
                textButton(
                    context.getString(if (denied) R.string.apps_permission_grant else R.string.apps_permission_revoke),
                    if (denied) tokens.accent else tokens.dangerInk,
                    tokens,
                ) { callbacks.onPermissionToggle(permission.name, denied) }
            },
            tokens,
        )
    }

    private fun grantAllButton(tokens: CoonTokens): TextView =
        textButton(
            context.getString(R.string.apps_permissions_grant_all),
            tokens.accent,
            tokens,
            startPad = 12,
            endPad = 4,
        ) { callbacks.onGrantMissing() }

    private fun appOpsSection(
        appOps: AppOpsState,
        batteryExempt: Boolean?,
        tokens: CoonTokens,
    ): LinearLayout {
        val section =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
            }
        if (appOps.error) {
            section.addView(appsBodyText(context, context.getString(R.string.apps_appops_error), tokens))
            return section
        }
        if (appOps.items == null) {
            section.addView(appsBodyText(context, context.getString(R.string.apps_permissions_loading), tokens))
            return section
        }
        val vital = VitalApps.isVital(appOps.packageName)
        batteryExempt?.let { exempt ->
            section.addView(
                appOpBatteryRow(exempt, vital, tokens),
                LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = SECTION_GAP
                    bottomMargin = 12
                },
            )
        }
        appOps.items.forEachIndexed { index, op ->
            section.addView(
                appOpRow(op, vital, tokens),
                LinearLayout.LayoutParams(-1, -2).apply {
                    if (batteryExempt == null && index == 0) topMargin = SECTION_GAP
                    bottomMargin = 12
                },
            )
        }
        return section
    }

    /** Dòng miễn trừ tối ưu pin: chỉ Grant/Revoke — không có modal chọn mode. */
    private fun appOpBatteryRow(
        exempt: Boolean,
        vital: Boolean,
        tokens: CoonTokens,
    ): LinearLayout =
        controlRow(
            labelsColumn(
                context.getString(R.string.apps_battery_title),
                context.getString(if (exempt) R.string.apps_battery_exempt else R.string.apps_battery_not_exempt),
                if (exempt) tokens.accent else tokens.mutedInk,
                tokens,
            ),
            if (vital) {
                null
            } else {
                textButton(
                    context.getString(if (exempt) R.string.apps_battery_revoke else R.string.apps_battery_grant),
                    if (exempt) tokens.dangerInk else tokens.accent,
                    tokens,
                ) { callbacks.onBatteryExempt(!exempt) }
            },
            tokens,
            trailingMarginEnd = 8,
        )

    /** Dòng AppOps: op code + mode hiện tại + nút mở modal chọn mode. */
    private fun appOpRow(
        op: app.coon.core.permissions.domain.AppOpEntry,
        vital: Boolean,
        tokens: CoonTokens,
    ): LinearLayout =
        controlRow(
            labelsColumn(op.name, context.getString(appOpModeLabel(op.mode)), tokens.mutedInk, tokens),
            if (vital) {
                null
            } else {
                textButton(context.getString(R.string.apps_appop_choose), tokens.accent, tokens) { callbacks.onOpEdit(op) }
            },
            tokens,
        )

    private fun accessLabel(access: PermissionAccess): Int =
        when (access) {
            PermissionAccess.GRANTED -> R.string.apps_permission_granted
            PermissionAccess.APPOP -> R.string.apps_permission_appop
            PermissionAccess.DENIED -> R.string.apps_permission_denied
        }
}

internal fun appsCardText(
    context: Context,
    value: String,
    size: Float,
    inkColor: Int,
): TextView =
    TextView(context).apply {
        text = value
        textSize = size
        typeface = context.resources.getFont(R.font.lexend_light)
        includeFontPadding = false
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        setTextColor(inkColor)
    }

internal fun appsCenteredText(
    context: Context,
    value: String,
    tokens: CoonTokens = coonTokens(context),
): TextView =
    TextView(context).apply {
        text = value
        textSize = BODY_SIZE
        typeface = context.resources.getFont(R.font.lexend_light)
        includeFontPadding = false
        gravity = Gravity.CENTER
        setTextColor(tokens.mutedInk)
    }

internal fun appsBodyText(
    context: Context,
    value: String,
    tokens: CoonTokens,
): TextView =
    TextView(context).apply {
        text = value
        textSize = BODY_SIZE
        typeface = context.resources.getFont(R.font.lexend_light)
        setLineSpacing(0f, 1.2f)
        includeFontPadding = false
        setTextColor(tokens.mutedInk)
    }

internal fun appsHeading(
    context: Context,
    value: String,
    tokens: CoonTokens,
): TextView =
    TextView(context).apply {
        text = value
        textSize = LABEL_SIZE
        typeface = context.resources.getFont(R.font.lexend_medium)
        includeFontPadding = false
        setTextColor(tokens.ink)
    }

internal fun appKindLabel(kind: AppKind): Int =
    when (kind) {
        AppKind.USER -> R.string.apps_kind_user
        AppKind.UPDATED_SYSTEM -> R.string.apps_kind_updated_system
        AppKind.SYSTEM -> R.string.apps_kind_system
    }
