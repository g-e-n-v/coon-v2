package app.coon.feature.apps.domain

import app.coon.core.permissions.domain.AppPermission

enum class ApkPhase {
    READING,
    READY,
    INSTALLING,
    DONE,
    ERROR,
}

/** Thông tin đọc được từ tệp APK trước khi cài: tên, package, phiên bản, signer, quyền khai báo. */
data class ApkInfo(
    val label: String,
    val packageName: String,
    val versionName: String?,
    val versionCode: Long,
    val signer: String,
    val signerFingerprint: String,
    val permissions: List<AppPermission>,
    val freshInstall: Boolean,
)

data class ApkInstallView(
    val phase: ApkPhase,
    val info: ApkInfo? = null,
    val message: String? = null,
    val permissionWarnings: List<String> = emptyList(),
)

data class ApkInstallOutcome(
    val packageName: String,
    val permissionWarnings: List<String>,
)
