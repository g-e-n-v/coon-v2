package app.coon.core.designsystem

import android.view.View
import android.view.View.OnAttachStateChangeListener

/**
 * Bus bảng màu của process: view tự đăng ký repaint qua [observeTheme] lúc attach,
 * [bump] đẩy bảng màu mới tới mọi view đang quan sát. Cha không forward refreshTheme
 * cho view con; bỏ một mắt repaint là lỗi compile chứ không phải vỡ lặng lẽ trên HU.
 * Khác datasource chế độ hiển thị của xe (SystemThemeDataSource): đây chỉ là
 * kênh repaint palette theo cấu hình Android (ADR-0019), không lưu hay suy diễn mode.
 */
object ThemeSource {
    private val repaints = LinkedHashMap<View, (CoonTokens) -> Unit>()

    /** Gọi sau khi cấu hình hệ thống đã cập nhật; mọi view đang quan sát repaint với [tokens]. */
    fun bump(tokens: CoonTokens) {
        if (repaints.isEmpty()) return
        repaints.values.toList().forEach { it(tokens) }
    }

    internal fun add(
        view: View,
        repaint: (CoonTokens) -> Unit,
    ) {
        repaints[view] = repaint
    }

    internal fun remove(view: View) {
        repaints.remove(view)
    }
}

/** Đăng ký repaint bảng màu; tự thêm khi attach, tự gỡ khi detach, repaint một lần ngay khi đang attach. */
fun View.observeTheme(repaint: (CoonTokens) -> Unit) {
    if (isAttachedToWindow) {
        ThemeSource.add(this, repaint)
        repaint(coonTokens(context))
    }
    addOnAttachStateChangeListener(
        object : OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) {
                ThemeSource.add(view, repaint)
                repaint(coonTokens(view.context))
            }

            override fun onViewDetachedFromWindow(view: View) {
                ThemeSource.remove(view)
            }
        },
    )
}
