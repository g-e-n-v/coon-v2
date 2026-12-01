package app.coon.feature.home.data.datasource.system

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.hardware.usb.UsbManager
import android.os.IBinder
import android.util.Log
import app.coon.core.data.datasource.system.ForegroundSource
import app.coon.core.data.datasource.system.ForegroundSources
import app.coon.core.data.datasource.system.systemSessionRuntime
import app.coon.feature.home.domain.ProjectionState
import app.coon.feature.home.domain.ProjectionStatus
import app.coon.feature.home.domain.projectionStatus
import com.njda.adapter.androidauto.connection.IConnectionManager as AutoConnectionManager
import com.njda.adapter.carplay.connection.IConnectionManager as CarplayConnectionManager

interface ProjectionDataSource {
    fun observe(listener: (ProjectionState) -> Unit): () -> Unit

    fun refresh()
}

class AndroidProjectionDataSource(
    context: Context,
    sources: ForegroundSources,
) : ProjectionDataSource {
    private val appContext = context.applicationContext
    private val source =
        ForegroundSource<ProjectionState, ProjectionSession>(sources) { publish ->
            ProjectionSession(appContext) { value -> publish(value) }.also { it.start() }
        }

    override fun observe(listener: (ProjectionState) -> Unit): () -> Unit = source.observe(listener)

    override fun refresh() = source.withSession { it.refresh() }
}

// Talks to the NJDA "Dadao" adapter exactly like the Flyme home widgets do (ADR-0023):
// initial + safety reads over the vendor AIDL, live changes via the widget broadcasts.
// The AIDL stubs under src/main/aidl/com/njda/ must keep the vendor's declaration order:
// binder transaction codes are positional (isAndroidAutoConnected/isCarplayConnected = code 3).
private class ProjectionSession(
    private val context: Context,
    private val listener: (ProjectionState) -> Unit,
) : AutoCloseable {
    private val runtime = systemSessionRuntime()
    private var registered = false
    private var state = ProjectionState()

    private val auto =
        ServiceSide(
            ComponentName(NJDA_PACKAGE, AUTO_CONNECTION_SERVICE),
            AUTO_CONNECTION_ACTION,
        ) { binder ->
            AutoConnectionManager.Stub.asInterface(binder).isAndroidAutoConnected
        }
    private val carplay =
        ServiceSide(
            ComponentName(NJDA_PACKAGE, CARPLAY_CONNECTION_SERVICE),
            CARPLAY_CONNECTION_ACTION,
        ) { binder ->
            CarplayConnectionManager.Stub.asInterface(binder).isCarplayConnected
        }

    private val receiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) {
                val action = intent.action ?: return
                val notification = intent.getStringExtra(NOTIFICATION_EXTRA)
                runtime.dispatch { applyNotification(action, notification) }
            }
        }

    fun start() {
        Log.i(TAG, "Session start")
        auto.onConnected = { refresh() }
        carplay.onConnected = { refresh() }
        auto.bind(context)
        carplay.bind(context)
        val filter =
            IntentFilter().apply {
                addAction(AUTO_WIDGET_BROADCAST)
                addAction(CARPLAY_WIDGET_BROADCAST)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            }
        try {
            context.registerReceiver(receiver, filter)
            registered = true
        } catch (error: Exception) {
            Log.e(TAG, "Projection broadcast registration failed", error)
        }
        refresh()
        schedulePoll()
    }

    fun refresh() {
        runtime.dispatch { performRefresh() }
    }

    override fun close() {
        if (registered) {
            registered = false
            try {
                context.unregisterReceiver(receiver)
            } catch (error: Exception) {
                Log.e(TAG, "Projection broadcast cleanup failed", error)
            }
        }
        auto.unbind(context)
        carplay.unbind(context)
        runtime.close {}
    }

    private fun schedulePoll() {
        runtime.schedule(POLL_INTERVAL_MS) {
            performRefresh()
            schedulePoll()
        }
    }

    private fun performRefresh() {
        val autoConnected = auto.read()
        val carplayConnected = carplay.read()
        if (autoConnected == null && carplayConnected == null) {
            auto.rebind(context)
            carplay.rebind(context)
            return
        }
        val next =
            state.copy(
                androidAuto = autoConnected?.toStatus() ?: state.androidAuto,
                carplay = carplayConnected?.toStatus() ?: state.carplay,
            )
        if (next != state) {
            Log.i(TAG, "Projection state: $next")
            state = next
            runtime.post { listener(next) }
        }
    }

    private fun applyNotification(
        action: String,
        notification: String?,
    ) {
        val next =
            when (action) {
                AUTO_WIDGET_BROADCAST -> state.copy(androidAuto = projectionStatus(notification))
                CARPLAY_WIDGET_BROADCAST -> state.copy(carplay = projectionStatus(notification))
                else -> return
            }
        if (next != state) {
            state = next
            runtime.post { listener(next) }
        }
    }

    private fun Boolean.toStatus(): ProjectionStatus = if (this) ProjectionStatus.CONNECTED else ProjectionStatus.DISCONNECTED

    private companion object {
        const val TAG = "CoonProjection"
        const val NJDA_PACKAGE = "com.njda.adapter"
        const val AUTO_CONNECTION_SERVICE = "com.njda.adapter.androidauto.connection.AutoConnectionService"
        const val CARPLAY_CONNECTION_SERVICE = "com.njda.adapter.carplay.connection.CarplayConnectionService"
        const val AUTO_CONNECTION_ACTION = "androidauto.connection.service"
        const val CARPLAY_CONNECTION_ACTION = "carplay.connection.service"
        const val AUTO_WIDGET_BROADCAST = "com.njda.aauto.widget.broadcast"
        const val CARPLAY_WIDGET_BROADCAST = "com.njda.carplay.widget.broadcast"
        const val NOTIFICATION_EXTRA = "notification"
        const val POLL_INTERVAL_MS = 5_000L
    }
}

private class ServiceSide(
    private val component: ComponentName,
    private val action: String,
    private val readConnected: (IBinder) -> Boolean,
) : ServiceConnection {
    var onConnected: (() -> Unit)? = null
    private var binder: IBinder? = null
    private var bound = false

    fun bind(context: Context) {
        if (bound) return
        val intent = Intent(action).setComponent(component)
        bound =
            try {
                context.bindService(intent, this, Context.BIND_AUTO_CREATE).also {
                    Log.i(TAG, "Bind $action -> $it")
                }
            } catch (error: Exception) {
                Log.e(TAG, "Unable to bind projection service: $component", error)
                false
            }
    }

    fun rebind(context: Context) {
        if (binder != null) return
        if (bound) {
            bound = false
            try {
                context.unbindService(this)
            } catch (error: Exception) {
                Log.e(TAG, "Projection service unbind before retry failed: $component", error)
            }
        }
        bind(context)
    }

    fun unbind(context: Context) {
        if (!bound) return
        bound = false
        binder = null
        try {
            context.unbindService(this)
        } catch (error: Exception) {
            Log.e(TAG, "Projection service unbind failed: $component", error)
        }
    }

    fun read(): Boolean? {
        val current = binder ?: return null
        return try {
            readConnected(current)
        } catch (error: Exception) {
            Log.e(TAG, "Unable to read projection status: $component", error)
            null
        }
    }

    override fun onServiceConnected(
        name: ComponentName?,
        service: IBinder?,
    ) {
        binder = service
        onConnected?.invoke()
    }

    override fun onServiceDisconnected(name: ComponentName?) {
        binder = null
    }

    private companion object {
        const val TAG = "CoonProjection"
    }
}
