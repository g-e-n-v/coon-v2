package app.coon.feature.apps.domain

enum class AppKind {
    USER,
    UPDATED_SYSTEM,
    SYSTEM,
}

data class InstalledApp(
    val packageName: String,
    val label: String,
    val versionName: String?,
    val versionCode: Long,
    val kind: AppKind,
    val enabled: Boolean,
    val launchable: Boolean = false,
)

enum class AppAction {
    FORCE_STOP,
    DISABLE,
    ENABLE,
    REMOVE_UPDATES,
    UNINSTALL,
    CLEAR_DATA,
    CLEAR_CACHE,
}

enum class AppOperationPhase { CONFIRM, RUNNING, DONE, ERROR }

data class AppOperation(
    val packageName: String,
    val label: String,
    val action: AppAction,
    val phase: AppOperationPhase,
)

/** Thông tin phụ của app đọc chậm trên executor: chữ ký (Platform/Custom, SHA-256) + miễn trừ pin. */
data class AppDetailMeta(
    val signature: Pair<String, String>?,
    val batteryExempt: Boolean,
)

object AppRules {
    const val FLAG_SYSTEM = 0x1
    const val FLAG_UPDATED_SYSTEM_APP = 0x80

    fun kind(flags: Int): AppKind =
        when {
            flags and FLAG_SYSTEM == 0 -> AppKind.USER
            flags and FLAG_UPDATED_SYSTEM_APP != 0 -> AppKind.UPDATED_SYSTEM
            else -> AppKind.SYSTEM
        }

    fun sorted(apps: List<InstalledApp>): List<InstalledApp> =
        apps.sortedWith(compareBy({ it.kind.ordinal }, { it.label.lowercase() }, { it.packageName }))
}
