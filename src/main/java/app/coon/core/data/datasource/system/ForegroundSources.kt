package app.coon.core.data.datasource.system

/**
 * Registry các nguồn process-lifetime (ADR-0025): source tự đăng ký khi khởi tạo,
 * teardown tập trung gọi [releaseAll] duyệt một vòng thay vì liệt kê từng source tay.
 */
class ForegroundSources {
    private val sources = mutableSetOf<ForegroundSource<*, *>>()

    internal fun register(source: ForegroundSource<*, *>) {
        sources += source
    }

    internal fun unregister(source: ForegroundSource<*, *>) {
        sources -= source
    }

    fun releaseAll() {
        for (source in sources.toList()) source.release()
    }
}
