@file:Suppress("MagicNumber", "TooManyFunctions")

package app.coon.feature.apps.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import app.coon.R
import app.coon.core.designsystem.coonTokens
import app.coon.core.designsystem.observeTheme
import app.coon.core.permissions.domain.AppPermission
import app.coon.core.permissions.domain.PermissionRules
import app.coon.core.ui.CoonModalView
import app.coon.core.ui.RIPPLE_MASK
import app.coon.core.ui.roundedShape
import app.coon.feature.apps.domain.ApkInstallView
import app.coon.feature.apps.domain.ApkPhase
import app.coon.feature.apps.domain.AppAction
import app.coon.feature.apps.domain.AppOperation
import app.coon.feature.apps.domain.AppOperationPhase

private const val MODAL_ACTION_ROW = 64
private const val APK_PERMISSION_PREVIEW = 6

class AppsModalCallbacks(
    val onConfirm: () -> Unit,
    val onClose: () -> Unit,
    val onApkInstall: () -> Unit,
    val onAppOpMode: (opCode: Int, mode: Int) -> Unit,
)

internal class AppsModalView(
    context: Context,
    private val callbacks: AppsModalCallbacks,
) : CoonModalView(context) {
    fun renderOperation(operation: AppOperation) {
        clearContent()
        title.text = context.getString(confirmTitle(operation.action), operation.label)
        accessibilityPaneTitle = title.text.toString()
        subtitle.visibility = View.GONE
        when (operation.phase) {
            AppOperationPhase.CONFIRM -> {
                addBody(context.getString(confirmBody(operation.action), operation.label))
                addFooterButton(context.getString(R.string.apps_cancel), accent = false, danger = false) {
                    close()
                    callbacks.onClose()
                }
                addFooterButton(context.getString(R.string.apps_confirm_accept), accent = true, danger = false) {
                    callbacks.onConfirm()
                }
            }
            AppOperationPhase.RUNNING -> {
                addBody(context.getString(R.string.apps_running))
                addFooterButton(context.getString(R.string.apps_close), accent = false, danger = false) {
                    close()
                    callbacks.onClose()
                }
            }
            AppOperationPhase.DONE -> {
                addBody(context.getString(doneLabel(operation.action), operation.label))
                addFooterButton(context.getString(R.string.apps_close), accent = false, danger = false) {
                    close()
                    callbacks.onClose()
                }
            }
            AppOperationPhase.ERROR -> {
                addBody(context.getString(R.string.apps_failed))
                addFooterButton(context.getString(R.string.apps_close), accent = false, danger = false) {
                    close()
                    callbacks.onClose()
                }
            }
        }
    }

    /** Modal cài APK từ file manager: thông tin tệp → Cài đặt/Hủy → kết quả. */
    fun renderApk(state: ApkInstallView) {
        clearContent()
        val info = state.info
        title.text =
            when {
                info != null && state.phase == ApkPhase.READY -> info.label
                state.phase == ApkPhase.DONE -> info?.label ?: context.getString(R.string.apps_apk_title)
                else -> context.getString(R.string.apps_apk_title)
            }
        accessibilityPaneTitle = title.text.toString()
        subtitle.text = info?.packageName ?: ""
        subtitle.visibility = if (info == null) View.GONE else View.VISIBLE
        when (state.phase) {
            ApkPhase.READING -> addBody(context.getString(R.string.apps_apk_reading))
            ApkPhase.INSTALLING -> addBody(context.getString(R.string.apps_apk_installing))
            ApkPhase.READY -> renderApkReady(info)
            ApkPhase.DONE -> renderApkDone(info, state.permissionWarnings)
            ApkPhase.ERROR -> addBody(context.getString(resolveMessage(state.message ?: "")))
        }
        renderApkFooter(state.phase)
    }

    private fun renderApkReady(info: app.coon.feature.apps.domain.ApkInfo?) {
        if (info == null) {
            addBody(context.getString(R.string.apps_apk_reading))
            return
        }
        addBody(context.getString(R.string.apps_version_label, info.versionName ?: info.versionCode.toString()))
        addBody(context.getString(R.string.apps_apk_signer, info.signer))
        addBody(context.getString(R.string.apps_apk_fingerprint, info.signerFingerprint))
        addBody(apkPermissionsSummary(info.permissions))
        addBody(context.getString(if (info.freshInstall) R.string.apps_apk_fresh else R.string.apps_apk_update, info.label))
    }

    private fun renderApkDone(
        info: app.coon.feature.apps.domain.ApkInfo?,
        warnings: List<String>,
    ) {
        if (warnings.isEmpty()) {
            addBody(context.getString(R.string.apps_apk_done, info?.label ?: ""))
        } else {
            addBody(context.getString(R.string.apps_apk_done_with_warnings, info?.label ?: ""))
            warnings.forEach { warning -> addBody(warning) }
        }
    }

    private fun renderApkFooter(phase: ApkPhase) {
        when (phase) {
            ApkPhase.READING ->
                renderApkCancelFooter()
            ApkPhase.READY ->
                renderApkReadyFooter()
            ApkPhase.DONE, ApkPhase.ERROR -> renderApkCloseFooter()
            ApkPhase.INSTALLING -> Unit
        }
    }

    private fun renderApkCancelFooter() {
        addFooterButton(context.getString(R.string.apps_apk_cancel), accent = false, danger = false) {
            close()
            callbacks.onClose()
        }
    }

    private fun renderApkCloseFooter() {
        addFooterButton(context.getString(R.string.apps_close), accent = false, danger = false) {
            close()
            callbacks.onClose()
        }
    }

    private fun renderApkReadyFooter() {
        addFooterButton(context.getString(R.string.apps_apk_cancel), accent = false, danger = false) {
            close()
            callbacks.onClose()
        }
        addFooterButton(context.getString(R.string.apps_apk_install), accent = true, danger = false) {
            callbacks.onApkInstall()
        }
    }

    private fun resolveMessage(key: String): Int =
        when (key) {
            APK_READ_ERROR -> R.string.apps_apk_read_error
            else -> R.string.apps_apk_install_error
        }

    private fun apkPermissionsSummary(permissions: List<AppPermission>): String {
        if (permissions.isEmpty()) return context.getString(R.string.apps_apk_permissions_none)
        val names = permissions.map { PermissionRules.shortName(it.name) }
        val shown = names.take(APK_PERMISSION_PREVIEW)
        val rest = names.size - shown.size
        val listing = shown.joinToString(", ") + if (rest > 0) " ${context.getString(R.string.apps_apk_permissions_more, rest)}" else ""
        return context.getString(R.string.apps_apk_permissions, listing)
    }

    /** Modal chọn chế độ AppOps: 5 mode theo Stagelight. */
    fun renderAppOpModes(op: app.coon.core.permissions.domain.AppOpEntry) {
        clearContent()
        title.text = op.name
        accessibilityPaneTitle = op.name
        subtitle.text =
            context.getString(R.string.apps_appop_current_mode, context.getString(appOpModeLabel(op.mode)))
        subtitle.visibility = View.VISIBLE
        app.coon.feature.apps.domain.AppOpRules.SELECTABLE_MODES.forEach { mode ->
            addOption(
                context.getString(appOpModeLabel(mode)),
                selected = mode == op.mode,
                onClick = {
                    close()
                    callbacks.onAppOpMode(op.code, mode)
                },
            )
        }
        addFooterButton(context.getString(R.string.apps_cancel), accent = false, danger = false) {
            close()
            callbacks.onClose()
        }
    }

    private fun addOption(
        label: String,
        selected: Boolean,
        onClick: () -> Unit,
    ) {
        val tokens = coonTokens(context)
        val option =
            TextView(context).apply {
                text = label
                textSize = BODY_SIZE
                typeface = resources.getFont(if (selected) R.font.lexend_medium else R.font.lexend_light)
                includeFontPadding = false
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                setPadding(12, 0, 12, 0)
                minHeight = MODAL_ACTION_ROW
                isClickable = true
                isFocusable = true
                setTextColor(if (selected) tokens.accent else tokens.ink)
                background =
                    RippleDrawable(
                        ColorStateList.valueOf(tokens.modeControl.rippleInk),
                        roundedShape(24f, 0x00000000),
                        roundedShape(24f, RIPPLE_MASK),
                    )
                setOnClickListener { onClick() }
            }
        option.observeTheme { option.setTextColor(if (selected) it.accent else it.ink) }
        content.addView(option, LinearLayout.LayoutParams(-1, MODAL_ACTION_ROW))
    }

    private fun addBody(value: String) {
        val body =
            TextView(context).apply {
                text = value
                textSize = BODY_SIZE
                typeface = resources.getFont(R.font.lexend_light)
                setLineSpacing(0f, 1.3f)
                includeFontPadding = false
            }
        body.observeTheme { body.setTextColor(it.mutedInk) }
        content.addView(body, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 12 })
    }

    private fun clearContent() {
        content.removeAllViews()
        clearFooterButtons()
    }

    private fun confirmTitle(action: AppAction): Int =
        when (action) {
            AppAction.FORCE_STOP -> R.string.apps_force_stop_title
            AppAction.DISABLE -> R.string.apps_disable_title
            AppAction.ENABLE -> R.string.apps_enable_title
            AppAction.REMOVE_UPDATES -> R.string.apps_remove_updates_title
            AppAction.UNINSTALL -> R.string.apps_uninstall_title
            AppAction.CLEAR_DATA -> R.string.apps_clear_data_title
            AppAction.CLEAR_CACHE -> R.string.apps_clear_cache_title
        }

    private fun confirmBody(action: AppAction): Int =
        when (action) {
            AppAction.FORCE_STOP -> R.string.apps_force_stop_body
            AppAction.DISABLE -> R.string.apps_disable_body
            AppAction.ENABLE -> R.string.apps_enable_body
            AppAction.REMOVE_UPDATES -> R.string.apps_remove_updates_body
            AppAction.UNINSTALL -> R.string.apps_uninstall_body
            AppAction.CLEAR_DATA -> R.string.apps_clear_data_body
            AppAction.CLEAR_CACHE -> R.string.apps_clear_cache_body
        }

    private fun doneLabel(action: AppAction): Int =
        when (action) {
            AppAction.FORCE_STOP -> R.string.apps_done_force_stop
            AppAction.DISABLE -> R.string.apps_done_disable
            AppAction.ENABLE -> R.string.apps_done_enable
            AppAction.REMOVE_UPDATES -> R.string.apps_done_remove_updates
            AppAction.UNINSTALL -> R.string.apps_done_uninstall
            AppAction.CLEAR_DATA -> R.string.apps_done_clear_data
            AppAction.CLEAR_CACHE -> R.string.apps_done_clear_cache
        }
}
