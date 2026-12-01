package app.coon.core.ui

internal class SessionLifecycle(
    private val stages: List<Pair<() -> Unit, () -> Unit>>,
) {
    var active = false
        private set
    private var destroyed = false
    private var generation = 0

    @Suppress("TooGenericExceptionCaught") // Roll back ownership, then preserve the integration failure.
    fun start() {
        if (active || destroyed) return
        active = true
        val token = ++generation
        try {
            for ((stageStart, _) in stages) {
                if (!isCurrent(token)) return
                stageStart()
            }
        } catch (error: Exception) {
            if (generation == token) stop()
            throw error
        }
    }

    @Suppress("TooGenericExceptionCaught") // Mọi stage đều phải chạy stop; lỗi đầu tiên vẫn phát lên kèm suppressed.
    fun stop() {
        if (!active) return
        active = false
        generation++
        var first: Exception? = null
        for ((_, stageStop) in stages.asReversed()) {
            try {
                stageStop()
            } catch (error: Exception) {
                val current = first
                if (current == null) first = error else current.addSuppressed(error)
            }
        }
        first?.let { throw it }
    }

    fun destroy() {
        destroyed = true
        stop()
    }

    private fun isCurrent(token: Int): Boolean = active && !destroyed && generation == token
}
