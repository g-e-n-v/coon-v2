package app.coon.feature.apps.ui

import app.coon.core.permissions.domain.AppOpEntry
import app.coon.core.ui.EventQueue
import app.coon.core.ui.StateHolderCore
import app.coon.feature.apps.data.ApkInstaller
import app.coon.feature.apps.data.AppsRepository
import app.coon.feature.apps.domain.ApkPhase
import app.coon.feature.apps.domain.AppAction
import app.coon.feature.apps.domain.AppOperation
import app.coon.feature.apps.domain.AppOperationPhase
import app.coon.feature.apps.domain.InstalledApp
import app.coon.feature.apps.domain.VitalApps

@Suppress("TooManyFunctions") // Facade duy nhất của UI: dẫn intent sang flow module, composer ghép slice vào AppsUiState.
class AppsStateHolder(
    private val repository: AppsRepository,
    apkInstaller: ApkInstaller,
) : StateHolderCore<AppsUiState>(defaultState = { AppsUiState.Loading }),
    AppsFlowHost {
    override val flowActive: Boolean get() = isActive

    override fun flowContent(): AppsUiState.Content? = state as? AppsUiState.Content

    override fun flowGeneration(): Int = generation

    override fun flowCurrent(lifecycle: Int): Boolean = isCurrent(lifecycle)

    override fun flowPublish(content: AppsUiState.Content) = publish(content)

    private val queue = EventQueue<AppsEvent>(canObserve = { !destroyed }, canEmit = { isActive })
    private val apkFlow =
        AppsApkFlow(apkInstaller, this, onInstalled = { load(generation) })
    private val accessFlow = AppsAccessFlow(repository, this)
    private val listGuard = FlowGuard(::isCurrent)
    private val operationGuard = FlowGuard(::isCurrent)
    private var pendingApkUri: String? = null

    override fun register(token: Int) {
        load(generation)
    }

    override fun onStop() {
        listGuard.cancel()
        operationGuard.cancel()
        accessFlow.stop()
        apkFlow.stop()
        repository.cancelForegroundWork()
        queue.detach()
    }

    override fun onDestroy() {
        pendingApkUri = null
        queue.clear()
    }

    fun observeEvents(listener: () -> Unit) = queue.observeEvents(listener)

    fun nextEvent(): AppsEvent? = queue.next()

    fun acknowledgeEvent() = queue.acknowledge()

    fun drainEvents(onEvent: (AppsEvent) -> Unit) = queue.drain(onEvent)

    fun refresh() {
        if (isActive) load(generation)
    }

    fun select(packageName: String?) {
        val content = state as? AppsUiState.Content ?: return
        if (!isActive) return
        if (content.selected == packageName && content.permissions == null) return
        publish(
            content.copy(
                selected = packageName,
                permissions = packageName?.let { PermissionsState(it) },
                appOps = packageName?.let { AppOpsState(it) },
                signature = null,
                batteryExempt = null,
            ),
        )
        if (packageName != null) accessFlow.load(packageName)
    }

    fun openApp(packageName: String) {
        val app = selectedApp(packageName) ?: return
        if (!isActive || !app.launchable || VitalApps.isVital(packageName)) return
        queue.enqueue(AppsEvent.OpenApp(packageName))
    }

    fun requestAction(
        action: AppAction,
        packageName: String,
    ) {
        val app = selectedApp(packageName) ?: return
        if (!isActive) return
        val content = state as? AppsUiState.Content ?: return
        if (content.operation != null) return
        if (!VitalApps.canModify(packageName)) return
        publish(content.copy(operation = AppOperation(packageName, app.label, action, AppOperationPhase.CONFIRM)))
    }

    fun confirmOperation() {
        val content = state as? AppsUiState.Content ?: return
        val operation = content.operation ?: return
        if (!isActive || operation.phase != AppOperationPhase.CONFIRM) return
        val lifecycle = generation
        publish(content.copy(operation = operation.copy(phase = AppOperationPhase.RUNNING)))
        operationGuard.track(
            repository.runOperation(operation.packageName, operation.action) { result ->
                if (!operationGuard.live(lifecycle)) return@runOperation
                operationGuard.release()
                val current = state as? AppsUiState.Content ?: return@runOperation
                result.fold(
                    onSuccess = {
                        publish(current.copy(operation = current.operation?.copy(phase = AppOperationPhase.DONE)))
                        load(lifecycle)
                    },
                    onFailure = {
                        publish(current.copy(operation = current.operation?.copy(phase = AppOperationPhase.ERROR)))
                    },
                )
            },
        )
    }

    fun dismissOperation() {
        if (!isActive) return
        val content = state as? AppsUiState.Content ?: return
        if (content.operation == null) return
        operationGuard.cancel()
        publish(content.copy(operation = null))
    }

    /** Modal đóng (scrim/back/nút Đóng): đóng từng lớp modal; hủy thao tác đang chạy, giữ INSTALLING. */
    fun onModalClose() {
        if (!isActive) return
        val content = state as? AppsUiState.Content ?: return
        when {
            content.appOps?.selectedOp != null -> accessFlow.dismissOpModeSelector()
            content.apk != null -> apkFlow.close()
            content.operation != null -> dismissOperation()
            else -> select(null)
        }
    }

    /** Nhận tệp APK từ intent VIEW của file manager: đọc, parse, hiện thông tin trước khi cài. */
    fun openApk(uri: String) {
        if (destroyed) return
        val content = state as? AppsUiState.Content
        if (content == null || !isActive) {
            pendingApkUri = uri
            return
        }
        if (content.apk != null && content.apk.phase in BUSY_APK_PHASES) return
        apkFlow.startPrepare(uri)
    }

    fun setPermissionAccess(
        permission: String,
        grant: Boolean,
    ) = accessFlow.setPermissionAccess(permission, grant)

    fun grantMissingPermissions() = accessFlow.grantMissingPermissions()

    fun confirmApkInstall() = apkFlow.confirmInstall()

    fun openOpModeSelector(op: AppOpEntry) = accessFlow.openOpModeSelector(op)

    fun setAppOpMode(
        opCode: Int,
        mode: Int,
    ) = accessFlow.setAppOpMode(opCode, mode)

    fun setBatteryExempt(exempt: Boolean) = accessFlow.setBatteryExempt(exempt)

    private fun load(lifecycle: Int) {
        val revision = listGuard.restart()
        if (state !is AppsUiState.Content) publish(AppsUiState.Loading)
        listGuard.track(
            repository.loadApps { result ->
                if (!listGuard.live(lifecycle, revision)) return@loadApps
                listGuard.release()
                result.fold(
                    onSuccess = { apps ->
                        val content = state as? AppsUiState.Content
                        val selected = content?.selected?.let { name -> apps.firstOrNull { it.packageName == name }?.packageName }
                        publish(
                            AppsUiState.Content(
                                apps = apps,
                                selected = selected,
                                operation = content?.operation,
                                permissions = if (selected != null) content.permissions else null,
                                appOps = if (selected != null) content.appOps else null,
                                signature = if (selected != null) content.signature else null,
                                batteryExempt = if (selected != null) content.batteryExempt else null,
                                apk = content?.apk,
                            ),
                        )
                        pendingApkUri?.let { uri ->
                            pendingApkUri = null
                            openApk(uri)
                        }
                    },
                    onFailure = { publish(AppsUiState.Error) },
                )
            },
        )
    }

    private fun selectedApp(packageName: String): InstalledApp? =
        (state as? AppsUiState.Content)?.apps?.firstOrNull { it.packageName == packageName }

    private companion object {
        val BUSY_APK_PHASES = listOf(ApkPhase.READING, ApkPhase.INSTALLING)
    }
}
