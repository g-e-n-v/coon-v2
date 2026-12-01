@file:Suppress("TooGenericExceptionCaught") // Biên integration hệ thống: bắt Exception đưa về log cho UI.

package app.coon.feature.settings.data.datasource.system

import android.content.Context
import android.content.Intent
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.AtomicFile
import android.util.Log
import app.coon.feature.settings.data.WifiRecoverySessionLedger
import app.coon.feature.settings.data.WifiRecoverySessionPolicy
import app.coon.feature.settings.data.WifiRecoverySessionPolicy.Signal
import app.coon.feature.settings.data.WifiRecoverySessionPolicy.State
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * Ingest + authorization cho một phiên phục hồi Wi-Fi theo phiên (ADR-0008): nhận BOOT/ACTIVE/INACTIVE,
 * quyết định theo [WifiRecoverySessionPolicy], lưu bền vững và điều phối job bật Wi-Fi.
 * Toàn bộ vòng đời ledger + persistence + worker nằm ở đây; người gọi chỉ thấy ingest và truy vấn phiên.
 */
object WifiRecovery {
    const val ACTION_BOOT_HU = "android.intent.action.ACTION_BOOT_HU"
    const val ACTION_SHUTDOWN_HU = "android.intent.action.ACTION_SHUTDOWN_HU"

    fun signal(action: String): Signal? =
        when (action) {
            Intent.ACTION_BOOT_COMPLETED -> Signal.BOOT
            ACTION_BOOT_HU -> Signal.ACTIVE
            ACTION_SHUTDOWN_HU -> Signal.INACTIVE
            else -> null
        }

    fun receive(
        context: Context,
        signal: Signal,
        onDone: () -> Unit = {},
    ) {
        val receivedElapsedMs = SystemClock.elapsedRealtime()
        val application = context.applicationContext
        worker.execute {
            try {
                val bootCount = Settings.Global.getInt(application.contentResolver, Settings.Global.BOOT_COUNT)
                val decision =
                    ledger(application).receive(
                        signal,
                        bootCount,
                        receivedElapsedMs,
                        start = { state -> WifiBootJobService.schedule(application, state.bootCount, state.startElapsedMs) },
                        cancel = { WifiBootJobService.cancel(application) },
                    )
                Log.i(TAG, "Wi-Fi session signal=$signal effect=${decision.effect} start=${decision.state.startElapsedMs}")
            } catch (error: Exception) {
                Log.e(TAG, "Wi-Fi session signal failed", error)
            } finally {
                onDone()
            }
        }
    }

    fun isCurrent(
        context: Context,
        bootCount: Int,
        startElapsedMs: Long,
    ): Boolean = ledger(context).isCurrent(bootCount, startElapsedMs)

    fun withCurrent(
        context: Context,
        bootCount: Int,
        startElapsedMs: Long,
        action: () -> Boolean,
    ): Boolean = ledger(context).withCurrent(bootCount, startElapsedMs, action)

    fun complete(
        context: Context,
        bootCount: Int,
        startElapsedMs: Long,
        authorized: () -> Boolean = { true },
    ): Boolean = ledger(context).complete(bootCount, startElapsedMs, authorized)

    fun stop(
        context: Context,
        bootCount: Int,
        startElapsedMs: Long,
    ) {
        stopped.add(bootCount to startElapsedMs)
        val application = context.applicationContext
        worker.execute {
            try {
                if (ledger(application).complete(bootCount, startElapsedMs)) stopped.remove(bootCount to startElapsedMs)
            } catch (error: Exception) {
                Log.e(TAG, "Wi-Fi stopped session completion failed", error)
            }
        }
    }

    fun finishCurrent(context: Context) {
        val application = context.applicationContext
        worker.execute {
            try {
                val session = ledger(application)
                session.snapshot()?.let { session.complete(it.bootCount, it.startElapsedMs) }
            } catch (error: Exception) {
                Log.e(TAG, "Wi-Fi current session completion failed", error)
            }
        }
    }

    @Volatile private var resolved: WifiRecoverySessionLedger? = null
    private val stopped = ConcurrentHashMap.newKeySet<Pair<Int, Long>>()
    private val worker by lazy {
        ThreadPoolExecutor(1, 1, 5, TimeUnit.SECONDS, LinkedBlockingQueue()).apply { allowCoreThreadTimeOut(true) }
    }

    private fun ledger(context: Context): WifiRecoverySessionLedger {
        check(Looper.myLooper() != Looper.getMainLooper())
        resolved?.let { return it }
        return synchronized(this) {
            resolved ?: run {
                val file = AtomicFile(File(context.filesDir, "wifi_recovery_session"))
                WifiRecoverySessionLedger(
                    { read(file) },
                    { write(file, it) },
                    SystemClock::elapsedRealtime,
                    { bootCount, startElapsedMs -> stopped.contains(bootCount to startElapsedMs) },
                ).also { resolved = it }
            }
        }
    }

    private const val TAG = "CoonSettings"
    private const val FORMAT = 1

    private fun read(file: AtomicFile): State? {
        if (!file.baseFile.exists() && !File(file.baseFile.path + ".bak").exists()) return null
        return DataInputStream(file.openRead()).use {
            check(it.readInt() == FORMAT)
            val state = State(it.readInt(), it.readBoolean(), it.readLong(), it.readBoolean(), it.readInt(), it.readLong())
            check(it.read() == -1)
            state
        }
    }

    private fun write(
        file: AtomicFile,
        state: State,
    ): Boolean {
        var stream: FileOutputStream? = null
        return try {
            stream = file.startWrite()
            val output = DataOutputStream(stream)
            output.writeInt(FORMAT)
            output.writeInt(state.bootCount)
            output.writeBoolean(state.active)
            output.writeLong(state.startElapsedMs)
            output.writeBoolean(state.completed)
            output.writeInt(state.attempts)
            output.writeLong(state.lastRequestElapsedMs)
            output.flush()
            stream.fd.sync()
            file.finishWrite(stream)
            stream = null
            check(read(file) == state)
            true
        } catch (error: Exception) {
            stream?.let(file::failWrite)
            Log.e(TAG, "Wi-Fi session persistence failed", error)
            false
        }
    }
}
