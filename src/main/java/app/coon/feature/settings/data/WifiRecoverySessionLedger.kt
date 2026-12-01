package app.coon.feature.settings.data

import app.coon.feature.settings.data.WifiRecoverySessionPolicy.Signal
import app.coon.feature.settings.data.WifiRecoverySessionPolicy.State

class WifiRecoverySessionLedger(
    private val readState: () -> State?,
    private val writeState: (State) -> Boolean,
    private val elapsedRealtime: () -> Long,
    private val stopped: (bootCount: Int, startElapsedMs: Long) -> Boolean = { _, _ -> false },
) {
    private val lock = Any()
    private var loaded = false
    private var healthy = true
    private var state: State? = null

    fun receive(
        signal: Signal,
        bootCount: Int,
        receivedElapsedMs: Long,
        start: (State) -> Boolean,
        cancel: () -> Unit,
    ): WifiRecoverySessionPolicy.Decision =
        synchronized(lock) {
            load()
            if (!healthy) check(commit(WifiRecoverySessionPolicy().transition(state, signal, bootCount, receivedElapsedMs).state))
            val decision = WifiRecoverySessionPolicy().transition(state, signal, bootCount, receivedElapsedMs)
            if (decision.state != state) check(commit(decision.state))
            val begin = { next: State -> stopped(next.bootCount, next.startElapsedMs) || start(next) }
            when (decision.effect) {
                WifiRecoverySessionPolicy.Effect.START -> check(begin(decision.state))
                WifiRecoverySessionPolicy.Effect.CANCEL -> cancel()
                WifiRecoverySessionPolicy.Effect.NONE ->
                    if (decision.state.active && !decision.state.completed) check(begin(decision.state))
            }
            decision
        }

    fun snapshot(): State? =
        synchronized(lock) {
            load()
            check(healthy)
            state
        }

    fun isCurrent(
        bootCount: Int,
        startElapsedMs: Long,
    ): Boolean = synchronized(lock) { current(bootCount, startElapsedMs) != null }

    fun withCurrent(
        bootCount: Int,
        startElapsedMs: Long,
        action: () -> Boolean,
    ): Boolean =
        synchronized(lock) {
            val current = current(bootCount, startElapsedMs) ?: return false
            if (current.attempts > WifiBootEnabler.RETRY_DELAYS_MS.size) return false
            val now = elapsedRealtime()
            if (current.attempts > 0 &&
                now - current.lastRequestElapsedMs < WifiBootEnabler.RETRY_DELAYS_MS[current.attempts - 1]
            ) {
                return false
            }
            if (!commit(current.copy(attempts = current.attempts + 1, lastRequestElapsedMs = now))) return false
            if (current(bootCount, startElapsedMs) == null) return false
            action()
        }

    fun complete(
        bootCount: Int,
        startElapsedMs: Long,
        authorized: () -> Boolean = { true },
    ): Boolean =
        synchronized(lock) {
            load()
            val current = state ?: return false
            if (!healthy || !current.active) return false
            if (current.bootCount != bootCount || current.startElapsedMs != startElapsedMs) return false
            authorized() && (current.completed || commit(current.copy(completed = true)))
        }

    private fun current(
        bootCount: Int,
        startElapsedMs: Long,
    ): State? {
        load()
        return state?.takeIf {
            healthy &&
                it.active &&
                !it.completed &&
                !stopped(it.bootCount, it.startElapsedMs) &&
                it.bootCount == bootCount &&
                it.startElapsedMs == startElapsedMs &&
                elapsedRealtime() - it.startElapsedMs in 0 until WifiBootEnabler.BOOT_WINDOW_MS &&
                (
                    it.attempts <= WifiBootEnabler.RETRY_DELAYS_MS.size ||
                        elapsedRealtime() - it.lastRequestElapsedMs < WifiBootEnabler.FINAL_CONFIRMATION_GRACE_MS
                )
        }
    }

    private fun load() {
        if (loaded) return
        state = readState()
        loaded = true
    }

    private fun commit(next: State): Boolean {
        healthy = false
        if (!writeState(next)) return false
        state = next
        healthy = true
        return true
    }
}
