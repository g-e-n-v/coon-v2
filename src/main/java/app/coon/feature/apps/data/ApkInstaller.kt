@file:Suppress("TooGenericExceptionCaught", "TooManyFunctions") // Biên integration hệ thống; installer gom flow đọc-parse-cài-grant.

package app.coon.feature.apps.data

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import app.coon.core.data.ForegroundTasks
import app.coon.core.data.ForegroundWork
import app.coon.core.data.datasource.system.PackageInstallerDataSource
import app.coon.core.data.mainDispatch
import app.coon.core.permissions.data.datasource.system.PackagePermissionsDataSource
import app.coon.core.permissions.domain.GrantInstallPermissionsUseCase
import app.coon.feature.apps.data.datasource.system.AppsDataSource
import app.coon.feature.apps.data.datasource.system.SignatureDigest
import app.coon.feature.apps.domain.ApkInfo
import app.coon.feature.apps.domain.ApkInstallOutcome
import java.io.File
import java.security.cert.X509Certificate
import java.util.UUID
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.zip.ZipFile

/** Nguồn cài APK từ file manager: đọc tệp về cache, parse thông tin, cài silent + tự cấp quyền cài mới. */
interface ApkInstaller {
    fun prepare(
        uri: String,
        callback: (Result<ApkInfo>) -> Unit,
    ): ForegroundWork

    fun discard()

    fun install(callback: (Result<ApkInstallOutcome>) -> Unit): ForegroundWork
}

