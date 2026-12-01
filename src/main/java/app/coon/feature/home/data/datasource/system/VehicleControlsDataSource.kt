package app.coon.feature.home.data.datasource.system

import app.coon.core.data.datasource.system.SessionRuntime
import app.coon.core.vehicle.VehicleForegroundSource
import app.coon.core.vehicle.VehicleLink
import app.coon.core.vehicle.VehiclePropertyMachine
import app.coon.core.vehicle.VehiclePropertyPolicy
import app.coon.core.vehicle.VehiclePropertySpec
import app.coon.core.vehicle.VehicleReading
import app.coon.core.vehicle.VehicleSessionOwner
import app.coon.core.vehicle.gatedLog
import app.coon.feature.home.domain.VehicleControl
import app.coon.feature.home.domain.VehicleControlKey
import app.coon.feature.home.domain.VehicleControlsPolicy
import app.coon.feature.home.domain.VehicleControlsState

interface VehicleControlsDataSource {
    fun observe(listener: (VehicleControlsState) -> Unit): () -> Unit

    fun toggle(key: VehicleControlKey)
}

/**
 * ID vendor đọc từ dump CarPropertyService trên IHU689G (access read/write, area global).
 * Nghiệm thu ghi/set trên HU thật: xem docs/adr/0028.
 */
internal object VehicleControlsProperties {
    /** Logical ADAS_HDC_CONTROL_ON (raw 0x21404000 qua adapter ecarx) */
    const val HILL_DESCENT_ID = 537265408

    /** Logical DRIVE_AUTO_HOLD (raw 0x2140208b); status 1 khi xe chưa sẵn sàng */
    const val AUTO_HOLD_ID = 537265152

    /** Logical DRIVE_ESC_ON (raw 0x21402001) — tile "Tắt cân bằng điện tử" hiển thị đảo */
    const val ESC_ID = 537002752

    /** Logical BCM_FUNC_LIGHT_ATMOSPHERE_LAMPS (đèn viền — dome raw 557850729 bị gate config trên xe này) */
    const val INTERIOR_LIGHT_ID = 553979904

    /** Logical BODY_WIRELESS_CHARGING_ON (raw 0x214020c7), area 5 */
    const val WIRELESS_CHARGE_ID = 637600000
    const val WIRELESS_CHARGE_AREA = 5
    const val AREA_GLOBAL = 0
    const val SETTLE_TIMEOUT_MS = 3_000L
    private const val VENDOR_PERMISSION = "android.car.permission.CAR_VENDOR_EXTENSION"

    fun id(key: VehicleControlKey): Int =
        when (key) {
            VehicleControlKey.HILL_DESCENT -> HILL_DESCENT_ID
            VehicleControlKey.AUTO_HOLD -> AUTO_HOLD_ID
            VehicleControlKey.ESC_OFF -> ESC_ID
            VehicleControlKey.INTERIOR_LIGHT -> INTERIOR_LIGHT_ID
            VehicleControlKey.WIRELESS_CHARGE -> WIRELESS_CHARGE_ID
        }

    fun area(key: VehicleControlKey): Int = if (key == VehicleControlKey.WIRELESS_CHARGE) WIRELESS_CHARGE_AREA else AREA_GLOBAL

    fun spec(key: VehicleControlKey): VehiclePropertySpec =
        VehiclePropertySpec(id(key), listOf(area(key)), VENDOR_PERMISSION, integer = true)

    val specs: List<VehiclePropertySpec> = VehicleControlKey.entries.map(::spec)

    fun source(key: VehicleControlKey): Pair<Int, Int> = id(key) to area(key)
}

/**
 * Policy Điều khiển xe trên máy pending/settle chung (VehiclePropertyMachine, ADR-0028):
 * ghi optimistic kèm revert khi SET lỗi, status != 0 là gate theo panel OEM, echo lệch
 * trong lúc pending là echo cũ — chờ settle/echo đúng.
 */
