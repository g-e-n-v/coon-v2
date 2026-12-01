package app.coon.feature.settings.ui

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import app.coon.R
import java.util.concurrent.Executors

internal const val WHEEL_WIDTH = 576

internal const val WHEEL_HEIGHT = 480

/**
 * Ảnh vô lăng cho panel Steering: decode nền qua executor riêng, cache một
 * bản bitmap toàn process. Threading giấu sau interface một method `load`.
 */
internal object WheelAsset {
    @Volatile
    private var bitmap: Bitmap? = null
    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    fun load(view: ImageView) {
        val cached = bitmap
        if (cached != null) {
            view.setImageBitmap(cached)
            return
        }
        val resources = view.resources
        executor.execute {
            val decoded = bitmap ?: decode(resources)?.also { bitmap = it }
            main.post { decoded?.let(view::setImageBitmap) }
        }
    }

    private fun decode(resources: Resources): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(resources, R.drawable.coolray_wheel, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= WHEEL_WIDTH && bounds.outHeight / (sample * 2) >= WHEEL_HEIGHT) {
            sample *= 2
        }
        return BitmapFactory.decodeResource(
            resources,
            R.drawable.coolray_wheel,
            BitmapFactory.Options().apply { inSampleSize = sample },
        )
    }
}
