package app.coon.feature.hub.ui

data class HubViewState(
    val cards: List<HubCardModel> = emptyList(),
    val tags: List<HubTagModel> = emptyList(),
    val query: String = "",
    val selectedTag: String? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val operation: HubOperationView? = null,
)

data class HubTagModel(
    val name: String,
    val count: Int,
)

enum class HubCardAction { INSTALL, UPDATE, UNINSTALL, REMOVE_UPDATES, BLOCKED }

data class HubCardModel(
    val packageName: String,
    val name: String,
    val summary: String,
    val tags: List<String> = emptyList(),
    val iconUrl: String = "",
    val dateText: String? = null,
    val versionText: String? = null,
    val sizeText: String? = null,
    val action: HubCardAction = HubCardAction.INSTALL,
    val secondaryAction: HubCardAction? = null,
)

enum class HubOperationPhase { CONFIRM, DOWNLOAD, VERIFY, INSTALL, UNINSTALL, DONE, ERROR, REBOOT_CONFIRM }

data class HubOperationView(
    val packageName: String,
    val name: String,
    val action: HubCardAction,
    val phase: HubOperationPhase,
    val iconUrl: String = "",
    val downloadedBytes: Long = 0,
    val totalBytes: Long? = null,
    val bytesPerSecond: Long? = null,
    val canCancel: Boolean = false,
    val warnings: List<String> = emptyList(),
    val message: String? = null,
)

class HubCallbacks(
    val onQuery: (String) -> Unit,
    val onTag: (String?) -> Unit,
    val onReset: () -> Unit,
    val onRetry: () -> Unit,
    val onCardAction: (String) -> Unit,
    val onConfirm: () -> Unit,
    val onCancel: () -> Unit,
    val onDismiss: () -> Unit,
    val onReboot: () -> Unit,
    val onRemoveUpdates: (String) -> Unit = {},
)
