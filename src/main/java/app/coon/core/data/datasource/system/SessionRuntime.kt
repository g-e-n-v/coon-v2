package app.coon.core.data.datasource.system

import android.os.Handler
import android.os.Looper
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class SessionRuntime(
    private val executeWorker: (() -> Unit) -> Unit,
    private val postMain: (() -> Unit) -> Unit,
    private val drainMain: () -> Unit,
    private val scheduleDelayed: (Long, () -> Unit) -> (() -> Unit),
    private val shutdownWorker: () -> Unit,
) {
    private val active = AtomicBoolean(true)
    private val lock = Any()
    private var teardownFailure: Throwable? = null

    val isActive: Boolean
        get() = active.get()

    fun dispatch(action: () -> Unit): Boolean =
        synchronized(lock) {
            if (!active.get()) {
                false
            } else {
                executeWorker { if (active.get()) action() }
                true
            }
        }

    fun dispatchCleanup(action: () -> Unit): Boolean =
        synchronized(lock) {
            if (!active.get()) {
                false
            } else {
                executeWorker {
                    runCatching(action).onFailure {
                        recordFailure(it)
                        throw it
                    }
                }
                true
            }
        }

    private fun recordFailure(error: Throwable) {
        synchronized(lock) {
            val previous = teardownFailure
            if (previous == null) {
                teardownFailure = error
            } else if (previous !== error) {
                previous.addSuppressed(error)
            }
        }
    }

    fun post(action: () -> Unit) {
        if (!active.get()) return
        postMain { if (active.get()) action() }
    }

    fun postUnhandled(action: () -> Unit) = postMain(action)

    fun schedule(
        delayMs: Long,
        action: () -> Unit,
    ): () -> Unit = scheduleDelayed(delayMs) { if (active.get()) action() }

    fun close(finalize: () -> Unit) = close(finalize) { failure -> failure?.let { throw it } }

    fun close(
        finalize: () -> Unit,
        onClosed: (Throwable?) -> Unit,
    ) {
        synchronized(lock) {
            if (!active.getAndSet(false)) return
            drainMain()
            executeWorker {
                try {
                    runCatching(finalize).onFailure(::recordFailure)
                } finally {
                    try {
                        runCatching(shutdownWorker).onFailure(::recordFailure)
                    } finally {
                        val failure = synchronized(lock) { teardownFailure }
                        postMain { onClosed(failure) }
                    }
                }
            }
        }
    }
}

fun systemSessionRuntime(): SessionRuntime {
    val main = Handler(Looper.getMainLooper())
    val worker = ScheduledThreadPoolExecutor(1).apply { removeOnCancelPolicy = true }
    return SessionRuntime(
        executeWorker = { worker.execute(it) },
        postMain = { main.post(it) },
        drainMain = { main.removeCallbacksAndMessages(null) },
        scheduleDelayed =
            { delay, action ->
                val task = worker.schedule(Runnable { action() }, delay, TimeUnit.MILLISECONDS)
                val cancel: () -> Unit = { task.cancel(false) }
                cancel
            },
        shutdownWorker = worker::shutdownNow,
    )
}
