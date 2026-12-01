package app.coon.feature.apps.ui

import app.coon.core.data.ForegroundWork

/**
 * Seam nội bộ giữa AppsStateHolder và các flow (APK, truy cập): flow đọc/ghi slice của mình
 * trên Content qua holder, mọi callback so vòng đời holder trước khi chạm state.
 */
internal interface AppsFlowHost {
    /** Holder đang sống: đã start, chưa stop/destroy. */
    val flowActive: Boolean

    /** Content hiện tại; null khi Loading/Error. */
    fun flowContent(): AppsUiState.Content?

    /** Generation hiện hành của holder; callback capture giá trị này để so về sau. */
    fun flowGeneration(): Int

    fun flowCurrent(lifecycle: Int): Boolean

    fun flowPublish(content: AppsUiState.Content)
}

/**
 * Cặp work + revision của một flow foreground: mỗi nhánh mới bump revision, callback chỉ
 * tiếp tục khi vòng đời holder còn hiện hành và revision chưa bị nhánh mới hơn vượt.
 */
internal class FlowGuard(
    private val isCurrent: (Int) -> Boolean,
) {
    private var work: ForegroundWork? = null

    var revision = 0
        private set

    /** Mở nhánh thay thế: hủy work cũ rồi bump revision. */
    fun restart(): Int {
        work?.cancel()
        work = null
        return ++revision
    }

    /** Bump revision mà không đụng work — vô hiệu callback của nhánh cũ. */
    fun bump(): Int = ++revision

    fun track(work: ForegroundWork) {
        this.work = work
    }

    fun release() {
        work = null
    }

    fun live(lifecycle: Int): Boolean = isCurrent(lifecycle)

    fun live(
        lifecycle: Int,
        revision: Int,
    ): Boolean = isCurrent(lifecycle) && revision == this.revision

    fun cancel() {
        work?.cancel()
        work = null
    }
}
