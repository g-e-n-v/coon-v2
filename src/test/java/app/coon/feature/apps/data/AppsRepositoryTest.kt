package app.coon.feature.apps.data

import android.content.Intent
import android.graphics.drawable.Drawable
import app.coon.core.data.ForegroundWork
import app.coon.core.permissions.data.datasource.system.PackagePermissionsDataSource
import app.coon.core.permissions.domain.AppOpEntry
import app.coon.core.permissions.domain.AppPermission
import app.coon.core.permissions.domain.AppPermissionPage
import app.coon.feature.apps.data.datasource.system.AppsDataSource
import app.coon.feature.apps.domain.AppAction
import app.coon.feature.apps.domain.AppKind
import app.coon.feature.apps.domain.InstalledApp
import app.coon.feature.apps.domain.VitalApps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CancellationException

class AppsRepositoryTest {
    private class FakeSource : AppsDataSource {
        val forceStops = mutableListOf<String>()
        val enableWrites = mutableListOf<Pair<String, Boolean>>()
        val dataClears = mutableListOf<String>()
        val cacheClears = mutableListOf<String>()
        var forceStopError: Exception? = null
        var state: InstalledApp? = null
        var clearDataAccepted = true

        override fun loadApps(): List<InstalledApp> = listOf(app("com.one", "One"))

        override fun packageState(packageName: String): InstalledApp? = state

        override fun icon(packageName: String): Drawable? = null

        override fun launchIntent(packageName: String): Intent? = null

        override fun forceStop(packageName: String) {
            forceStopError?.let { throw it }
            forceStops += packageName
        }

        override fun setEnabled(
            packageName: String,
            enabled: Boolean,
        ) {
            enableWrites += packageName to enabled
        }

        override fun clearData(packageName: String): Boolean {
            dataClears += packageName
            return clearDataAccepted
        }

        override fun clearCache(packageName: String) {
            cacheClears += packageName
        }

        override fun isBatteryExempt(packageName: String): Boolean = false

        override fun setBatteryExempt(
            packageName: String,
            exempt: Boolean,
        ) = Unit

        override fun signature(packageName: String): Pair<String, String>? = null
    }

    private class FakePermissionsSource : PackagePermissionsDataSource {
        val accessWrites = mutableListOf<Triple<String, String, Boolean>>()
        var permissions: List<AppPermission> = emptyList()
        var declaredCount: Int = 0
        var setAccessError: Exception? = null

        override fun permissions(packageName: String): AppPermissionPage = AppPermissionPage(permissions, declaredCount)

        override fun appOps(packageName: String): List<AppOpEntry> = emptyList()

        override fun permissionsOfArchive(path: String): AppPermissionPage = AppPermissionPage(permissions, declaredCount)

        override fun setAppOpModeCompat(
            packageName: String,
            opCode: Int,
            mode: Int,
        ) = Unit

        override fun setAccess(
            packageName: String,
            permission: String,
            grant: Boolean,
        ) {
            setAccessError?.let { throw it }
            accessWrites += Triple(packageName, permission, grant)
        }
    }

    private fun repository(
        source: FakeSource = FakeSource(),
        permissionsSource: FakePermissionsSource = FakePermissionsSource(),
    ): AppsRepositoryImpl =
        AppsRepositoryImpl(
            source = source,
            permissionsSource = permissionsSource,
            executor = Runnable::run,
            dispatch = { it() },
        )

    @Test fun vitalGateBlocksEveryDestructiveOperation() {
        val source = FakeSource()
        val repo = repository(source)
        val actions =
            listOf(
                AppAction.FORCE_STOP,
                AppAction.DISABLE,
                AppAction.ENABLE,
                AppAction.REMOVE_UPDATES,
                AppAction.UNINSTALL,
                AppAction.CLEAR_DATA,
                AppAction.CLEAR_CACHE,
            )
        VitalApps.packages.forEach { pkg ->
            actions.forEach { action ->
                var result: Result<Unit>? = null
                repo.runOperation(pkg, action) { result = it }
                assertFalse("Vital $pkg action $action must be blocked", result!!.isSuccess)
            }
        }
        assertTrue(source.forceStops.isEmpty())
        assertTrue(source.enableWrites.isEmpty())
    }

    @Test fun normalAppOperationsRunOnSource() {
        val source = FakeSource()
        val repo = repository(source)
        var forceStop: Result<Unit>? = null
        repo.runOperation("com.one", AppAction.FORCE_STOP) { forceStop = it }
        assertTrue(forceStop!!.isSuccess)
        assertEquals(listOf("com.one"), source.forceStops)
        var disable: Result<Unit>? = null
        repo.runOperation("com.one", AppAction.DISABLE) { disable = it }
        assertTrue(disable!!.isSuccess)
        assertEquals(listOf("com.one" to false), source.enableWrites)
        var enable: Result<Unit>? = null
        repo.runOperation("com.one", AppAction.ENABLE) { enable = it }
        assertTrue(enable!!.isSuccess)
        assertEquals(listOf("com.one" to false, "com.one" to true), source.enableWrites)
    }