internal class VehicleControlsController(
    link: VehicleLink,
    dispatch: (() -> Unit) -> Unit,
    schedule: (Long, () -> Unit) -> (() -> Unit),
    diagnostic: (String) -> Unit,
    private val publish: (VehicleControlsState) -> Unit,
) {
    private val machine = VehiclePropertyMachine(link, dispatch, schedule, diagnostic, Rules())

    fun start() = machine.start()

    fun close() = machine.close()

    fun toggle(key: VehicleControlKey) {
        val source = VehicleControlsProperties.source(key)
        if (!machine.isActive || machine.isPending(key) || machine.status(source) != 0) return
        val current = machine.value(source) ?: VehicleControlsPolicy.LEVEL_OFF
        val next = VehicleControlsPolicy.toggle(current)
        machine.putValue(source, next)
        machine.addPending(setOf(key))
        machine.publish()
        machine.submitWrite(source, next, setOf(key), revertTo = current)
    }

    private inner class Rules : VehiclePropertyPolicy<VehicleControlKey> {
        override val specs = VehicleControlsProperties.specs
        override val timeoutMs = VehicleControlsProperties.SETTLE_TIMEOUT_MS
        override val armOnWriteFailure = false
        override val requirePendingToArm = true

        override fun keysOf(source: Pair<Int, Int>): Set<VehicleControlKey> =
            VehicleControlKey.entries.filter { VehicleControlsProperties.source(it) == source }.toSet()

        override fun onReading(
            machine: VehiclePropertyMachine<VehicleControlKey>,
            reading: VehicleReading,
        ): Boolean {
            val source = reading.property to reading.area
            if (reading.status != 0) {
                // Status != 0 là tín hiệu enable/disable của panel OEM (1 = gate ACC/engine, 3 = gate config).
                machine.putStatus(source, reading.status)
                val gated = keysOf(source)
                machine.removePending(gated)
                machine.cancelSettles(gated)
                machine.log("Reading gated: ${reading.property}/${reading.area} status=${reading.status}")
                return true
            }
            val value =
                reading.value as? Int ?: run {
                    machine.log("Reading type mismatch: ${reading.property} value=${reading.value} (${reading.value?.javaClass?.name})")
                    return false
                }
            val key = keysOf(source).singleOrNull() ?: return false
            machine.putStatus(source, 0)
            // Optimistic: values đã là giá trị mục tiêu — echo lệch là echo cũ, chờ settle/echo đúng.
            if (machine.isPending(key) && machine.value(source) != value) return false
            machine.confirm(source, setOf(key), value, cancelSettles = true)
            return true
        }

        override fun publish(machine: VehiclePropertyMachine<VehicleControlKey>) {
            publish(
                VehicleControlsState(
                    connected = machine.isConnected,
                    hillDescent = control(machine, VehicleControlKey.HILL_DESCENT),
                    autoHold = control(machine, VehicleControlKey.AUTO_HOLD),
                    escOff = control(machine, VehicleControlKey.ESC_OFF),
                    interiorLight = control(machine, VehicleControlKey.INTERIOR_LIGHT),
                    wirelessCharge = control(machine, VehicleControlKey.WIRELESS_CHARGE),
                ),
            )
        }

        private fun control(
            machine: VehiclePropertyMachine<VehicleControlKey>,
            key: VehicleControlKey,
        ): VehicleControl {
            val source = VehicleControlsProperties.source(key)
            val enabled = machine.status(source) == 0
            val level = if (enabled) machine.value(source) ?: VehicleControlsPolicy.LEVEL_OFF else machine.value(source)
            return VehicleControl(level, machine.isPending(key), enabled)
        }
    }
}

class AndroidVehicleControlsDataSource(
    owner: VehicleSessionOwner,
    diagnostic: (String) -> Unit = gatedLog("CoonVehicleControls"),
) : VehicleControlsDataSource {
    private val source =
        VehicleForegroundSource<VehicleControlsState, ControlsSession>(
            owner,
            reset = { VehicleControlsState() },
            publishOnReset = false,
            startSession = { res, publish ->
                ControlsSession(res.runtime, res.link, diagnostic) { state -> publish(state) }
            },
        )

    override fun observe(listener: (VehicleControlsState) -> Unit): () -> Unit = source.observe(listener)

    override fun toggle(key: VehicleControlKey) = source.withSession { it.toggle(key) }
}

private class ControlsSession(
    private val runtime: SessionRuntime,
    link: VehicleLink,
    diagnostic: (String) -> Unit,
    listener: (VehicleControlsState) -> Unit,
) : AutoCloseable {
    private val controller =
        VehicleControlsController(
            link = link,
            dispatch = runtime::dispatch,
            schedule = runtime::schedule,
            diagnostic = diagnostic,
            publish = { state -> runtime.post { listener(state) } },
        )

    init {
        runtime.dispatch { controller.start() }
    }

    fun toggle(key: VehicleControlKey) = runtime.dispatch { controller.toggle(key) }

    override fun close() {
        runtime.dispatchCleanup { controller.close() }
    }
}
