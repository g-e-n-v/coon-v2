package app.coon.core.vehicle

import app.coon.core.data.datasource.system.SessionRuntime

/**
 * Session bọc một policy chạy trên runtime của vòng foreground xe: mọi thao tác vào worker
 * qua `dispatch`, close qua `dispatchCleanup` (ADR-0026).
 */
class VehicleRuntimeSession(
    private val runtime: SessionRuntime,
    onStart: () -> Unit,
    onClose: () -> Unit,
) : AutoCloseable {
    private val startAction = onStart
    private val closeAction = onClose

    init {
        runtime.dispatch(startAction)
    }

    override fun close() {
        runtime.dispatchCleanup(closeAction)
    }
}

/**
 * Shell chung của nguồn xe theo vòng foreground (ADR-0025/0026): `observe()` multicast +
 * phát lại snapshot gần nhất; observer đầu tiên cắm gate `VehicleSessionOwner`, observer cuối
 * chỉ gỡ gate (identity + snapshot sống theo process). Resources thay đổi thì đóng session cũ
 * và mở vòng mới; stop phát trạng thái reset — không replay dữ liệu xe cũ như số hiện tại.
 */
class VehicleForegroundSource<S : Any, T : AutoCloseable>(
    private val owner: VehicleSessionOwner,
    private val reset: () -> S,
    private val publishOnReset: Boolean,
    private val startSession: (resources: VehicleSessionResources, onPublish: (S) -> Unit) -> T,
) {
    private var resources: VehicleSessionResources? = null
    private var session: T? = null
    private var snapshot: S? = reset()
    private var detach: (() -> Unit)? = null
    private val listeners = mutableListOf<(S) -> Unit>()
    private val onResources: (VehicleSessionResources?) -> Unit = ::acceptResources

    fun observe(listener: (S) -> Unit): () -> Unit {
        listeners += listener
        snapshot?.let(listener)
        if (detach == null) detach = owner.observe(onResources)
        return {
            listeners -= listener
            if (listeners.isEmpty()) {
                detach?.invoke()
                detach = null
            }
        }
    }

    fun current(): S? = snapshot

    fun activeSession(): T? = session

    fun withSession(action: (T) -> Unit) {
        session?.let(action)
    }

    fun publish(value: S) {
        snapshot = value
        for (listener in listeners.toList()) {
            if (snapshot !== value) break
            if (listener in listeners) listener(value)
        }
    }

    private fun acceptResources(next: VehicleSessionResources?) {
        if (resources === next) return
        session?.close()
        session = null
        resources = next
        snapshot = reset()
        if (publishOnReset) publish(snapshot!!)
        if (next == null || resources !== next) return
        val current = next
        session = startSession(current) { value -> if (resources === current) publish(value) }
    }
}
