package app.coon.feature.settings.data

import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

@Suppress("TooGenericExceptionCaught")
class WifiBootJobRun(
    private val worker: ScheduledExecutorService,
    private val postMain: (() -> Unit) -> Unit,
    private val createEnabler: (WifiBootJobRun) -> WifiBootEnabler,
    private val onFinished: () -> Unit,
    private val onError: (Exception) -> Unit,
) {
    private val active = AtomicBoolean(true)
    private val settled = AtomicBoolean(false)

    val isActive: Boolean get() = active.get() && !settled.get()

    fun start() {
        schedule(0) {
            val enabler = createEnabler(this)
            if (isActive) enabler.start()
        }
    }

    fun schedule(
        delayMs: Long,
        action: () -> Unit,
    ) {
        if (!isActive) return
        try {
            worker.schedule(
                {
                    if (isActive) {
                        try {
                            action()
                        } catch (error: Exception) {
                            onError(error)
                            settle()
                        }
                    }
                },
                delayMs,
                TimeUnit.MILLISECONDS,
            )
        } catch (error: Exception) {
            if (isActive) {
                onError(error)
                settle()
            }
        }
    }

    fun settle() {
        if (!settled.compareAndSet(false, true)) return
        worker.shutdownNow()
        postMain {
            if (active.compareAndSet(true, false)) onFinished()
        }
    }

    fun stop() {
        active.set(false)
        worker.shutdownNow()
    }

    fun enabled(readStored: () -> Boolean): Boolean {
        if (!isActive) return false
        val stored = readStored()
        return isActive && (enabledOverride ?: stored)
    }

    fun enableWifi(action: () -> Boolean): Boolean = isActive && enabledOverride != false && action()

    companion object {
        @Volatile
        private var enabledOverride: Boolean? = null

        @JvmStatic
        fun setEnabled(enabled: Boolean) {
            enabledOverride = enabled
        }

        internal fun resetEnabledOverride() {
            enabledOverride = null
        }
    }
}
