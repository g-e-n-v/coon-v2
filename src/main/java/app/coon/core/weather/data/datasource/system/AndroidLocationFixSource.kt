package app.coon.core.weather.data.datasource.system

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import java.util.concurrent.atomic.AtomicBoolean

class AndroidLocationFixSource(
    context: Context,
) : LocationFixSource {
    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    @Suppress("MagicNumber", "ReturnCount")
    override fun requestFreshFix(
        waitMillis: Long,
        onResult: (LocationFix?) -> Unit,
    ): () -> Unit {
        if (!granted()) {
            onResult(null)
            return NOOP
        }
        val startedAt = System.currentTimeMillis()
        val main = Handler(Looper.getMainLooper())
        val settled = AtomicBoolean(false)
        lateinit var listener: LocationListener
        lateinit var timeout: Runnable

        fun settle(deliver: () -> Unit) {
            if (!settled.compareAndSet(false, true)) return
            try {
                manager.removeUpdates(listener)
            } catch (_: SecurityException) {
                // Quyền có thể bị thu hồi giữa chừng (ADR-0022: degrade).
            }
            main.removeCallbacks(timeout)
            deliver()
        }

        timeout = Runnable { settle { onResult(null) } }

        listener =
            object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    // Chỉ nhận fix sinh sau lúc mở chu kỳ; bản last-known phát ngay khi đăng ký bị loại.
                    if (location.time >= startedAt) {
                        settle { onResult(LocationFix(location.latitude, location.longitude, location.time)) }
                    }
                }

                override fun onStatusChanged(
                    provider: String?,
                    status: Int,
                    extras: Bundle?,
                ) {
                    // Không dùng: chỉ chờ fix mới.
                }

                override fun onProviderEnabled(provider: String) {
                    // Không theo dõi trạng thái provider.
                }

                override fun onProviderDisabled(provider: String) {
                    // Không theo dõi trạng thái provider.
                }
            }

        var registered = 0
        PROVIDERS.forEach { provider ->
            try {
                manager.requestLocationUpdates(provider, MIN_INTERVAL_MILLIS, MIN_DISTANCE_METERS, listener, Looper.getMainLooper())
                registered++
            } catch (_: SecurityException) {
                // Provider không khả dụng sau thu hồi quyền.
            } catch (_: IllegalArgumentException) {
                // Provider không tồn tại trên firmware này.
            }
        }
        if (registered == 0) {
            settled.set(true)
            onResult(null)
            return NOOP
        }
        main.postDelayed(timeout, waitMillis)
        return { settle {} }
    }

    private fun granted(): Boolean =
        appContext.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    companion object {
        private val PROVIDERS = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        private const val MIN_INTERVAL_MILLIS = 0L
        private const val MIN_DISTANCE_METERS = 0f
        private val NOOP: () -> Unit = {}
    }
}
