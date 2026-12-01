package app.coon.core.weather.data

import android.util.Log
import app.coon.core.connectivity.data.datasource.system.ConnectivityDataSource
import app.coon.core.connectivity.domain.ConnectionStatus
import app.coon.core.data.datasource.system.ForegroundSource
import app.coon.core.data.datasource.system.ForegroundSources
import app.coon.core.data.datasource.system.SessionRuntime
import app.coon.core.data.datasource.system.systemSessionRuntime
import app.coon.core.weather.data.datasource.local.WeatherLocalStore
import app.coon.core.weather.data.datasource.remote.WeatherRemote
import app.coon.core.weather.data.datasource.system.LocationFix
import app.coon.core.weather.data.datasource.system.LocationFixSource
import app.coon.core.weather.domain.WeatherRecord

interface WeatherRepository {
    fun observe(listener: (WeatherRecord?) -> Unit): () -> Unit

    fun release()
}

/**
 * Một vòng foreground (ADR-0027): observe đầu tiên mở cycle — đọc Snapshot đĩa, nghe Wi-Fi,
 * fetch khi connected edge / nhịp [refreshMillis]; release đóng hết tài nguyên, giữ record in-memory.
 */
class WeatherRepositoryImpl(
    private val connectivity: ConnectivityDataSource,
    private val location: LocationFixSource,
    private val remote: WeatherRemote,
    private val local: WeatherLocalStore,
    private val sources: ForegroundSources = ForegroundSources(),
    private val refreshMillis: Long = REFRESH_MILLIS,
    private val fixWaitMillis: Long = FIX_WAIT_MILLIS,
    private val now: () -> Long = System::currentTimeMillis,
    private val runtimeFactory: () -> SessionRuntime = ::systemSessionRuntime,
    private val diagnostic: (String) -> Unit = { Log.i(TAG, it) },
) : WeatherRepository {
    private val source =
        ForegroundSource<WeatherRecord, WeatherCycle>(sources) { publish -> WeatherCycle(publish) }

    override fun observe(listener: (WeatherRecord?) -> Unit): () -> Unit = source.observe(listener)

    override fun release() = source.release()

    private inner class WeatherCycle(
        private val publish: (WeatherRecord) -> Unit,
    ) : AutoCloseable {
        private val runtime = runtimeFactory()
        private var detachConnectivity: (() -> Unit)? = null
        private var cancelFix: (() -> Unit)? = null
        private var cancelTick: (() -> Unit)? = null
        private var fetching = false
        private var wifiKnown = false
        private var wifiConnected = false

        init {
            runtime.dispatch {
                val stored = local.load()
                if (stored != null) {
                    runtime.post {
                        if (source.current() == null) {
                            publish(stored)
                        }
                    }
                }
            }
            detachConnectivity =
                connectivity.observe { state ->
                    onConnectivity(state.wifi.status == ConnectionStatus.CONNECTED)
                }
        }

        override fun close() {
            detachConnectivity?.invoke()
            detachConnectivity = null
            cancelFix?.invoke()
            cancelFix = null
            cancelTick?.invoke()
            cancelTick = null
            runtime.close {}
        }

        private fun onConnectivity(connected: Boolean) {
            val triggers = connected && (!wifiKnown || !wifiConnected)
            wifiKnown = true
            wifiConnected = connected
            if (triggers) startFetch()
        }

        private fun startFetch() {
            if (fetching || !runtime.isActive) return
            fetching = true
            cancelTick?.invoke()
            cancelTick =
                runtime.schedule(refreshMillis) {
                    cancelTick = null
                    if (wifiConnected) startFetch()
                }
            diagnostic("weather cycle: fetching (waiting for fresh fix)")
            cancelFix = location.requestFreshFix(fixWaitMillis, ::onFix)
        }

        private fun onFix(fix: LocationFix?) {
            cancelFix = null
            if (fix == null) {
                fetching = false
                diagnostic("weather cycle: no fresh fix, cycle skipped")
                return
            }
            runtime.dispatch {
                val parsed = remote.fetch(fix.latitude, fix.longitude)
                val record =
                    parsed?.let {
                        WeatherRecord(
                            snapshot = it.snapshot,
                            fetchedAtMillis = now(),
                            observedAtMillis = it.observedAtMillis,
                            latitude = fix.latitude,
                            longitude = fix.longitude,
                        ).also(local::save)
                    }
                runtime.post {
                    fetching = false
                    if (record != null) {
                        publish(record)
                    }
                }
            }
        }
    }

    companion object {
        const val REFRESH_MILLIS = 15 * 60_000L
        const val FIX_WAIT_MILLIS = 60_000L
        private const val TAG = "CoonWeather"
    }
}