internal class AndroidApkInstaller(
    apkContext: Context,
    private val source: AppsDataSource,
    private val permissionsSource: PackagePermissionsDataSource,
    private val installer: PackageInstallerDataSource,
    private val autoGrant: GrantInstallPermissionsUseCase,
    private val executor: Executor = Executors.newSingleThreadExecutor(),
    private val dispatch: ((() -> Unit) -> Unit) = mainDispatch,
) : ApkInstaller {
    private val resolver = apkContext.contentResolver
    private val packageManager = apkContext.packageManager
    private val cache = File(apkContext.cacheDir, "apps-apk")
    private val tasks = ForegroundTasks(executor, dispatch)

    @Volatile private var preparedFile: File? = null

    @Volatile private var preparedInfo: ApkInfo? = null

    override fun prepare(
        uri: String,
        callback: (Result<ApkInfo>) -> Unit,
    ): ForegroundWork =
        tasks.submit(callback) { work ->
            var file: File? = null
            try {
                sweep()
                file = copyApk(uri, work)
                parseInfo(file, work)
            } catch (error: Exception) {
                file?.delete()
                discard()
                throw error
            }
        }

    override fun discard() {
        preparedFile?.delete()
        preparedFile = null
        preparedInfo = null
    }

    override fun install(callback: (Result<ApkInstallOutcome>) -> Unit): ForegroundWork {
        val work = tasks.spawn()
        executor.execute {
            try {
                work.check()
                val file = requireNotNull(preparedFile) { "No APK prepared" }
                val info = requireNotNull(preparedInfo) { "No APK prepared" }
                val pkg = info.packageName
                val fresh = info.freshInstall
                installer.install(file, pkg, work) { result ->
                    executor.execute {
                        val outcome = resolveOutcome(result, pkg, fresh)
                        discard()
                        tasks.deliver(work, callback, outcome)
                    }
                }
            } catch (error: Exception) {
                android.util.Log.e(TAG, "Apk install failed", error)
                discard()
                tasks.deliver(work, callback, Result.failure(error))
            }
        }
        return work
    }

    private fun resolveOutcome(
        result: Result<Unit>,
        pkg: String,
        fresh: Boolean,
    ): Result<ApkInstallOutcome> =
        runCatching {
            result.getOrThrow()
            require(source.packageState(pkg) != null) { "Install not confirmed by PackageManager" }
            val warnings =
                runCatching { autoGrant(pkg, freshInstall = fresh).errors }
                    .getOrElse { listOf("Grant install permissions failed") }
            ApkInstallOutcome(pkg, warnings)
        }

    private fun sweep() {
        cache.mkdirs()
        cache.listFiles()?.forEach { it.delete() }
    }

    private fun copyApk(
        uri: String,
        work: ForegroundWork,
    ): File {
        val target = File(cache, "${UUID.randomUUID()}.apk")
        try {
            resolver?.openInputStream(Uri.parse(uri))?.use { input -> transfer(input, target, work) }
                ?: error("Cannot open APK source")
        } catch (error: Exception) {
            target.delete()
            throw error
        }
        return target
    }

    private fun transfer(
        input: java.io.InputStream,
        target: File,
        work: ForegroundWork,
    ) {
        target.outputStream().use { output ->
            var count = 0L
            val buffer = ByteArray(BUFFER_BYTES)
            while (true) {
                work.check()
                val read = input.read(buffer)
                if (read < 0) break
                count += read
                require(count <= MAX_APK_BYTES) { "APK exceeds size limit" }
                output.write(buffer, 0, read)
            }
            require(count > 0) { "APK source is empty" }
        }
    }

    private fun parseInfo(
        file: File,
        work: ForegroundWork,
    ): ApkInfo {
        work.check()
        var sourceFile = file
        var info = readArchiveInfo(sourceFile.path)
        if (info == null) {
            val base = extractBundleBase(sourceFile)
            if (base != null) {
                file.delete()
                sourceFile = base
                info = readArchiveInfo(sourceFile.path)
            }
        }
        val archive = requireNotNull(info) { "Invalid APK archive" }
        val application = requireNotNull(archive.applicationInfo) { "Invalid APK archive" }
        val signature = signatureSummary(archive.signatures?.firstOrNull())
        require(signature != null) { "APK signature unreadable" }
        preparedFile = sourceFile
        val apkInfo =
            ApkInfo(
                label =
                    runCatching { application.loadLabel(packageManager).toString() }
                        .getOrDefault(archive.packageName),
                packageName = archive.packageName,
                versionName = archive.versionName,
                versionCode = archive.longVersionCode,
                signer = signature.first,
                signerFingerprint = signature.second,
                permissions = permissionsSource.permissionsOfArchive(sourceFile.path).items,
                freshInstall = source.packageState(archive.packageName) == null,
            )
        preparedInfo = apkInfo
        return apkInfo
    }

    private fun readArchiveInfo(path: String): PackageInfo? =
        runCatching {
            packageManager.getPackageArchiveInfo(path, PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNATURES)
        }.getOrNull()?.takeIf { it.applicationInfo != null && !it.signatures.isNullOrEmpty() }

    private fun extractBundleBase(bundle: File): File? =
        runCatching {
            ZipFile(bundle).use { zip ->
                val apks =
                    zip
                        .entries()
                        .asSequence()
                        .filter { !it.isDirectory && it.name.endsWith(".apk") }
                        .toList()
                val entry =
                    zip.getEntry("base.apk") ?: apks.maxByOrNull { it.size } ?: return null
                val target = File(cache, "${UUID.randomUUID()}.apk")
                zip.getInputStream(entry).use { input ->
                    target.outputStream().use { output -> input.copyTo(output, BUFFER_BYTES) }
                }
                target
            }
        }.getOrNull()

    private fun signatureSummary(signature: android.content.pm.Signature?): Pair<String, String>? =
        signature?.toByteArray()?.let { bytes ->
            SignatureDigest.certificate(bytes)?.let { certificate: X509Certificate ->
                certificate.subjectX500Principal.getName(javax.security.auth.x500.X500Principal.RFC2253) to
                    SignatureDigest.sha256Hex(certificate.encoded)
            }
        }

    private companion object {
        const val TAG = "AppsApk"
        const val MAX_APK_BYTES = 1_073_741_824L
        const val BUFFER_BYTES = 64 * 1024
    }
}
