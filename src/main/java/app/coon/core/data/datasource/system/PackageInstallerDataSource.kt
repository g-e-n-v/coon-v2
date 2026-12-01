@file:Suppress("TooGenericExceptionCaught")

package app.coon.core.data.datasource.system

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Handler
import android.os.Looper
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Cancellation seam cho thao tác package: [check] ném CancellationException khi đã huỷ, [commit] khoá huỷ sau commit. */
interface PackageOperationWork {
    fun check()

    fun commit(action: () -> Unit)
}

/**
 * Nhận callback kết quả session PackageInstaller (cài/gỡ) theo hub: lọc theo action/component/package/session,
 * chặn STATUS_PENDING_USER_ACTION, ánh xạ status thành Result, timeout 180 giây.
 */
class PackageInstallerResultReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val key = intent.data?.toString() ?: return
        val pending = callbacks[key] ?: return
        if (intent.action != ACTION || intent.component?.className != javaClass.name) return
        if (intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME) != pending.packageName) return
        if (pending.sessionId != null && intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1) != pending.sessionId) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, Int.MIN_VALUE)
        if (status == Int.MIN_VALUE) return
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            if (callbacks.remove(key, pending)) {
                pending.release()
                pending.callback(Result.failure(IllegalStateException("Android requires user action; reconcile package status")))
            }
            return
        }
        if (callbacks.remove(key, pending)) {
            pending.release()
            pending.callback(
                if (status == PackageInstaller.STATUS_SUCCESS) {
                    Result.success(Unit)
                } else {
                    Result.failure(
                        IllegalStateException(
                            "Package operation failed ($status): ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}",
                        ),
                    )
                },
            )
        }
    }

    companion object {
        private const val ACTION = "app.coon.PACKAGE_RESULT"
        private const val CALLBACK_TIMEOUT = 180_000L
        private val callbacks = ConcurrentHashMap<String, Pending>()

        internal fun sender(
            context: Context,
            pkg: String,
            sessionId: Int?,
            callback: (Result<Unit>) -> Unit,
        ): PackageCallbackSender {
            val key = "coon-pkg-result://${UUID.randomUUID()}"
            val intent = Intent(context, PackageInstallerResultReceiver::class.java).setAction(ACTION).setData(Uri.parse(key))
            val pendingIntent = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT)
            val handler = Handler(Looper.getMainLooper())
            val timeout =
                Runnable {
                    callbacks.remove(key)?.let { pending ->
                        pending.release()
                        pending.callback(Result.failure(IllegalStateException("Package callback timed out; refresh package status")))
                    }
                }
            callbacks[key] =
                Pending(pkg, sessionId, callback) {
                    handler.removeCallbacks(timeout)
                    pendingIntent.cancel()
                }
            handler.postDelayed(timeout, CALLBACK_TIMEOUT)
            return PackageCallbackSender(pendingIntent.intentSender) {
                callbacks.remove(key)?.release?.invoke()
            }
        }
    }

    private data class Pending(
        val packageName: String,
        val sessionId: Int?,
        val callback: (Result<Unit>) -> Unit,
        val release: () -> Unit,
    )
}

internal data class PackageCallbackSender(
    val sender: IntentSender,
    val dispose: () -> Unit,
)

/** Session PackageInstaller dùng chung cho cài/gỡ app silent (UID 1000); mỗi thao tác một session, callback qua receiver. */
class PackageInstallerDataSource(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val installer = appContext.packageManager.packageInstaller

    fun install(
        file: File,
        packageName: String,
        work: PackageOperationWork,
        callback: (Result<Unit>) -> Unit,
    ) {
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        enableReplaceExisting(params)
        params.setAppPackageName(packageName)
        params.setSize(file.length())
        val id = installer.createSession(params)
        var handedOff = false
        var sender: PackageCallbackSender? = null
        try {
            installer.openSession(id).use { session ->
                session.openWrite("base.apk", 0, file.length()).use { output ->
                    file.inputStream().use { input -> copy(input, output, file.length(), work) }
                    session.fsync(output)
                }
                sender = PackageInstallerResultReceiver.sender(appContext, packageName, id, callback)
                work.commit { session.commit(sender.sender) }
                handedOff = true
            }
        } finally {
            if (!handedOff) {
                sender?.dispose?.invoke()
                installer.abandonSession(id)
            }
        }
    }

    fun uninstall(
        packageName: String,
        work: PackageOperationWork,
        callback: (Result<Unit>) -> Unit,
    ) {
        val sender = PackageInstallerResultReceiver.sender(appContext, packageName, null, callback)
        try {
            work.commit { installer.uninstall(packageName, sender.sender) }
        } catch (error: Exception) {
            sender.dispose()
            throw error
        }
    }

    private fun copy(
        input: java.io.InputStream,
        output: java.io.OutputStream,
        limit: Long,
        work: PackageOperationWork,
    ) {
        val buffer = ByteArray(BUFFER_BYTES)
        var count = 0L
        while (true) {
            work.check()
            val read = input.read(buffer)
            if (read < 0) break
            count += read
            require(count <= limit) { "Payload exceeds session size" }
            output.write(buffer, 0, read)
        }
        work.check()
    }

    /**
     * Trên Android 9 SessionParams không bật INSTALL_REPLACE_EXISTING theo mặc định — cài đè/cập nhật
     * fail INSTALL_FAILED_ALREADY_EXISTS. Cờ @hide set qua reflection (system app, không bị chặn).
     */
    private fun enableReplaceExisting(params: PackageInstaller.SessionParams) {
        runCatching {
            val field = params.javaClass.getField("installFlags")
            field.setInt(params, field.getInt(params) or REPLACE_EXISTING)
        }
    }

    private companion object {
        const val REPLACE_EXISTING = 0x00000002
        const val BUFFER_BYTES = 64 * 1024
    }
}
