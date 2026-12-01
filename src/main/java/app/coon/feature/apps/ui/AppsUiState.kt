package app.coon.feature.apps.ui

import app.coon.R
import app.coon.core.permissions.domain.AppOpEntry
import app.coon.core.permissions.domain.AppPermission
import app.coon.feature.apps.domain.ApkInstallView
import app.coon.feature.apps.domain.AppOpRules
import app.coon.feature.apps.domain.AppOperation
import app.coon.feature.apps.domain.InstalledApp

sealed interface AppsUiState {
    data object Loading : AppsUiState

    data class Content(
        val apps: List<InstalledApp>,
        val selected: String? = null,
        val operation: AppOperation? = null,
        val permissions: PermissionsState? = null,
        val appOps: AppOpsState? = null,
        val signature: Pair<String, String>? = null,
        val batteryExempt: Boolean? = null,
        val apk: ApkInstallView? = null,
    ) : AppsUiState

    data object Error : AppsUiState
}

/** Trang quyền của một app: items null khi đang đọc; error/thiếu quyền báo qua cờ. */
data class PermissionsState(
    val packageName: String,
    val items: List<AppPermission>? = null,
    val declaredTotal: Int? = null,
    val error: Boolean = false,
    val actionError: Boolean = false,
    val grantedCount: Int? = null,
)

/** Trạng thái AppOps của một app: items null khi đang đọc; selectedOp khác null khi mở modal chọn mode. */
data class AppOpsState(
    val packageName: String,
    val items: List<AppOpEntry>? = null,
    val error: Boolean = false,
    val selectedOp: AppOpEntry? = null,
)

sealed interface AppsEvent {
    data class OpenApp(
        val packageName: String,
    ) : AppsEvent
}

/** Nhãn mode AppOps dùng chung cho hàng AppOps trong pane chi tiết và modal chọn mode. */
internal fun appOpModeLabel(mode: Int): Int =
    when (mode) {
        AppOpRules.MODE_ALLOWED -> R.string.apps_appop_allowed
        AppOpRules.MODE_IGNORED -> R.string.apps_appop_ignored
        AppOpRules.MODE_ERRORED -> R.string.apps_appop_errored
        AppOpRules.MODE_FOREGROUND -> R.string.apps_appop_foreground
        else -> R.string.apps_appop_default
    }
