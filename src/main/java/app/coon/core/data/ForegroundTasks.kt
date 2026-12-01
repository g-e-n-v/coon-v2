package app.coon.core.data

import android.os.Handler
import android.os.Looper
import app.coon.core.data.datasource.system.PackageOperationWork
import java.util.concurrent.CancellationException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException

/** Trình báo kết quả về main thread dùng chung cho các executor foreground. */
internal val mainDispatch: (() -> Unit) -> Unit =
    Handler(Looper.getMainLooper()).let { handler -> { action -> handler.post(action) } }

/**
 * Token huỷ của một tác vụ foreground: [check] ném giữa chừng, [commit] khoá huỷ sau khi thao tác
 * đã không thể rollback, [connection] cho phép ngắt I/O đang giữ (disconnect HTTP...).
 */
open class ForegroundWork : PackageOperationWork {
    @Volatile var cancelled = false
        private set

    @Volatile var committed = false
        private set

    private var hook: (() -> Unit)? = null

    open val canCancel: Boolean
        get() = !committed

    /** Gắn hành động ngắt I/O đang giữ; tự ngắt nếu đã huỷ, ném nếu không thể tiếp tục. */
    @Synchronized fun connection(hook: (() -> Unit)?) {
        this.hook = hook
        if (cancelled) hook?.invoke()
        check()
    }

    @Synchronized open fun cancel() {
        if (committed) return
        cancelled = true
        hook?.invoke()
    }

    override fun check() {
        if (cancelled || Thread.currentThread().isInterrupted) throw CancellationException("Foreground task cancelled")
    }

    @Synchronized override fun commit(action: () -> Unit) {
        check()
        action()
        committed = true
    }
}

/** Executor + track + delivery main + cancelAll dùng chung thay scaffold executor/cancel/deliver ×4. */
class ForegroundTasks(
    private val executor: Executor,
    private val dispatch: (() -> Unit) -> Unit = mainDispatch,
) {
    private val tasks = ConcurrentHashMap.newKeySet<ForegroundWork>()

    /** Đăng ký token cho flow tay nhiều bước (deliver giữa chừng, kết thúc sau). */
    fun spawn(): ForegroundWork = ForegroundWork().also(tasks::add)

    /** Chạy action trên executor, trả Result về main; huỷ bỏ callback và xoá khỏi track. */
    fun <T> submit(
        callback: (Result<T>) -> Unit,
        executor: Executor = this.executor,
        action: (ForegroundWork) -> T,
    ): ForegroundWork {
        val work = spawn()
        try {
            executor.execute {
                deliver(
                    work,
                    callback,
                    runCatching {
                        work.check()
                        action(work)
                    },
                )
            }
        } catch (error: RejectedExecutionException) {
            deliver(work, callback, Result.failure(error))
        }
        return work
    }

    /** Deliver tay cho flow nhiều bước; [terminal] xoá khỏi track khi kết thúc thật. */
    fun <T> deliver(
        work: ForegroundWork,
        callback: (Result<T>) -> Unit,
        result: Result<T>,
        terminal: Boolean = true,
    ) {
        dispatch {
            if (terminal) tasks.remove(work)
            if (!work.cancelled) callback(result)
        }
    }

    fun cancelAll() {
        tasks.forEach { it.cancel() }
    }
}
