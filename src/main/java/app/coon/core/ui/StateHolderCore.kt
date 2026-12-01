package app.coon.core.ui

abstract class StateHolderCore<S>(
    private val defaultState: () -> S,
) {
    var state: S = defaultState()
        private set

    protected var active = false
        private set

    protected var destroyed = false
        private set

    protected var generation = 0
        private set

    private val listeners = linkedSetOf<(S) -> Unit>()
    private var cleanups: List<() -> Unit> = emptyList()

    fun observeState(listener: (S) -> Unit): () -> Unit {
        if (destroyed) return {}
        listeners += listener
        listener(state)
        return { listeners -= listener }
    }

    @Suppress("TooGenericExceptionCaught") // Roll back ownership, then preserve the integration failure.
    fun start() {
        if (active || destroyed) return
        active = true
        val token = ++generation
        try {
            register(token)
        } catch (error: Exception) {
            if (generation == token) stop()
            throw error
        }
        if (!isCurrent(token)) releaseCleanups()
    }

    fun stop() {
        if (!active) return
        active = false
        generation++
        onStop()
        listeners.clear()
        releaseCleanups()
    }

    fun destroy() {
        if (destroyed) return
        destroyed = true
        stop()
        state = defaultState()
        onDestroy()
    }

    protected abstract fun register(token: Int)

    protected open fun onStop() {}

    protected open fun onDestroy() {}

    protected fun track(cleanup: () -> Unit) {
        cleanups += cleanup
    }

    protected val isActive: Boolean
        get() = active && !destroyed

    protected fun isCurrent(token: Int): Boolean = active && !destroyed && generation == token

    protected fun publish(value: S) {
        if (state == value) return
        state = value
        val token = generation
        for (listener in listeners.toList()) {
            if (!isCurrent(token)) break
            if (listener in listeners) listener(value)
        }
    }

    private fun releaseCleanups() {
        val pending = cleanups
        cleanups = emptyList()
        for (cleanup in pending.asReversed()) cleanup()
    }
}
