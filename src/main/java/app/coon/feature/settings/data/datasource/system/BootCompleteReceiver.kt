package app.coon.feature.settings.data.datasource.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import app.coon.CoonApplication
import app.coon.MainActivity
import java.util.concurrent.atomic.AtomicInteger

class BootCompleteReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val action = intent.action ?: return
        val signal = WifiRecovery.signal(action) ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED) {
            val pending = goAsync()
            WifiRecovery.receive(context, signal, pending::finish)
            return
        }
        val app = context.applicationContext as? CoonApplication ?: return
        val settings = app.container.settingsRepository
        val recovery = goAsync()
        val remaining = AtomicInteger(2)
        val finish = { if (remaining.decrementAndGet() == 0) recovery.finish() }
        WifiRecovery.receive(context, signal, finish)
        settings.autoStartEnabled { enabled ->
            if (!enabled) {
                finish()
                return@autoStartEnabled
            }
            Handler(Looper.getMainLooper()).postDelayed(
                {
                    try {
                        context.startActivity(
                            Intent(context, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    } finally {
                        finish()
                    }
                },
                LAUNCH_DELAY_MS,
            )
        }
    }

    private companion object {
        const val LAUNCH_DELAY_MS = 4000L
    }
}