    @Test fun uninstallGuardsRequireMatchingPackageKind() {
        val source = FakeSource()
        val repo = repository(source)
        source.state = app("com.user", "User")
        var uninstallOnUser: Result<Unit>? = null
        repo.runOperation("com.user", AppAction.UNINSTALL) { uninstallOnUser = it }
        assertEquals("Package installer unavailable", uninstallOnUser!!.exceptionOrNull()?.message)
        source.state = app("com.sys", "System").copy(kind = AppKind.UPDATED_SYSTEM)
        var removeUpdatesOnUpdatedSystem: Result<Unit>? = null
        repo.runOperation("com.sys", AppAction.REMOVE_UPDATES) { removeUpdatesOnUpdatedSystem = it }
        assertEquals("Package installer unavailable", removeUpdatesOnUpdatedSystem!!.exceptionOrNull()?.message)
        source.state = app("com.user", "User")
        var removeUpdatesOnUser: Result<Unit>? = null
        repo.runOperation("com.user", AppAction.REMOVE_UPDATES) { removeUpdatesOnUser = it }
        assertEquals("Remove updates requires an updated system app", removeUpdatesOnUser!!.exceptionOrNull()?.message)
        source.state = app("com.base", "System").copy(kind = AppKind.SYSTEM)
        var uninstallOnSystem: Result<Unit>? = null
        repo.runOperation("com.base", AppAction.UNINSTALL) { uninstallOnSystem = it }
        assertEquals("Uninstall requires a user app", uninstallOnSystem!!.exceptionOrNull()?.message)
    }

    @Test fun clearDataAndCacheRouteToSourceAndSurfaceRejection() {
        val source = FakeSource()
        val repo = repository(source)
        var data: Result<Unit>? = null
        repo.runOperation("com.one", AppAction.CLEAR_DATA) { data = it }
        assertTrue(data!!.isSuccess)
        assertEquals(listOf("com.one"), source.dataClears)
        var cache: Result<Unit>? = null
        repo.runOperation("com.one", AppAction.CLEAR_CACHE) { cache = it }
        assertTrue(cache!!.isSuccess)
        assertEquals(listOf("com.one"), source.cacheClears)
        source.clearDataAccepted = false
        var rejected: Result<Unit>? = null
        repo.runOperation("com.one", AppAction.CLEAR_DATA) { rejected = it }
        assertFalse(rejected!!.isSuccess)
    }

    @Test fun sourceFailureSurfacesAsResultFailure() {
        val source = FakeSource()
        val repo = repository(source)
        source.forceStopError = RuntimeException("binder died")
        var failure: Result<Unit>? = null
        repo.runOperation("com.one", AppAction.FORCE_STOP) { failure = it }
        assertEquals("binder died", failure!!.exceptionOrNull()?.message)
    }

    @Test fun permissionFlowsRouteThroughSourceAndGateVitalApps() {
        val source = FakePermissionsSource()
        val repo = repository(permissionsSource = source)
        source.permissions =
            listOf(
                AppPermission("android.permission.CAMERA", true, false, "CAMERA", false),
                AppPermission("android.permission.ACCESS_FINE_LOCATION", true, true, "FINE_LOCATION", true),
            )
        var loaded: AppPermissionPage? = null
        repo.loadPermissions("com.one") { loaded = it.getOrNull() }
        assertEquals(listOf("android.permission.CAMERA", "android.permission.ACCESS_FINE_LOCATION"), loaded?.items?.map { it.name })
        source.declaredCount = 40
        repo.loadPermissions("com.one") { loaded = it.getOrNull() }
        assertEquals(40, loaded?.declaredCount)
        var granted: Result<Int>? = null
        repo.grantMissingPermissions("com.one") { granted = it }
        assertTrue(granted!!.isSuccess)
        assertEquals(1, granted.getOrNull())
        assertEquals(
            listOf(Triple("com.one", "android.permission.CAMERA", true)),
            source.accessWrites,
        )
        var revoke: Result<Unit>? = null
        repo.setPermissionAccess("com.one", "android.permission.CAMERA", false) { revoke = it }
        assertTrue(revoke!!.isSuccess)
        assertEquals(Triple("com.one", "android.permission.CAMERA", false), source.accessWrites.last())
        source.setAccessError = SecurityException("denied")
        var failed: Result<Int>? = null
        repo.grantMissingPermissions("com.one") { failed = it }
        assertFalse(failed!!.isSuccess)
        var vitalBlocked: Result<Unit>? = null
        repo.setPermissionAccess(VitalApps.STAGELIGHT, "android.permission.CAMERA", true) { vitalBlocked = it }
        assertFalse(vitalBlocked!!.isSuccess)
    }

    @Test fun cancellationSkipsCallbackAndCheckThrows() {
        val source = FakeSource()
        val queued = ArrayDeque<Runnable>()
        val repo =
            AppsRepositoryImpl(
                source = source,
                permissionsSource = FakePermissionsSource(),
                executor = { queued.add(it) },
                dispatch = { it() },
            )
        var delivered = false
        val operation = repo.runOperation("com.one", AppAction.ENABLE) { delivered = true } as ForegroundWork
        operation.cancel()
        assertTrue(operation.cancelled)
        queued.removeFirst().run()
        assertFalse(delivered)
        assertTrue(source.enableWrites.isEmpty())
        val rejection = runCatching { ForegroundWork().also { it.cancel() }.check() }
        assertTrue(rejection.exceptionOrNull() is CancellationException)
    }

    private companion object {
        fun app(
            pkg: String,
            label: String,
        ): InstalledApp = InstalledApp(pkg, label, "1.0", 1, AppKind.USER, true, launchable = true)
    }
}
