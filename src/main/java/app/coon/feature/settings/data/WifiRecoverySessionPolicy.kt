package app.coon.feature.settings.data

class WifiRecoverySessionPolicy {
    enum class Signal { BOOT, ACTIVE, INACTIVE }

    enum class Effect { NONE, START, CANCEL }

    data class State(
        val bootCount: Int,
        val active: Boolean,
        val startElapsedMs: Long,
        val completed: Boolean = false,
        val attempts: Int = 0,
        val lastRequestElapsedMs: Long = -1,
    ) {
        init {
            require(bootCount >= 0)
            require(startElapsedMs >= 0)
            require(attempts in 0..WifiBootEnabler.RETRY_DELAYS_MS.size + 1)
            require(lastRequestElapsedMs == -1L && attempts == 0 || lastRequestElapsedMs >= startElapsedMs && attempts > 0)
        }
    }

    data class Decision(
        val state: State,
        val effect: Effect,
    )

    fun transition(
        state: State?,
        signal: Signal,
        bootCount: Int,
        receivedElapsedMs: Long,
    ): Decision {
        require(bootCount >= 0)
        require(receivedElapsedMs >= 0)
        val current = state?.takeIf { it.bootCount == bootCount }
        return when {
            signal == Signal.INACTIVE ->
                Decision(
                    current?.copy(active = false) ?: State(bootCount, false, receivedElapsedMs),
                    Effect.CANCEL,
                )
            current != null && receivedElapsedMs < current.startElapsedMs -> Decision(current, Effect.CANCEL)
            current == null || !current.active || receivedElapsedMs - current.startElapsedMs >= WifiBootEnabler.BOOT_WINDOW_MS ->
                Decision(State(bootCount, true, receivedElapsedMs), Effect.START)
            else -> Decision(current, Effect.NONE)
        }
    }
}
