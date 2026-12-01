package app.coon.feature.apps.ui

import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import app.coon.R
import app.coon.core.designsystem.coonTokens
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

private const val ICON_TAG = "apps.icon"

/** Nạp icon app theo package trên executor, cache trong bộ nhớ, gán vào ImageView trên main thread. */
class AppIcons(
    private val load: (String) -> Drawable?,
) {
    private val dispatch: (() -> Unit) -> Unit = Handler(Looper.getMainLooper()).let { handler -> { action -> handler.post(action) } }
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val cache = HashMap<String, Drawable?>()
    private val pending = HashMap<String, ImageView>()
    private val inFlight = HashSet<Pair<String, Int>>()
    private val epochs = HashMap<String, Int>()

    fun bind(
        packageName: String,
        target: ImageView,
    ) {
        target.tag = ICON_TAG to packageName
        if (cache.containsKey(packageName)) {
            show(target, cache[packageName])
            return
        }
        show(target, null)
        pending[packageName] = target
        val epoch = epochs[packageName] ?: 0
        if (!inFlight.add(packageName to epoch)) return
        executor.execute {
            val drawable = runCatching { load(packageName) }.getOrNull()
            dispatch {
                inFlight.remove(packageName to epoch)
                if ((epochs[packageName] ?: 0) != epoch) return@dispatch
                cache[packageName] = drawable
                val current = pending.remove(packageName)
                if (current != null && current.tag == (ICON_TAG to packageName)) show(current, drawable)
            }
        }
    }

    fun invalidate(packageName: String) {
        cache.remove(packageName)
        pending.remove(packageName)
        epochs[packageName] = (epochs[packageName] ?: 0) + 1
    }

    fun clear() {
        cache.clear()
        pending.clear()
        inFlight.clear()
        epochs.clear()
    }

    fun destroy() {
        executor.shutdownNow()
        clear()
    }

    private fun show(
        target: ImageView,
        drawable: Drawable?,
    ) {
        if (drawable == null) {
            target.setImageResource(R.drawable.ic_rail_apps_linear)
            target.imageTintList = ColorStateList.valueOf(coonTokens(target.context).faintInk)
        } else {
            target.imageTintList = null
            target.setImageDrawable(drawable)
        }
    }
}
