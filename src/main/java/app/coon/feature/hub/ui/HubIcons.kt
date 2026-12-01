package app.coon.feature.hub.ui

import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import app.coon.R
import app.coon.core.data.ForegroundWork
import app.coon.core.designsystem.coonTokens
import app.coon.feature.hub.data.HubRepository
import app.coon.feature.hub.domain.HubIconIdentity
import java.util.concurrent.Executors

private const val MAX_ICON_EDGE = 4096
private const val DECODE_EDGE = 112

class HubIcons(
    repository: HubRepository,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val decoder = Executors.newSingleThreadExecutor()
    private val owner =
        HubIconOwner<Bitmap>(
            load = { identity, complete ->
                var dropped = false
                var decode: java.util.concurrent.Future<*>? = null
                val download =
                    repository.loadIcon(identity) { result ->
                        if (!dropped) {
                            val file = result.getOrNull()
                            if (file == null) {
                                complete(null)
                            } else {
                                decode =
                                    decoder.submit {
                                        val bitmap = runCatching { decode(file.path) }.getOrNull()
                                        handler.post { if (!dropped) complete(bitmap) }
                                    }
                            }
                        }
                    }
                object : ForegroundWork() {
                    override fun cancel() {
                        super.cancel()
                        dropped = true
                        download.cancel()
                        decode?.cancel(true)
                    }
                }
            },
            sizeOf = { it.byteCount },
        )

    fun start() = owner.start()

    fun stop() = owner.stop()

    fun destroy() {
        owner.clear()
        decoder.shutdownNow()
    }

    fun bind(
        identity: HubIconIdentity,
        target: ImageView,
        retry: Boolean = false,
        onBitmap: () -> Unit = {},
    ) = owner.bind(target, identity, retry) { show(target, it, onBitmap) }

    fun replace(
        old: ImageView,
        target: ImageView,
    ) = owner.replace(old, target) { show(target, it) {} }

    fun unbind(target: ImageView) = owner.unbind(target)

    private fun show(
        target: ImageView,
        bitmap: Bitmap?,
        onBitmap: () -> Unit,
    ) {
        if (bitmap == null) {
            target.setImageResource(R.drawable.hub_box_linear)
            target.imageTintList = ColorStateList.valueOf(coonTokens(target.context).mutedInk)
        } else {
            target.imageTintList = null
            target.setImageBitmap(bitmap)
            onBitmap()
        }
    }

    private fun decode(path: String): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth !in 1..MAX_ICON_EDGE || bounds.outHeight !in 1..MAX_ICON_EDGE) return null
        var sample = 1
        while (bounds.outWidth / sample > DECODE_EDGE || bounds.outHeight / sample > DECODE_EDGE) sample *= 2
        return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}
