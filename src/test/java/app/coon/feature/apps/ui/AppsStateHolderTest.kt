package app.coon.feature.apps.ui

import app.coon.core.data.ForegroundWork
import app.coon.core.permissions.domain.AppOpEntry
import app.coon.core.permissions.domain.AppPermission
import app.coon.core.permissions.domain.AppPermissionPage
import app.coon.feature.apps.data.ApkInstaller
import app.coon.feature.apps.data.AppsRepository
import app.coon.feature.apps.domain.ApkInfo
import app.coon.feature.apps.domain.ApkInstallOutcome
import app.coon.feature.apps.domain.ApkPhase
import app.coon.feature.apps.domain.AppAction
import app.coon.feature.apps.domain.AppDetailMeta
import app.coon.feature.apps.domain.AppKind
import app.coon.feature.apps.domain.AppOpRules
import app.coon.feature.apps.domain.AppOperationPhase
import app.coon.feature.apps.domain.InstalledApp
import app.coon.feature.apps.domain.VitalApps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppsStateHolderTest {
    private class FakeAppsRepository : AppsRepository {
        var apps: List<InstalledApp> = listOf(app("com.one", "One"), app("com.two", "Two", AppKind.SYSTEM))
        var error: Exception? = null
        val loads = mutableListOf<() -> Unit>()
        val cancellations = mutableListOf<ForegroundWork>()
        val operations = mutableListOf<Pair<String, AppAction>>()
        val operationResults = mutableListOf<Result<Unit>>()
        var permissions: List<AppPermission> =
            listOf(
                AppPermission("android.permission.CAMERA", true, false, "CAMERA", false),
                AppPermission("android.permission.ACCESS_FINE_LOCATION", true, true, "FINE_LOCATION", true),
            )
        var declaredCount: Int = 40
        var permissionError: Exception? = null
        val permissionLoads = mutableListOf<() -> Unit>()
        val accessWrites = mutableListOf<Triple<String, String, Boolean>>()
        var setAccessError: Exception? = null
        val grantAllRuns = mutableListOf<() -> Unit>()
        var inline = false

        fun flush() {
            val tasks = loads.toList()
            loads.clear()
            tasks.forEach { it() }
        }

        fun flushOperations() {
            val results = operationResults.toList()
            operationResults.clear()
            results.forEach { result ->
                val callback = pendingOperations.removeFirstOrNull() ?: error("No pending operation")
                callback(result)
            }
        }

        private val pendingOperations = ArrayDeque<(Result<Unit>) -> Unit>()

        fun flushPermissions() {
            val tasks = permissionLoads.toList()
            permissionLoads.clear()
            tasks.forEach { it() }
        }

        fun flushGrantAll() {
            val tasks = grantAllRuns.toList()
            grantAllRuns.clear()
            tasks.forEach { it() }
        }

        override fun loadApps(callback: (Result<List<InstalledApp>>) -> Unit): ForegroundWork {
            val work = ForegroundWork()
            cancellations += work
            if (inline) {
                deliverLoads(callback, work)
            } else {
                loads += { deliverLoads(callback, work) }
            }
            return work
        }

        private fun deliverLoads(
            callback: (Result<List<InstalledApp>>) -> Unit,
            work: ForegroundWork,
        ) {
            val result = error?.let { Result.failure<List<InstalledApp>>(it) } ?: Result.success(apps)
            if (!work.cancelled) callback(result)
        }

        override fun icon(packageName: String): android.graphics.drawable.Drawable? = null

        override fun launchIntent(packageName: String): android.content.Intent? = null

        override fun runOperation(
            packageName: String,
            action: AppAction,
            callback: (Result<Unit>) -> Unit,
        ): ForegroundWork {
            val work = ForegroundWork()
            cancellations += work
            operations += packageName to action
            if (inline) {
                if (!work.cancelled) callback(operationResult)
            } else {
                pendingOperations += callback
                operationResults += operationResult
            }
            return work
        }

        var operationResult: Result<Unit> = Result.success(Unit)

        override fun loadPermissions(
            packageName: String,
            callback: (Result<AppPermissionPage>) -> Unit,
        ): ForegroundWork {
            val work = ForegroundWork()
            cancellations += work
            permissionLoads += {
                val result =
                    permissionError?.let { Result.failure<AppPermissionPage>(it) }
                        ?: Result.success(AppPermissionPage(permissions, declaredCount))
                if (!work.cancelled) callback(result)
            }
            return work
        }

        override fun setPermissionAccess(
            packageName: String,
            permission: String,
            grant: Boolean,
            callback: (Result<Unit>) -> Unit,
        ): ForegroundWork {
            val work = ForegroundWork()
            cancellations += work
            accessWrites += Triple(packageName, permission, grant)
            setAccessError?.let { failure -> callback(Result.failure(failure)) } ?: callback(Result.success(Unit))
            return work
        }

        override fun grantMissingPermissions(
            packageName: String,
            callback: (Result<Int>) -> Unit,
        ): ForegroundWork {
            val work = ForegroundWork()
            cancellations += work
            grantAllRuns += {
                val failure = setAccessError
                when {
                    failure != null -> callback(Result.failure(failure))
                    else -> {
                        val denied = permissions.count { !it.granted && it.appOpAllowed != true }
                        permissions = permissions.map { it.copy(granted = true, appOpAllowed = it.appOpAllowed ?: false) }
                        callback(Result.success(denied))
                    }
                }
            }
            return work
        }

        override fun loadAppOps(
            packageName: String,
            callback: (Result<List<AppOpEntry>>) -> Unit,
        ): ForegroundWork {
            val work = ForegroundWork()
            if (!work.cancelled) callback(Result.success(appOps))
            return work
        }

        var appOps: List<AppOpEntry> = emptyList()
        var appOpModeResult: Result<Unit> = Result.success(Unit)
        val appOpModes = mutableListOf<Triple<String, Int, Int>>()

        override fun setAppOpMode(
            packageName: String,
            opCode: Int,
            mode: Int,
            callback: (Result<Unit>) -> Unit,
        ): ForegroundWork {
            appOpModes += Triple(packageName, opCode, mode)
            callback(appOpModeResult)
            return ForegroundWork()
        }

        var batteryResult: Result<Unit> = Result.success(Unit)
        val batteryWrites = mutableListOf<Pair<String, Boolean>>()

        override fun setBatteryExempt(
            packageName: String,
            exempt: Boolean,
            callback: (Result<Unit>) -> Unit,
        ): ForegroundWork {
            batteryWrites += packageName to exempt
            callback(batteryResult)
            return ForegroundWork()
        }

        var detailMeta = AppDetailMeta(signature = null, batteryExempt = false)

        override fun loadDetailMeta(
            packageName: String,
            callback: (Result<AppDetailMeta>) -> Unit,
        ): ForegroundWork {
            val work = ForegroundWork()
            if (!work.cancelled) callback(Result.success(detailMeta))
            return work
        }

        override fun cancelForegroundWork() {
            cancellations.forEach { it.cancel() }
        }
    }

    private class FakeApkInstaller : ApkInstaller {
        val works = mutableListOf<ForegroundWork>()
        val prepares = mutableListOf<String>()
        val prepareRuns = mutableListOf<() -> Unit>()
        val prepareResults = mutableListOf<Result<ApkInfo>>()
        val installRuns = mutableListOf<() -> Unit>()
        val installResults = mutableListOf<Result<ApkInstallOutcome>>()
        var discardCount = 0

        fun flushPrepare() {
            val tasks = prepareRuns.toList()
            prepareRuns.clear()
            tasks.forEach { it() }
        }

        fun flushInstall() {
            val tasks = installRuns.toList()
            installRuns.clear()
            tasks.forEach { it() }
        }

        override fun prepare(
            uri: String,
            callback: (Result<ApkInfo>) -> Unit,
        ): ForegroundWork {
            val work = ForegroundWork()
            works += work
            prepares += uri
            prepareRuns += { if (!work.cancelled) callback(prepareResults.removeFirstOrNull() ?: error("No prepared result")) }
            return work
        }

        override fun discard() {
            discardCount++
        }

        override fun install(callback: (Result<ApkInstallOutcome>) -> Unit): ForegroundWork {
            val work = ForegroundWork()
            installRuns += { if (!work.cancelled) callback(installResults.removeFirstOrNull() ?: error("No install result")) }
            return work
        }
    }

    private fun states(holder: AppsStateHolder): MutableList<AppsUiState> {
        val seen = mutableListOf<AppsUiState>()
        holder.observeState { seen += it }
        return seen
    }

    @Test fun startLoadsAndPublishesContent() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        val seen = states(holder)
        holder.start()
        assertEquals(AppsUiState.Loading, seen.last())
        repository.flush()
        val content = seen.last() as AppsUiState.Content
        assertEquals(listOf("com.one", "com.two"), content.apps.map { it.packageName })
        assertTrue(seen.none { it is AppsUiState.Error })
    }

    @Test fun loadFailurePublishesErrorState() {
        val repository = FakeAppsRepository().apply { error = IllegalStateException("pm failed") }
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        val seen = states(holder)
        holder.start()
        repository.flush()
        assertEquals(AppsUiState.Error, seen.last())
    }

    @Test fun stopCancelsPendingLoadAndIgnoresLateResult() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        val seen = states(holder)
        holder.start()
        holder.stop()
        repository.flush()
        assertTrue(repository.cancellations.last().cancelled)
        assertEquals(AppsUiState.Loading, seen.last())
    }

    @Test fun refreshCancelsPreviousTaskAndLoadsFresh() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        holder.refresh()
        assertEquals(2, repository.cancellations.size)
        assertTrue(repository.cancellations.first().cancelled)
        repository.apps = listOf(app("com.three", "Three"))
        repository.flush()
        assertEquals(listOf("com.three"), (holder.state as AppsUiState.Content).apps.map { it.packageName })
    }

    @Test fun refreshAndRestartKeepSelectionVisible() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        holder.select("com.one")
        repository.flushPermissions()
        holder.refresh()
        repository.flush()
        assertEquals("com.one", (holder.state as AppsUiState.Content).selected)
        repository.apps = listOf(app("com.one", "One"), app("com.new", "New"))
        holder.stop()
        holder.start()
        repository.flush()
        val state = holder.state as AppsUiState.Content
        assertEquals("com.one", state.selected)
        assertEquals(listOf("com.one", "com.new"), state.apps.map { it.packageName })
    }

    @Test fun destroyIgnoresLateResultAndReloadsOnFreshInstance() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        holder.destroy()
        repository.flush()
        assertEquals(AppsUiState.Loading, holder.state)
    }

    @Test fun restartAfterStopReloadsFromRepository() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        repository.apps = listOf(app("com.new", "New"))
        holder.stop()
        holder.start()
        repository.flush()
        assertEquals(listOf("com.new"), (holder.state as AppsUiState.Content).apps.map { it.packageName })
    }

    @Test fun everyVitalPackageIsBlockedFromEveryDestructiveAction() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        val actions = listOf(AppAction.FORCE_STOP, AppAction.DISABLE, AppAction.ENABLE, AppAction.UNINSTALL, AppAction.CLEAR_DATA)
        VitalApps.packages.forEach { pkg ->
            actions.forEach { action ->
                holder.requestAction(action, pkg)
                assertNull("Vital $pkg must block $action", (holder.state as AppsUiState.Content).operation)
            }
        }
        assertTrue(repository.operations.isEmpty())
    }

    @Test fun requestActionPublishesConfirmForNormalApp() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        holder.requestAction(AppAction.FORCE_STOP, "com.one")
        val operation = (holder.state as AppsUiState.Content).operation
        assertEquals(AppAction.FORCE_STOP, operation?.action)
        assertEquals("com.one", operation?.packageName)
        assertEquals(AppOperationPhase.CONFIRM, operation?.phase)
    }

    @Test fun confirmRunsOperationThenDoneAndReloadsQuietly() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        val seen = states(holder)
        holder.start()
        repository.flush()
        holder.requestAction(AppAction.DISABLE, "com.one")
        holder.confirmOperation()
        assertEquals(AppOperationPhase.RUNNING, (holder.state as AppsUiState.Content).operation?.phase)
        repository.flushOperations()
        val state = holder.state as AppsUiState.Content
        assertEquals(AppOperationPhase.DONE, state.operation?.phase)
        assertEquals(listOf("com.one", AppAction.DISABLE), repository.operations.single().let { listOf(it.first, it.second) })
        assertFalse(seen.filterIsInstance<AppsUiState.Loading>().any { seen.indexOf(it) > 2 })
    }

    @Test fun operationFailurePublishesErrorPhase() {
        val repository = FakeAppsRepository().apply { operationResult = Result.failure(IllegalStateException("denied")) }
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        holder.requestAction(AppAction.ENABLE, "com.one")
        holder.confirmOperation()
        repository.flushOperations()
        assertEquals(AppOperationPhase.ERROR, (holder.state as AppsUiState.Content).operation?.phase)
    }

    @Test fun confirmIgnoredWhenNoConfirmPhaseOrAfterDone() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        holder.confirmOperation()
        assertEquals(0, repository.operations.size)
        holder.requestAction(AppAction.FORCE_STOP, "com.one")
        holder.confirmOperation()
        repository.flushOperations()
        holder.confirmOperation()
        assertEquals(1, repository.operations.size)
    }

    @Test fun dismissClearsOperationButKeepsSelection() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        holder.select("com.one")
        holder.requestAction(AppAction.FORCE_STOP, "com.one")
        holder.confirmOperation()
        repository.flushOperations()
        holder.dismissOperation()
        val state = holder.state as AppsUiState.Content
        assertNull(state.operation)
        assertEquals("com.one", state.selected)
    }

    @Test fun openAppEnqueuesEventOnlyForLaunchableNonVitalApps() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        holder.openApp("com.one")
        val event = holder.nextEvent()
        assertEquals(AppsEvent.OpenApp("com.one"), event)
        holder.acknowledgeEvent()
        assertNull(holder.nextEvent())
        holder.openApp("com.two")
        assertNull(holder.nextEvent())
        holder.openApp(VitalApps.STAGELIGHT)
        assertNull(holder.nextEvent())
    }

    @Test fun eventsDroppedWhenInactive() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        holder.start()
        holder.stop()
        holder.openApp("com.one")
        assertNull(holder.nextEvent())
    }

    @Test fun selectLoadsAndPublishesPermissionsItems() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        holder.select("com.one")
        val loading = (holder.state as AppsUiState.Content).permissions
        assertEquals("com.one", loading?.packageName)
        assertNull(loading?.items)
        repository.flushPermissions()
        val permissions = (holder.state as AppsUiState.Content).permissions
        assertEquals(listOf("android.permission.CAMERA", "android.permission.ACCESS_FINE_LOCATION"), permissions?.items?.map { it.name })
        assertEquals(40, permissions?.declaredTotal)
        assertFalse(permissions?.error == true)
    }

    @Test fun permissionLoadFailurePublishesErrorFlag() {
        val repository = FakeAppsRepository().apply { permissionError = IllegalStateException("ops denied") }
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        holder.select("com.one")
        repository.flushPermissions()
        val permissions = (holder.state as AppsUiState.Content).permissions
        assertTrue(permissions?.error == true)
    }

    @Test fun laterSelectDropsEarlierPermissionResult() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        holder.select("com.one")
        holder.select("com.two")
        repository.flushPermissions()
        val permissions = (holder.state as AppsUiState.Content).permissions
        assertEquals("com.two", permissions?.packageName)
        assertEquals(listOf("android.permission.CAMERA", "android.permission.ACCESS_FINE_LOCATION"), permissions?.items?.map { it.name })
    }

    @Test fun permissionToggleRoutesToRepositoryAndReloads() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        holder.select("com.one")
        repository.flushPermissions()
        holder.setPermissionAccess("android.permission.CAMERA", true)
        assertEquals(listOf(Triple("com.one", "android.permission.CAMERA", true)), repository.accessWrites)
        val optimistic = (holder.state as AppsUiState.Content).permissions?.items?.first { it.name == "android.permission.CAMERA" }
        assertTrue(optimistic?.granted == true)
        assertTrue(optimistic?.appOpAllowed == true)
        repository.flushPermissions()
        val reloaded = (holder.state as AppsUiState.Content).permissions?.items?.first { it.name == "android.permission.CAMERA" }
        assertTrue(reloaded?.granted == false)
    }

    @Test fun permissionToggleFailureRevertsItemsAndSetsActionError() {
        val repository = FakeAppsRepository().apply { setAccessError = SecurityException("denied") }
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        holder.select("com.one")
        repository.flushPermissions()
        holder.setPermissionAccess("android.permission.ACCESS_FINE_LOCATION", false)
        repository.flushPermissions()
        val permissions = (holder.state as AppsUiState.Content).permissions
        assertTrue(permissions?.actionError == true)
        val location = permissions?.items?.first { it.name == "android.permission.ACCESS_FINE_LOCATION" }
        assertTrue(location?.granted == true)
        assertTrue(location?.appOpAllowed == true)
    }

    @Test fun appOpModeSetAppliesOptimisticallyAndRevertsOnFailure() {
        val repository = FakeAppsRepository().apply { appOps = listOf(AppOpEntry(40, "WAKE_LOCK", AppOpRules.MODE_ALLOWED)) }
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        holder.select("com.one")
        holder.setAppOpMode(WAKE_LOCK_CODE, AppOpRules.MODE_IGNORED)
        val applied = (holder.state as AppsUiState.Content).appOps?.items?.single()
        assertEquals(AppOpRules.MODE_IGNORED, applied?.mode)
        assertEquals(listOf(Triple("com.one", WAKE_LOCK_CODE, AppOpRules.MODE_IGNORED)), repository.appOpModes)
        assertNull((holder.state as AppsUiState.Content).appOps?.selectedOp)
        repository.appOpModeResult = Result.failure(IllegalStateException("ops denied"))
        repository.appOps = listOf(AppOpEntry(40, "WAKE_LOCK", AppOpRules.MODE_DEFAULT))
        holder.setAppOpMode(WAKE_LOCK_CODE, AppOpRules.MODE_ALLOWED)
        val reverted = (holder.state as AppsUiState.Content).appOps?.items?.single()
        assertEquals(AppOpRules.MODE_DEFAULT, reverted?.mode)
    }

    @Test fun batteryExemptStaysOptimisticOnSuccessAndRevertsOnFailure() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        holder.select("com.one")
        holder.setBatteryExempt(true)
        assertTrue((holder.state as AppsUiState.Content).batteryExempt == true)
        assertEquals(listOf("com.one" to true), repository.batteryWrites)
        repository.batteryResult = Result.failure(IllegalStateException("denied"))
        repository.detailMeta = AppDetailMeta(signature = null, batteryExempt = true)
        holder.setBatteryExempt(false)
        assertTrue((holder.state as AppsUiState.Content).batteryExempt == true)
    }

    @Test fun permissionToggleOnVitalAppIsBlocked() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        holder.select(VitalApps.STAGELIGHT)
        repository.flushPermissions()
        holder.setPermissionAccess("android.permission.CAMERA", true)
        holder.grantMissingPermissions()
        assertTrue(repository.accessWrites.isEmpty())
        assertTrue(repository.grantAllRuns.isEmpty())
    }

    @Test fun grantAllReportsCountAndReloadsPermissions() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        holder.select("com.one")
        repository.flushPermissions()
        holder.grantMissingPermissions()
        repository.flushGrantAll()
        val permissions = (holder.state as AppsUiState.Content).permissions
        assertEquals(1, permissions?.grantedCount)
        assertTrue(repository.permissions.all { it.granted })
    }

    @Test fun grantAllWithoutMissingStillReportsZeroCount() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        holder.select("com.one")
        repository.flushPermissions()
        holder.grantMissingPermissions()
        repository.flushGrantAll()
        holder.grantMissingPermissions()
        repository.flushGrantAll()
        assertEquals(0, (holder.state as AppsUiState.Content).permissions?.grantedCount)
    }

    @Test fun grantAllFailureReloadsItemsAndSetsActionError() {
        val repository = FakeAppsRepository().apply { setAccessError = SecurityException("denied") }
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        holder.select("com.one")
        repository.flushPermissions()
        holder.grantMissingPermissions()
        repository.flushGrantAll()
        repository.flushPermissions()
        val permissions = (holder.state as AppsUiState.Content).permissions
        assertTrue(permissions?.actionError == true)
        assertTrue(permissions?.items != null)
    }

    @Test fun modalCloseWithoutModalLayersClearsSelection() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        holder.select("com.one")
        repository.flushPermissions()
        holder.onModalClose()
        assertNull((holder.state as AppsUiState.Content).selected)
        assertNull((holder.state as AppsUiState.Content).permissions)
    }

    @Test fun modalCloseDismissesOperationEvenWhenPermissionsLoaded() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        holder.select("com.one")
        repository.flushPermissions()
        holder.requestAction(AppAction.UNINSTALL, "com.one")
        holder.confirmOperation()
        repository.flushOperations()
        assertEquals(AppOperationPhase.DONE, (holder.state as AppsUiState.Content).operation?.phase)
        holder.onModalClose()
        val state = holder.state as AppsUiState.Content
        assertNull(state.operation)
        assertEquals("com.one", state.selected)
    }

    @Test fun reloadDropsStaleDetailStatesWhenSelectedAppVanishes() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        holder.select("com.one")
        repository.flushPermissions()
        repository.apps = listOf(app("com.two", "Two", AppKind.SYSTEM))
        holder.requestAction(AppAction.UNINSTALL, "com.one")
        holder.confirmOperation()
        repository.flushOperations()
        repository.flush()
        val state = holder.state as AppsUiState.Content
        assertNull(state.selected)
        assertNull(state.permissions)
        assertNull(state.appOps)
        assertNull(state.signature)
        assertNull(state.batteryExempt)
        assertEquals(AppOperationPhase.DONE, state.operation?.phase)
        assertEquals(listOf("com.two"), state.apps.map { it.packageName })
    }

    @Test fun dismissDuringRunningCancelsTaskAndDropsLateResult() {
        val repository = FakeAppsRepository()
        val holder = AppsStateHolder(repository, FakeApkInstaller())
        states(holder)
        holder.start()
        repository.flush()
        holder.requestAction(AppAction.FORCE_STOP, "com.one")
        holder.confirmOperation()
        assertEquals(AppOperationPhase.RUNNING, (holder.state as AppsUiState.Content).operation?.phase)
        holder.dismissOperation()
        assertNull((holder.state as AppsUiState.Content).operation)
        assertTrue(repository.cancellations.last().cancelled)
        repository.flushOperations()
        assertNull((holder.state as AppsUiState.Content).operation)
    }

    private fun apkInfo(fresh: Boolean = true): ApkInfo =
        ApkInfo(
            label = "Sample",
            packageName = "com.sample",
            versionName = "1.0",
            versionCode = 1,
            signer = "CN=Sample",
            signerFingerprint = "ab".repeat(32),
            permissions = emptyList(),
            freshInstall = fresh,
        )

    @Test fun openApkFlowsReadingToReadyAndInstallToDone() {
        val repository = FakeAppsRepository()
        val apk = FakeApkInstaller()
        val holder = AppsStateHolder(repository, apk)
        states(holder)
        holder.start()
        repository.flush()
        holder.openApk("content://file/apk")
        assertEquals(listOf("content://file/apk"), apk.prepares)
        assertEquals(ApkPhase.READING, (holder.state as AppsUiState.Content).apk?.phase)
        apk.prepareResults += Result.success(apkInfo())
        apk.flushPrepare()
        val ready = (holder.state as AppsUiState.Content).apk
        assertEquals(ApkPhase.READY, ready?.phase)
        assertEquals("com.sample", ready?.info?.packageName)
        holder.confirmApkInstall()
        assertEquals(ApkPhase.INSTALLING, (holder.state as AppsUiState.Content).apk?.phase)
        apk.installResults += Result.success(ApkInstallOutcome("com.sample", emptyList()))
        apk.flushInstall()
        val done = (holder.state as AppsUiState.Content).apk
        assertEquals(ApkPhase.DONE, done?.phase)
        assertTrue(done?.permissionWarnings.isNullOrEmpty())
    }

    @Test fun apkReadFailureShowsErrorAndCloseClears() {
        val repository = FakeAppsRepository()
        val apk = FakeApkInstaller()
        val holder = AppsStateHolder(repository, apk)
        states(holder)
        holder.start()
        repository.flush()
        holder.openApk("content://file/broken")
        apk.prepareResults += Result.failure(IllegalArgumentException("Invalid APK archive"))
        apk.flushPrepare()
        val state = holder.state as AppsUiState.Content
        assertEquals(ApkPhase.ERROR, state.apk?.phase)
        assertEquals(APK_READ_ERROR, state.apk?.message)
        holder.onModalClose()
        assertNull((holder.state as AppsUiState.Content).apk)
        assertEquals(1, apk.discardCount)
    }

    @Test fun apkCancelDuringReadingCancelsTaskAndDiscards() {
        val repository = FakeAppsRepository()
        val apk = FakeApkInstaller()
        val holder = AppsStateHolder(repository, apk)
        states(holder)
        holder.start()
        repository.flush()
        holder.openApk("content://file/apk")
        holder.onModalClose()
        assertNull((holder.state as AppsUiState.Content).apk)
        assertEquals(2, apk.discardCount)
        assertTrue(apk.works.last().cancelled)
    }

    @Test fun apkCloseWhileInstallingIsSwallowedUntilDone() {
        val repository = FakeAppsRepository()
        val apk = FakeApkInstaller()
        val holder = AppsStateHolder(repository, apk)
        states(holder)
        holder.start()
        repository.flush()
        holder.openApk("content://file/apk")
        apk.prepareResults += Result.success(apkInfo())
        apk.flushPrepare()
        holder.confirmApkInstall()
        holder.onModalClose()
        assertEquals(ApkPhase.INSTALLING, (holder.state as AppsUiState.Content).apk?.phase)
        apk.installResults += Result.success(ApkInstallOutcome("com.sample", listOf("android.permission.CAMERA: denied")))
        apk.flushInstall()
        val done = (holder.state as AppsUiState.Content).apk
        assertEquals(ApkPhase.DONE, done?.phase)
        assertEquals(listOf("android.permission.CAMERA: denied"), done?.permissionWarnings)
        holder.onModalClose()
        assertNull((holder.state as AppsUiState.Content).apk)
    }

    @Test fun apkInstallFailurePublishesErrorPhase() {
        val repository = FakeAppsRepository()
        val apk = FakeApkInstaller()
        val holder = AppsStateHolder(repository, apk)
        states(holder)
        holder.start()
        repository.flush()
        holder.openApk("content://file/apk")
        apk.prepareResults += Result.success(apkInfo())
        apk.flushPrepare()
        holder.confirmApkInstall()
        apk.installResults += Result.failure(IllegalStateException("Install not confirmed"))
        apk.flushInstall()
        val state = holder.state as AppsUiState.Content
        assertEquals(ApkPhase.ERROR, state.apk?.phase)
        assertEquals(APK_INSTALL_ERROR, state.apk?.message)
    }

    @Test fun openApkDuringBusyPhaseIsIgnored() {
        val repository = FakeAppsRepository()
        val apk = FakeApkInstaller()
        val holder = AppsStateHolder(repository, apk)
        states(holder)
        holder.start()
        repository.flush()
        holder.openApk("content://file/first")
        holder.openApk("content://file/second")
        assertEquals(listOf("content://file/first"), apk.prepares)
        apk.prepareResults += Result.success(apkInfo())
        apk.flushPrepare()
        holder.confirmApkInstall()
        holder.openApk("content://file/third")
        assertEquals(listOf("content://file/first"), apk.prepares)
        assertEquals(ApkPhase.INSTALLING, (holder.state as AppsUiState.Content).apk?.phase)
        apk.installResults += Result.success(ApkInstallOutcome("com.sample", emptyList()))
        apk.flushInstall()
        assertEquals(ApkPhase.DONE, (holder.state as AppsUiState.Content).apk?.phase)
    }

    @Test fun stopDiscardsReadingApkButKeepsInstallingState() {
        val repository = FakeAppsRepository()
        val apk = FakeApkInstaller()
        val holder = AppsStateHolder(repository, apk)
        states(holder)
        holder.start()
        repository.flush()
        holder.openApk("content://file/apk")
        holder.stop()
        assertEquals(2, apk.discardCount)
        assertNull((holder.state as AppsUiState.Content).apk)
        holder.start()
        repository.flush()
        holder.openApk("content://file/apk")
        apk.prepareResults += Result.success(apkInfo())
        apk.flushPrepare()
        holder.confirmApkInstall()
        holder.stop()
        assertEquals(ApkPhase.INSTALLING, (holder.state as AppsUiState.Content).apk?.phase)
    }

    companion object {
        private const val WAKE_LOCK_CODE = 40

        private fun app(
            pkg: String,
            label: String,
            kind: AppKind = AppKind.USER,
        ): InstalledApp = InstalledApp(pkg, label, "1.0", 1, kind, true, launchable = kind == AppKind.USER)
    }
}
