package app.coon.feature.settings.data.datasource.system

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import android.os.SystemClock
import android.util.Log
import app.coon.feature.settings.data.WifiBootEnabler
import app.coon.feature.settings.data.WifiBootJobIdentity
import app.coon.feature.settings.data.WifiBootJobRun
import app.coon.feature.settings.data.datasource.local.CoonSettingsLocalDataSource
import java.util.concurrent.ScheduledThreadPoolExecutor

class WifiBootJobService : JobService() {
    private var run: WifiBootJobRun? = null
    private var parameters: JobParameters? = null

    override fun onStartJob(params: JobParameters): Boolean {
        run?.stop()
        val main = Handler(Looper.getMainLooper())
        val context = applicationContext
        val worker = ScheduledThreadPoolExecutor(1)
        worker.setExecuteExistingDelayedTasksAfterShutdownPolicy(false)
        worker.removeOnCancelPolicy = true
        lateinit var started: WifiBootJobRun
        started =
            WifiBootJobRun(
                worker = worker,
                postMain = { main.post(it) },
                createEnabler = { owner ->
                    val local = CoonSettingsLocalDataSource(context)
                    val wifi = AndroidWifiControllerDataSource(context)
                    val bootCount = params.extras.getInt(BOOT_COUNT, -1)
                    val startElapsedMs = params.extras.getLong(BOOT_RECEIVED_ELAPSED_MS, -1)
                    WifiBootEnabler(
                        enabled = {
                            owner.enabled(local::wifiBootEnabled) && WifiRecovery.isCurrent(context, bootCount, startElapsedMs)
                        },
                        wifiEnabled = { !owner.isActive || wifi.isEnabled() },
                        enableWifi = { WifiRecovery.withCurrent(context, bootCount, startElapsedMs) { owner.enableWifi(wifi::enable) } },
                        elapsedRealtime = SystemClock::elapsedRealtime,
                        bootReceivedElapsedMs = params.extras.getLong(BOOT_RECEIVED_ELAPSED_MS, -WifiBootEnabler.BOOT_WINDOW_MS - 1),
                        schedule = owner::schedule,
                        onSettled = {
                            try {
                                WifiRecovery.complete(context, bootCount, startElapsedMs) { owner.isActive }
                            } finally {
                                owner.settle()
                            }
                        },
                    )
                },
                onFinished = {
                    if (run === started && parameters === params) {
                        run = null
                        parameters = null
                        jobFinished(params, false)
                    }
                },
                onError = { Log.e(TAG, "Boot Wi-Fi job failed", it) },
            )
        run = started
        parameters = params
        started.start()
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        if (parameters?.identity() == params.identity()) {
            run?.stop()
            WifiRecovery.stop(
                applicationContext,
                params.extras.getInt(BOOT_COUNT, -1),
                params.extras.getLong(BOOT_RECEIVED_ELAPSED_MS, -1),
            )
            run = null
            parameters = null
        }
        return false
    }

    private fun JobParameters.identity() =
        WifiBootJobIdentity(jobId, extras.getInt(BOOT_COUNT, -1), extras.getLong(BOOT_RECEIVED_ELAPSED_MS, -1))

    override fun onDestroy() {
        run?.stop()
        run = null
        parameters = null
        super.onDestroy()
    }

    companion object {
        private const val JOB_ID = 0x434F4F4E
        private const val TAG = "CoonSettings"
        private const val BOOT_RECEIVED_ELAPSED_MS = "boot_received_elapsed_ms"
        private const val BOOT_COUNT = "boot_count"
        private const val RADIO_START_DELAY_MS = 2000L

        @JvmStatic
        fun setEnabled(
            context: Context,
            enabled: Boolean,
        ) {
            WifiBootJobRun.setEnabled(enabled)
            if (!enabled) {
                WifiRecovery.finishCurrent(context)
                cancel(context)
            }
        }

        @JvmStatic
        fun cancel(context: Context) {
            try {
                val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
                val component = ComponentName(context, WifiBootJobService::class.java)
                if (scheduler.getPendingJob(JOB_ID)?.service == component) scheduler.cancel(JOB_ID)
            } catch (error: Exception) {
                Log.e(TAG, "Boot Wi-Fi job cancellation failed", error)
            }
        }

        @JvmStatic
        fun schedule(
            context: Context,
            bootCount: Int,
            receivedElapsedMs: Long,
        ): Boolean {
            return try {
                val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
                val component = ComponentName(context, WifiBootJobService::class.java)
                val pending = scheduler.getPendingJob(JOB_ID)
                check(pending == null || pending.service == component) { "Boot Wi-Fi job ID belongs to another service" }
                if (pending?.extras?.getInt(BOOT_COUNT, -1) == bootCount &&
                    pending.extras.getLong(BOOT_RECEIVED_ELAPSED_MS, -1) == receivedElapsedMs
                ) {
                    return true
                }
                if (pending != null) scheduler.cancel(JOB_ID)
                val job =
                    JobInfo
                        .Builder(JOB_ID, component)
                        .setExtras(
                            PersistableBundle().apply {
                                putLong(BOOT_RECEIVED_ELAPSED_MS, receivedElapsedMs)
                                putInt(BOOT_COUNT, bootCount)
                            },
                        ).setMinimumLatency(RADIO_START_DELAY_MS)
                        .setOverrideDeadline(RADIO_START_DELAY_MS)
                        .setPersisted(false)
                        .build()
                (scheduler.schedule(job) == JobScheduler.RESULT_SUCCESS).also {
                    if (!it) Log.e(TAG, "Boot Wi-Fi job scheduling rejected")
                }
            } catch (error: Exception) {
                Log.e(TAG, "Boot Wi-Fi job scheduling failed", error)
                false
            }
        }
    }
}
