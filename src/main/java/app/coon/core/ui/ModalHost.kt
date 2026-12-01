package app.coon.core.ui

import android.view.View

/** Host gắn overlay toàn màn hình (phủ cả rail + status bar + vùng dock) cho modal của từng feature. */
interface ModalHost {
    fun attach(view: View)

    fun detach(view: View)
}
