package app.coon.feature.hub.ui

import app.coon.core.data.ForegroundWork
import app.coon.feature.hub.data.HubRepository
import app.coon.feature.hub.domain.HubEntry
import app.coon.feature.hub.domain.HubOperation
import app.coon.feature.hub.domain.HubStage
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val HUB_MEGABYTE = 1048576.0
private val HUB_DIACRITICS = Regex("\\p{M}+")
private val HUB_DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val HUB_LOCALE = Locale.forLanguageTag("vi-VN")

@Suppress("TooManyFunctions")
class HubStateHolder(
    private val repository: HubRepository,
    private val text: (String) -> String = { it },
    private val clock: () -> Long = System::currentTimeMillis,
) {
    var state = HubViewState()
        private set
    private var listener: ((HubViewState) -> Unit)? = null
    private var entries = emptyList<HubEntry>()
    private var active = false
    private var destroyed = false
    private var generation = 0
    private var refreshGeneration = 0
    private var refreshTask: ForegroundWork? = null
    private var operationTask: ForegroundWork? = null
    private var requestedPackage: String? = null
    private var pending: HubEntry? = null
    private var pendingAction = HubCardAction.INSTALL
    private var rebootToken: String? = null
    private var lastBytes = 0L
    private var lastTime = 0L
    private var cardCache: Map<String, HubCardModel> = emptyMap()
    private var tagCache: List<HubTagModel> = emptyList()

    fun observe(listener: ((HubViewState) -> Unit)?) {
        this.listener = listener
        listener?.invoke(state)
    }

    fun start() {
        if (active || destroyed) return
        active = true
        if (entries.isEmpty()) {
            refresh()
        } else {
            emit(state)
        }
    }

    fun stop() {
        if (!active) return
        active = false
        refreshGeneration++
        refreshTask?.cancel()
        refreshTask = null
        val task = operationTask.takeUnless { state.operation?.phase == HubOperationPhase.INSTALL }
        task?.cancel()
        if (task != null && task.canCancel) {
            generation++
            operationTask = null
            pending = null
            emit(state.copy(operation = null))
        } else if (task == null && state.operation?.canCancel == true) {
            cancel()
        }
        repository.cancelForegroundWork()
    }

    fun destroy() {
        stop()
        destroyed = true
        generation++
        listener = null
    }

    fun refresh() {
        if (!active || destroyed) return
        refreshTask?.cancel()
        val token = ++refreshGeneration
        emit(state.copy(loading = entries.isEmpty(), error = null))
        refreshTask =
            repository.refresh { result ->
                if (!active || destroyed || token != refreshGeneration) return@refresh
                result.fold(
                    onSuccess = { snapshot ->
                        entries = snapshot.entries
                        rebuildCaches()
                        val operation =
                            state.operation?.let { current ->
                                current.copy(iconUrl = cardCache[current.packageName]?.iconUrl.orEmpty())
                            }
                        emit(state.copy(loading = false, error = null, operation = operation))
                        filter()
                    },
                    onFailure = { emit(state.copy(loading = false, error = text("catalog_error"))) },
                )
            }
    }

    fun openPackage(packageName: String) {
        requestedPackage = packageName
        emit(state.copy(query = packageName, selectedTag = null))
        filter()
    }

    fun query(value: String) {
        emit(state.copy(query = value))
        filter()
    }

    fun tag(value: String?) {
        emit(state.copy(selectedTag = value))
        filter()
    }

    fun reset() {
        requestedPackage = null
        emit(state.copy(query = "", selectedTag = null))
        filter()
    }

    fun action(packageName: String) = beginAction(packageName, false)

    fun removeUpdates(packageName: String) = beginAction(packageName, true)

    private fun beginAction(
        packageName: String,
        rollback: Boolean,
    ) {
        if (state.operation != null) return
        val entry = entries.firstOrNull { it.app.packageName == packageName } ?: return
        if (rollback && (entry.installed?.updatedSystem != true || !entry.canUninstall)) return
        val action = if (rollback) HubCardAction.REMOVE_UPDATES else cardAction(entry)
        if (action == HubCardAction.BLOCKED) return
        pending = entry
        operationTask = null
        pendingAction = action
        rebootToken = null
        val warnings = if (action == HubCardAction.INSTALL || action == HubCardAction.UPDATE) entry.missingDependencies else emptyList()
        val confirm = warnings.isNotEmpty() || action == HubCardAction.UNINSTALL || action == HubCardAction.REMOVE_UPDATES
        emit(
            state.copy(
                operation =
                    operationView(entry, if (confirm) HubOperationPhase.CONFIRM else HubOperationPhase.DOWNLOAD).copy(
                        warnings = warnings.map { "${text("missing_dependency")}: $it" },
                        canCancel = true,
                    ),
            ),
        )
        if (!confirm) confirm()
    }

    fun confirm() {
        val entry = pending ?: return
        if (operationTask != null) return
        val current = state.operation ?: return
        if (current.phase != HubOperationPhase.CONFIRM && current.phase != HubOperationPhase.DOWNLOAD) return
        val token = ++generation
        lastBytes = 0
        lastTime = clock()
        val removing = pendingAction == HubCardAction.UNINSTALL || pendingAction == HubCardAction.REMOVE_UPDATES
        emit(
            state.copy(
                operation =
                    current.copy(
                        phase = if (removing) HubOperationPhase.UNINSTALL else HubOperationPhase.DOWNLOAD,
                        canCancel = !removing,
                    ),
            ),
        )
        val callback: (Result<HubOperation>) -> Unit = { result ->
            if (!destroyed && token == generation) {
                result.fold(onSuccess = ::progress, onFailure = {
                    emit(
                        state.copy(
                            operation =
                                state.operation?.copy(
                                    phase = HubOperationPhase.ERROR,
                                    canCancel = false,
                                    message = text("operation_error"),
                                ),
                        ),
                    )
                    if (active) refresh()
                })
            }
        }
        operationTask =
            if (removing) repository.uninstall(entry.app.packageName, callback) else repository.install(entry.app.packageName, callback)
    }

    fun cancel() {
        if (state.operation?.canCancel != true) return
        val task = operationTask
        task?.cancel()
        if (task?.canCancel == false) return
        generation++
        operationTask = null
        pending = null
        emit(state.copy(operation = null))
    }

    fun dismiss() {
        val phase = state.operation?.phase ?: return
        if (phase == HubOperationPhase.DONE && rebootToken != null) {
            emit(state.copy(operation = state.operation?.copy(phase = HubOperationPhase.REBOOT_CONFIRM)))
        } else if (phase == HubOperationPhase.DONE || phase == HubOperationPhase.ERROR || phase == HubOperationPhase.REBOOT_CONFIRM) {
            pending = null
            rebootToken = null
            emit(state.copy(operation = null))
        } else {
            cancel()
        }
    }

    fun reboot() {
        val token = rebootToken ?: return
        if (state.operation?.phase != HubOperationPhase.REBOOT_CONFIRM) return
        rebootToken = null
        repository.confirmReboot(token) { result ->
            if (!destroyed) {
                result.fold(
                    onSuccess = { emit(state.copy(operation = null)) },
                    onFailure = {
                        emit(
                            state.copy(operation = state.operation?.copy(phase = HubOperationPhase.ERROR, message = text("reboot_error"))),
                        )
                    },
                )
            }
        }
    }

    private fun progress(operation: HubOperation) {
        val current = state.operation ?: return
        val now = clock()
        val speed =
            if (now >
                lastTime
            ) {
                ((operation.bytes - lastBytes).coerceAtLeast(0) * 1000 / (now - lastTime))
            } else {
                current.bytesPerSecond
            }
        lastTime = now
        lastBytes = operation.bytes
        rebootToken = operation.rebootToken
        val phase =
            when (operation.stage) {
                HubStage.DOWNLOADING -> HubOperationPhase.DOWNLOAD
                HubStage.VERIFYING -> HubOperationPhase.VERIFY
                HubStage.INSTALLING -> HubOperationPhase.INSTALL
                HubStage.UNINSTALLING -> HubOperationPhase.UNINSTALL
                HubStage.COMPLETE -> HubOperationPhase.DONE
            }
        emit(
            state.copy(
                operation =
                    current.copy(
                        phase = phase,
                        downloadedBytes = operation.bytes,
                        totalBytes = operation.total.takeIf { it > 0 },
                        bytesPerSecond = speed,
                        canCancel = operation.cancellable,
                        message =
                            when {
                                operation.hookErrors.isNotEmpty() -> text("hook_error")
                                operation.permissionErrors.isNotEmpty() -> text("permission_error")
                                else -> null
                            },
                    ),
            ),
        )
        if (phase == HubOperationPhase.DONE && active) refresh()
    }

    private fun rebuildCaches() {
        cardCache = entries.associate { it.app.packageName to card(it) }
        tagCache =
            entries
                .flatMap { it.app.tags }
                .distinct()
                .map { tag -> HubTagModel(tag, entries.count { tag in it.app.tags }) }
    }

    private fun filter() {
        val query = normalized(state.query.trim())
        val exact = requestedPackage != null && state.query == requestedPackage
        val filtered =
            entries.filter { entry ->
                (state.selectedTag == null || state.selectedTag in entry.app.tags) &&
                    if (exact) {
                        entry.app.packageName == requestedPackage
                    } else {
                        normalized(
                            listOf(
                                entry.app.name,
                                entry.app.packageName,
                                entry.app.summary,
                                entry.app.tags.joinToString(" "),
                            ).joinToString(" "),
                        ).contains(query)
                    }
            }
        emit(
            state.copy(
                cards = filtered.map { cardCache.getValue(it.app.packageName) },
                tags = listOf(HubTagModel(text("all"), entries.size)) + tagCache,
            ),
        )
    }

    private fun card(entry: HubEntry): HubCardModel {
        val release = entry.app.latest
        val artifact = release?.artifact
        return HubCardModel(
            packageName = entry.app.packageName,
            name = entry.app.name,
            summary = entry.app.summary,
            tags = entry.app.tags,
            iconUrl = entry.app.icon.orEmpty(),
            dateText = release?.releaseAt?.let { LocalDate.parse(it).format(HUB_DATE_FORMAT) },
            versionText = artifact?.let { "v${it.versionCode}${if (release?.status == "beta") " · beta" else ""}" },
            sizeText = artifact?.let { String.format(HUB_LOCALE, "%.1f MB", it.size / HUB_MEGABYTE) },
            action = cardAction(entry),
            secondaryAction =
                if (entry.canInstall && entry.canUninstall && entry.installed?.updatedSystem == true) {
                    HubCardAction.REMOVE_UPDATES
                } else {
                    null
                },
        )
    }

    private fun cardAction(entry: HubEntry): HubCardAction =
        when {
            entry.canInstall -> if (entry.installed == null) HubCardAction.INSTALL else HubCardAction.UPDATE
            entry.canUninstall -> if (entry.installed?.system == true) HubCardAction.REMOVE_UPDATES else HubCardAction.UNINSTALL
            else -> HubCardAction.BLOCKED
        }

    private fun operationView(
        entry: HubEntry,
        phase: HubOperationPhase,
    ) = HubOperationView(
        entry.app.packageName,
        entry.app.name,
        pendingAction,
        phase,
        iconUrl = entry.app.icon.orEmpty(),
        totalBytes =
            entry.app.latest
                ?.artifact
                ?.size,
    )

    private fun emit(value: HubViewState) {
        state = value
        if (active && !destroyed) listener?.invoke(value)
    }

    private fun normalized(value: String): String =
        Normalizer
            .normalize(value, Normalizer.Form.NFD)
            .replace(HUB_DIACRITICS, "")
            .replace('đ', 'd')
            .replace('Đ', 'D')
            .lowercase(Locale.ROOT)
}
