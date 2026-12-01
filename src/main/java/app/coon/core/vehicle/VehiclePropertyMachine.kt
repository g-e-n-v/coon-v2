package app.coon.core.vehicle

/**
 * Business rule của một nhóm điều khiển Car-property (Điều hòa, Điều khiển xe): mapping
 * source (property, area) ↔ key, ngữ nghĩa reading, dựng state. Máy giữ mọi cơ chế
 * pending/settle/generation (ADR-0028: hợp đồng pending/settle chung).
 */
internal interface VehiclePropertyPolicy<K> {
    val specs: List<VehiclePropertySpec>
    val timeoutMs: Long

    /** Arm settle cả khi SET lỗi (Điều hòa arm vô điều kiện) hay chỉ khi SET thành công (Điều khiển xe). */
    val armOnWriteFailure: Boolean

    /** Điều khiển xe chỉ arm settle khi key còn pending tại lúc SET trả về. */
    val requirePendingToArm: Boolean

    fun keysOf(source: Pair<Int, Int>): Set<K>

    /** Xử lý một reading; trả true khi máy cần publish state. */
    fun onReading(
        machine: VehiclePropertyMachine<K>,
        reading: VehicleReading,
    ): Boolean

    fun publish(machine: VehiclePropertyMachine<K>)
}

/**
 * Máy trạng thái chung của nhóm điều khiển Car-property (ADR-0026/0028): lifecycle
 * generation token, giá trị/theo dõi status theo (property, area), pending/settle/confirm,
 * ghi SET trên worker với guard token. Timeout settle: đọc lại một lần rồi nhả pending,
 * không SET rollback.
 */
@Suppress("TooManyFunctions") // Một máy pending/settle/confirm: các thao tác là một hợp đồng duy nhất.
internal class VehiclePropertyMachine<K>(
    private val link: VehicleLink,
    private val dispatch: (() -> Unit) -> Unit,
    private val schedule: (Long, () -> Unit) -> (() -> Unit),
    private val diagnostic: (String) -> Unit,
    private val policy: VehiclePropertyPolicy<K>,
) {
    private var active = false
    private var generation = 0
    private var connected = false
    private var detach: (() -> Unit)? = null
    private val values = linkedMapOf<Pair<Int, Int>, Int>()
    private val statuses = linkedMapOf<Pair<Int, Int>, Int>()
    private val pending = linkedSetOf<K>()
    private val settles = linkedMapOf<K, () -> Unit>()

    val isActive: Boolean
        get() = active

    val isConnected: Boolean
        get() = connected

    val canWrite: Boolean
        get() = active && connected

    fun value(source: Pair<Int, Int>): Int? = values[source]

    /** Null khi chưa nhận status nào — khác 0 (status 0 = enabled theo panel OEM). */
    fun status(source: Pair<Int, Int>): Int? = statuses[source]

    fun isPending(key: K): Boolean = key in pending

    fun anyPending(keys: Set<K>): Boolean = pending.any(keys::contains)

    fun putValue(
        source: Pair<Int, Int>,
        value: Int,
    ) {
        values[source] = value
    }

    fun putStatus(
        source: Pair<Int, Int>,
        status: Int,
    ) {
        statuses[source] = status
    }

    fun addPending(keys: Set<K>) {
        pending += keys
    }

    fun removePending(keys: Set<K>) {
        pending -= keys
    }

    fun cancelSettles(keys: Set<K>) {
        for (key in keys.toList()) settles.remove(key)?.invoke()
    }

    fun log(message: String) = diagnostic(message)

    fun publish() = policy.publish(this)

    /** Ghi giá trị đã xác nhận, nhả pending và (tuỳ policy) huỷ settle timers. */
    fun confirm(
        source: Pair<Int, Int>,
        affected: Set<K>,
        value: Int,
        cancelSettles: Boolean,
    ) {
        if (values[source] != value) {
            values[source] = value
            diagnostic("Confirmed: ${source.first}/${source.second}=$value")
        }
        pending -= affected
        if (cancelSettles) cancelSettles(affected)
    }

    /**
     * Ghi SET trên worker: SET lỗi thì revert (khi ghi optimistic) và nhả pending;
     * [settleOnFailure] — vẫn arm settle đọc lại sau lỗi (hợp đồng Điều hòa), ngược lại
     * chỉ arm sau khi SET thành công và key còn pending (hợp đồng Điều khiển xe).
     */
    fun submitWrite(
        source: Pair<Int, Int>,
        next: Int,
        affected: Set<K>,
        revertTo: Int?,
    ) {
        val token = generation
        dispatch {
            if (!active || !connected || token != generation) return@dispatch
            runCatching { link.writeInt(source.first, source.second, next) }
                .onFailure {
                    diagnostic("SET failed: ${source.first}/${source.second} value=$next ${it.javaClass.simpleName}")
                    if (revertTo != null && values[source] == next) values[source] = revertTo
                    pending -= affected
                    cancelSettles(affected)
                    if (policy.armOnWriteFailure) armSettles(affected, source, token)
                }.onSuccess { armSettles(affected, source, token) }
            publish()
        }
    }

    fun start() {
        if (active) return
        active = true
        val token = ++generation
        connected = true
        detach =
            link.observe(
                specs = policy.specs,
                onReading = { reading -> if (token == generation) merge(reading) },
                onPropertyError = { propertyId, areaId ->
                    if (token == generation) diagnostic("Property error: $propertyId area=$areaId")
                },
                onConnected = {},
                onDisconnected = { if (token == generation) reset("disconnected") },
                onSetupFailed = { failure ->
                    if (token == generation) reset("setup ${failure.javaClass.simpleName}: ${failure.message}")
                },
            )
        publish()
    }

    fun close() {
        if (!active) return
        active = false
        generation++
        detach?.invoke()
        detach = null
        cancelSettles(settles.keys.toSet())
        values.clear()
        statuses.clear()
        publish()
    }

    fun merge(reading: VehicleReading) {
        if (policy.onReading(this, reading)) publish()
    }

    private fun reset(reason: String) {
        diagnostic("Reset: $reason")
        generation++
        connected = false
        values.clear()
        statuses.clear()
        pending.clear()
        cancelSettles(settles.keys.toSet())
        publish()
    }

    private fun armSettles(
        affected: Set<K>,
        source: Pair<Int, Int>,
        token: Int,
    ) {
        affected.forEach { key ->
            if (policy.requirePendingToArm && key !in pending) return@forEach
            if (settles.containsKey(key)) return@forEach
            settles[key] =
                schedule(policy.timeoutMs) {
                    if (!active || !connected || token != generation) return@schedule
                    settles.remove(key)
                    val confirmed = runCatching { link.readInt(source.first, source.second) }.getOrNull()
                    if (confirmed == null) diagnostic("Settle re-read null: ${source.first}/${source.second}")
                    if (confirmed != null) values[source] = confirmed
                    pending -= affected
                    publish()
                }
        }
    }
}
