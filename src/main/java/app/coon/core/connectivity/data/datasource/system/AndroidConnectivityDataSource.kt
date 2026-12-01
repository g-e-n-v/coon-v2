@file:Suppress("DEPRECATION")

package app.coon.core.connectivity.data.datasource.system

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import android.util.Log
import app.coon.core.connectivity.domain.ConnectivityState
import app.coon.core.connectivity.domain.bluetoothState
import app.coon.core.connectivity.domain.wifiState
import app.coon.core.data.datasource.system.ForegroundSource
import app.coon.core.data.datasource.system.ForegroundSources
import app.coon.core.data.datasource.system.systemSessionRuntime

class AndroidConnectivityDataSource(
    context: Context,
    sources: ForegroundSources,
) : ConnectivityDataSource {
    private val appContext = context.applicationContext
    private val source =
        ForegroundSource<ConnectivityState, ConnectivitySession>(sources) { publish ->
            ConnectivitySession(appContext) { value -> publish(value) }.also { it.start() }
        }

    override fun observe(listener: (ConnectivityState) -> Unit): () -> Unit = source.observe(listener)

    override fun refresh() = source.withSession { it.refresh() }
}

private class ConnectivitySession(
    private val context: Context,
    listener: (ConnectivityState) -> Unit,
) : AutoCloseable {
    private val isConnected by lazy { BluetoothDevice::class.java.getMethod("isConnected") }
    private val runtime = systemSessionRuntime()
    private var registered = false
    private val refresh =
        ConnectivityRefresh(
            execute = { runtime.dispatch(it) },
            dispatch = { runtime.post(it) },
            read = ::read,
            publish = listener,
        )
    private val receiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) = refresh()
        }

    fun start() {
        val filter =
            IntentFilter().apply {
                addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
                addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
                addAction(WifiManager.SUPPLICANT_STATE_CHANGED_ACTION)
                addAction(WifiManager.SUPPLICANT_CONNECTION_CHANGE_ACTION)
                addAction(WifiManager.NETWORK_IDS_CHANGED_ACTION)
                addAction("android.net.wifi.LINK_CONFIGURATION_CHANGED")
                addAction(ConnectivityManager.CONNECTIVITY_ACTION)
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                addAction(BluetoothDevice.ACTION_NAME_CHANGED)
                addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
                addAction(LocationManager.MODE_CHANGED_ACTION)
                addAction(LocationManager.PROVIDERS_CHANGED_ACTION)
            }
        try {
            context.registerReceiver(receiver, filter)
            registered = true
        } catch (error: Exception) {
            Log.e(TAG, "Connectivity broadcast registration failed", error)
        }
        refresh()
    }

    fun refresh() = refresh.refresh()

    override fun close() {
        refresh.close()
        runtime.close {}
        if (registered) {
            registered = false
            try {
                context.unregisterReceiver(receiver)
            } catch (error: Exception) {
                Log.e(TAG, "Connectivity broadcast cleanup failed", error)
            }
        }
    }

    // Platform-signed with shared system UID (ADR-0021), so permissions are always granted;
    // read() still try/catches each source and degrades to the previous value on rejection.
    @SuppressLint("MissingPermission")
    private fun read(previous: ConnectivityState): ConnectivityState {
        val wifi =
            try {
                val manager = context.getSystemService(WifiManager::class.java)
                val enabled = manager.isWifiEnabled
                val network =
                    context
                        .getSystemService(ConnectivityManager::class.java)
                        .getNetworkInfo(ConnectivityManager.TYPE_WIFI)
                val info = if (enabled) manager.connectionInfo else null
                val name =
                    try {
                        info?.ssid
                    } catch (error: Exception) {
                        Log.e(TAG, "Unable to read Wi-Fi name", error)
                        null
                    }
                wifiState(enabled, network?.isConnected == true, name, info?.ipAddress ?: 0)
            } catch (error: Exception) {
                Log.e(TAG, "Unable to read Wi-Fi state", error)
                previous.wifi
            }
        val bluetooth =
            try {
                val adapter = checkNotNull(context.getSystemService(BluetoothManager::class.java).adapter)
                val enabled = adapter.isEnabled
                val device =
                    if (enabled) {
                        var readFailure: Exception? = null
                        val connected =
                            adapter.bondedDevices.sortedBy { it.address }.firstOrNull {
                                try {
                                    isConnected.invoke(it) == true
                                } catch (error: Exception) {
                                    Log.e(TAG, "Unable to read bonded Bluetooth connection", error)
                                    readFailure = error
                                    false
                                }
                            }
                        if (connected == null && readFailure != null) throw checkNotNull(readFailure)
                        connected
                    } else {
                        null
                    }
                val name =
                    try {
                        device?.name
                    } catch (error: Exception) {
                        Log.e(TAG, "Unable to read connected Bluetooth name", error)
                        null
                    }
                bluetoothState(enabled, device != null, name)
            } catch (error: Exception) {
                Log.e(TAG, "Unable to read Bluetooth state", error)
                previous.bluetooth
            }
        return ConnectivityState(wifi, bluetooth)
    }

    private companion object {
        const val TAG = "CoonConnectivity"
    }
}
