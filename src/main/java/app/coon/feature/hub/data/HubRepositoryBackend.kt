@file:Suppress("TooManyFunctions", "TooGenericExceptionCaught")

package app.coon.feature.hub.data

import android.content.Context
import app.coon.core.data.ForegroundTasks
import app.coon.core.data.ForegroundWork
import app.coon.core.data.SELF_PACKAGE
import app.coon.core.data.datasource.system.PackageInstallerDataSource
import app.coon.core.permissions.domain.GrantInstallPermissionsUseCase
import app.coon.feature.hub.domain.HubApp
import app.coon.feature.hub.domain.HubEntry
import app.coon.feature.hub.domain.HubIconIdentity
import app.coon.feature.hub.domain.HubInstalled
import app.coon.feature.hub.domain.HubOperation
import app.coon.feature.hub.domain.HubRules
import app.coon.feature.hub.domain.HubSnapshot
import app.coon.feature.hub.domain.HubStage
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor

internal class HubRepositoryBackend(
    context: Context,
    private val installer: PackageInstallerDataSource,
    private val autoGrant: GrantInstallPermissionsUseCase,
    private val executor: Executor,
    private val dispatch: (() -> Unit) -> Unit,
) : HubRepository {
    private val root = File(context.cacheDir, "hub")
    private val downloads = File(root, "temporary")
    private val icons = File(root, "icons")
    private val catalogFile = File(root, "catalog.json")
    private val parser = HubCatalogParser()
    private val packages = HubPackages(context)
    private val tasks = ForegroundTasks(executor, dispatch)
    private val rebootTokens = ConcurrentHashMap.newKeySet<String>()
    private val mutations = ConcurrentHashMap.newKeySet<String>()
    private val iconExecutor by lazy {
        java.util.concurrent.ThreadPoolExecutor(
            1,
            1,
            0L,
            java.util.concurrent.TimeUnit.MILLISECONDS,
            java.util.concurrent.ArrayBlockingQueue(ICON_QUEUE_CAPACITY),
        )
    }

    @Volatile private var catalog = emptyList<HubApp>()
    private var prepared = false

    @Synchronized private fun prepare() {
        if (prepared) return
        HubFiles.cleanOrphans(downloads)
        check(icons.mkdirs() || icons.isDirectory)
        root.listFiles()?.filter { it.name.endsWith(".tmp") }?.forEach { it.delete() }
        icons.listFiles()?.filter { it.name.endsWith(".tmp") }?.forEach { it.delete() }
        trimIcons()
        prepared = true
    }

    override fun refresh(callback: (Result<HubSnapshot>) -> Unit): ForegroundWork =
        task(callback) { work ->
            var cached = false
            val apps =
                try {
                    val temp = File(root, "catalog.tmp")
                    try {
                        HubFiles.download(CATALOG_URL, temp, MAX_CATALOG, work)
                        val parsed = parser.parse(temp.readText(Charsets.UTF_8), CATALOG_URL)
                        work.check()
                        check(temp.renameTo(catalogFile)) { "Cannot cache catalog" }
                        parsed
                    } finally {
                        temp.delete()
                    }
                } catch (failure: Exception) {
                    work.check()
                    if (!catalogFile.isFile || catalogFile.length() > MAX_CATALOG) throw failure
                    cached = true
                    parser.parse(catalogFile.readText(Charsets.UTF_8), CATALOG_URL)
                }
            catalog = apps
            HubSnapshot(entries(apps, work), cached)
        }

    private fun entries(
        apps: List<HubApp>,
        work: ForegroundWork,
    ): List<HubEntry> {
        val present = packages.present(apps.flatMap { it.requires })
        return apps.map { app ->
            work.check()
            HubRules.entry(app, packages.installed(app.packageName), present)
        }
    }

    private fun app(pkg: String): HubApp = catalog.singleOrNull { it.packageName == pkg } ?: error("Refresh catalog first")

    override fun loadIcon(
        identity: HubIconIdentity,
        callback: (Result<File>) -> Unit,
    ): ForegroundWork =
        task(callback, iconExecutor) { work ->
            val url = identity.url
            require(url.isNotEmpty())
            val key =
                java.security.MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString("") {
                    "%02x".format(
                        it.toInt() and 255,
                    )
                }
            val file = File(icons, key)
            if (!file.isFile || file.length() !in 1..MAX_ICON) {
                val temp = File(icons, "$key.tmp")
                try {
                    HubFiles.download(url, temp, MAX_ICON, work)
                    require(temp.length() > 0)
                    work.check()
                    trimIcons(MAX_ICON)
                    check(temp.renameTo(file))
                } finally {
                    temp.delete()
                }
            }
            file.setLastModified(System.currentTimeMillis())
            file
        }

    private fun trimIcons(reserve: Long = 0) {
        val files = icons.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") }?.sortedBy { it.lastModified() } ?: return
        var size = files.sumOf { it.length() }
        files.forEach {
            if (size + reserve > MAX_ICON_CACHE) {
                val length = it.length()
                if (it.delete()) size -= length
            }
        }
    }

    override fun install(
        packageName: String,
        callback: (Result<HubOperation>) -> Unit,
    ): ForegroundWork =
        mutate(packageName, callback) { work, app, finish ->
            require(entries(listOf(app), work).single().canInstall) { "Install blocked: self, installed or newer" }
            val release = app.latest!!.artifact
            val file = File(downloads, "${UUID.randomUUID()}.apk")
            try {
                var reported = -1L
                val result =
                    HubFiles.download(release.apk, file, release.size, work) { count ->
                        val percent = count * 100 / release.size
                        if (percent != reported) {
                            reported = percent
                            emit(work, callback, HubOperation(packageName, HubStage.DOWNLOADING, count, release.size))
                        }
                    }
                emit(work, callback, HubOperation(packageName, HubStage.VERIFYING, result.first, release.size))
                require(result.first == release.size && result.second == release.sha256) { "APK SHA-256/size mismatch" }
                work.check()
                packages.validateArchive(file, app)
                require(entries(listOf(app), work).single().canInstall) { "Installed package changed" }
                installer.install(file, packageName, work, finish)
                emit(work, callback, HubOperation(packageName, HubStage.INSTALLING))
            } finally {
                file.delete()
            }
        }

    override fun uninstall(
        packageName: String,
        callback: (Result<HubOperation>) -> Unit,
    ): ForegroundWork =
        mutate(packageName, callback, rollback = true) { work, app, finish ->
            require(entries(listOf(app), work).single().canUninstall) { "Uninstall blocked: Coon, absent, or base system app" }
            installer.uninstall(packageName, work, finish)
            emit(work, callback, HubOperation(packageName, HubStage.UNINSTALLING))
        }

    private fun mutate(
        pkg: String,
        callback: (Result<HubOperation>) -> Unit,
        rollback: Boolean = false,
        action: (ForegroundWork, HubApp, (Result<Unit>) -> Unit) -> Unit,
    ): ForegroundWork {
        val work = tasks.spawn()
        executor.execute {
            var ownsMutation = false
            try {
                prepare()
                work.check()
                require(pkg != SELF_PACKAGE) { "Coon cannot modify itself" }
                ownsMutation = mutations.add(pkg)
                check(ownsMutation) { "Package operation already running" }
                val app = app(pkg)
                val before = packages.installed(pkg)
                action(work, app) { result ->
                    executor.execute {
                        val completion =
                            runCatching {
                                result.getOrThrow()
                                completedOperation(pkg, app, before, rollback)
                            }
                        mutations.remove(pkg)
                        tasks.deliver(work, callback, completion)
                    }
                }
            } catch (error: Exception) {
                if (ownsMutation && !work.committed) mutations.remove(pkg)
                tasks.deliver(work, callback, Result.failure(error))
            }
        }
        return work
    }

    /** Xác minh PackageManager đã commit đúng, chạy hooks và tự cấp quyền nếu là cài mới. */
    private fun completedOperation(
        pkg: String,
        app: HubApp,
        before: HubInstalled?,
        rollback: Boolean,
    ): HubOperation {
        val after = packages.installed(pkg)
        if (rollback) {
            require(if (before?.system == true) after?.system == true && !after.updatedSystem else after == null) {
                "Uninstall not confirmed by PackageManager"
            }
        } else {
            require(
                after?.versionCode == app.latest!!.artifact.versionCode,
            ) { "Install not confirmed by PackageManager" }
        }
        val hooks =
            when {
                rollback && before?.updatedSystem == true -> app.postRollback
                !rollback -> app.postInstall
                else -> emptyList()
            }
        val errors = packages.hooks(hooks)
        val permissionWarnings =
            if (!rollback && before == null) {
                freshInstallPermissionWarnings(pkg)
            } else {
                emptyList()
            }
        val token = if ("reboot" in hooks) UUID.randomUUID().toString().also { rebootTokens.add(it) } else null
        return HubOperation(
            pkg,
            HubStage.COMPLETE,
            rebootToken = token,
            hookErrors = errors,
            permissionErrors = permissionWarnings,
        )
    }

    /** Cài mới: tự cấp toàn bộ quyền còn thiếu ngay sau commit; lỗi cấp quyền không phá cài, chỉ cảnh báo. */
    private fun freshInstallPermissionWarnings(pkg: String): List<String> =
        runCatching { autoGrant(pkg, freshInstall = true) }
            .map { result -> result.errors }
            .getOrElse { error -> listOf(error.message ?: "Grant install permissions failed") }

    private fun <T> task(
        callback: (Result<T>) -> Unit,
        execution: Executor = executor,
        action: (ForegroundWork) -> T,
    ): ForegroundWork =
        tasks.submit(callback, execution) { work ->
            prepare()
            work.check()
            action(work)
        }

    private fun emit(
        work: ForegroundWork,
        callback: (Result<HubOperation>) -> Unit,
        operation: HubOperation,
    ) = tasks.deliver(work, callback, Result.success(operation), terminal = false)

    override fun cancelForegroundWork() {
        tasks.cancelAll()
    }

    override fun confirmReboot(
        token: String,
        callback: (Result<Unit>) -> Unit,
    ) {
        executor.execute {
            val result =
                runCatching {
                    require(rebootTokens.remove(token)) { "Invalid or consumed reboot confirmation" }
                    packages.reboot()
                }
            dispatch { callback(result) }
        }
    }

    companion object {
        const val CATALOG_URL = "https://raw.githubusercontent.com/g-e-n-v/coon-hub/refs/heads/main/hub.json"
        private const val MAX_CATALOG = 2_097_152L
        private const val MAX_ICON = 2_097_152L
        private const val MAX_ICON_CACHE = 16_777_216L
        private const val ICON_QUEUE_CAPACITY = 32
    }
}
