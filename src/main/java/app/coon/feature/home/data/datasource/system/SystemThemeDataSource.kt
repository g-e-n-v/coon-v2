package app.coon.feature.home.data.datasource.system

import android.os.SystemClock
import app.coon.core.data.datasource.system.SessionRuntime
import app.coon.core.vehicle.VehicleForegroundSource
import app.coon.core.vehicle.VehicleLink
import app.coon.core.vehicle.VehicleSessionOwner
import app.coon.feature.home.domain.ThemeMode

data class SystemThemeState(
    val mode: ThemeMode? = null,
    val changing: Boolean = false,
)

interface SystemThemeDataSource {
    fun observe(listener: (SystemThemeState) -> Unit): () -> Unit

    fun cycleMode()
}

class AndroidSystemThemeDataSource(
    owner: VehicleSessionOwner,
    now: () -> Long = SystemClock::elapsedRealtime,
) : SystemThemeDataSource {
    private val source =
        VehicleForegroundSource<SystemThemeState, ThemeSession>(
            owner,
            reset = { SystemThemeState() },
            publishOnReset = true,
            startSession = { res, publish ->
                ThemeSession(res.runtime, res.link, now) { state -> publish(state) }.also { it.start() }
            },
        )

    override fun observe(listener: (SystemThemeState) -> Unit): () -> Unit = source.observe(listener)

    override fun cycleMode() {
        val session = source.activeSession() ?: return
        if (!session.isLive) return
        val current = source.current() ?: return
        if (current.mode == null || current.changing) return
        source.publish(current.copy(changing = true))
        session.cycle()
    }
}

internal const val THEME_PROPERTY = 538247424
internal const val THEME_AREA = 0
internal const val THEME_LIGHT = 538247425
internal const val THEME_DARK = 538247426
internal const val THEME_AUTO = 538247429
internal const val THEME_RAW_PROPERTY = 557875221

internal fun themeModeFromSystem(value: Int): ThemeMode =
    when (value) {
        THEME_LIGHT -> ThemeMode.LIGHT
        THEME_DARK -> ThemeMode.DARK
        THEME_AUTO -> ThemeMode.AUTO
        else -> error("Unexpected Flyme selected theme enum: $value")
    }

private fun ThemeMode.systemValue(): Int =
    when (this) {
        ThemeMode.LIGHT -> THEME_LIGHT
        ThemeMode.DARK -> THEME_DARK
        ThemeMode.AUTO -> THEME_AUTO
    }

internal interface ThemeConnection {
    fun open(
        connected: () -> Unit,
        changed: () -> Unit,
        disconnected: () -> Unit,
        failed: (Throwable) -> Unit,
    )

    fun read(): Int

    fun write(value: Int)

    fun close()
}

/**
 * Xác nhận ghi bất đồng bộ: write → poll readback tới khi khớp. Reconnect/timeout của
 * Car thuộc VehicleLinkCore — policy chỉ điều phối cycle và xác nhận.
 */
internal class ThemePolicy(
    private val connection: ThemeConnection,
    private val schedule: (Long, () -> Unit) -> Unit,
    private val publish: (ThemeMode) -> Unit,
    private val failure: (Throwable) -> Unit,
    private val active: () -> Boolean = { true },
    private val now: () -> Long = SystemClock::elapsedRealtime,
) {
    private var closed = false
    private var connected = false
    private var target: Int? = null
    private var previous: ThemeMode? = null
    private var confirmation = 0
    private var deadline = 0L

    fun start() = guarded { subscribe() }

    fun cycle() =
        guarded {
            if (target == null && previous != null) {
                check(connected) { "Flyme CarService disconnected during theme change" }
                writeNext()
            }
        }

    fun close() {
        if (closed) return
        closed = true
        connection.close()
    }

    private fun subscribe() {
        connection.open(
            connected = {
                if (running) {
                    guarded {
                        connected = true
                        val value = connection.read()
                        if (running) {
                            accept(value)
                        }
                    }
                }
            },
            changed = { if (running && connected) guarded { refresh() } },
            disconnected = {
                if (running) {
                    guarded {
                        connected = false
                        check(target == null) { "Flyme CarService disconnected during theme change" }
                    }
                }
            },
            failed = { if (running) guarded { throw it } },
        )
    }

    private fun writeNext() {
        if (!running) return
        val value = connection.read()
        if (running) {
            val current = themeModeFromSystem(value)
            val next = current.next().systemValue()
            target = next
            if (running) {
                connection.write(next)
                if (running) {
                    deadline = now() + CONFIRMATION_TIMEOUT_MS
                    poll(++confirmation)
                }
            }
        }
    }

    private fun poll(request: Int) {
        schedule(minOf(CONFIRMATION_INTERVAL_MS, deadline - now()).coerceAtLeast(0)) {
            if (running && confirmation == request && target != null) {
                guarded {
                    refresh()
                    if (running && target != null && confirmation == request) poll(request)
                }
            }
        }
    }

    private fun checkDeadline() {
        check(target == null || now() < deadline) { "Flyme theme change was not confirmed: target=$target" }
    }

    private fun refresh() {
        checkDeadline()
        val value = connection.read()
        if (!running) return
        checkDeadline()
        themeModeFromSystem(value)
        if (target == null) {
            accept(value)
        } else if (value == target) {
            target = null
            confirmation++
            accept(value, force = true)
        }
    }

    private fun accept(
        value: Int,
        force: Boolean = false,
    ) {
        if (!running) return
        val mode = themeModeFromSystem(value)
        if (previous != mode || force) {
            previous = mode
            publish(mode)
        }
    }

    private val running: Boolean
        get() = !closed && active()

    private inline fun guarded(action: () -> Unit) {
        if (!running) return
        try {
            action()
        } catch (error: Exception) {
            if (!running) return
            try {
                close()
            } catch (cleanup: Exception) {
                error.addSuppressed(cleanup)
            }
            failure(error)
        }
    }

    private companion object {
        const val CONFIRMATION_INTERVAL_MS = 100L
        const val CONFIRMATION_TIMEOUT_MS = 3_000L
    }
}

private class ThemeSession(
    private val runtime: SessionRuntime,
    link: VehicleLink,
    now: () -> Long,
    listener: (SystemThemeState) -> Unit,
) : AutoCloseable {
    private var request = 0
    private var workerRequest = 0
    private val policy =
        ThemePolicy(
            connection = CarThemeConnection(link),
            schedule = { delay, action -> runtime.schedule(delay, action) },
            publish = { mode ->
                val completed = workerRequest
                runtime.post {
                    if (request == completed) listener(SystemThemeState(mode))
                }
            },
            failure = { error -> runtime.post { throw error } },
            active = runtime::isActive,
            now = now,
        )

    val isLive: Boolean
        get() = runtime.isActive

    fun start() = runtime.dispatch { policy.start() }

    fun cycle() {
        val current = ++request
        runtime.dispatch {
            workerRequest = current
            policy.cycle()
        }
    }

    override fun close() {
        runtime.dispatchCleanup { policy.close() }
    }
}
