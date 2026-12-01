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
import app.coon.feature.home.domain.ClimateControl
import app.coon.feature.home.domain.ClimatePolicy
import app.coon.feature.home.domain.ClimateState

interface ClimateDataSource {
    fun observe(listener: (ClimateState) -> Unit): () -> Unit

    fun toggleFace()

    fun toggleLeg()

    fun cycleSeat(driver: Boolean)
}

/** API OEM app-facing (CarPropertyManager qua adapter ecarx), đã hash-verify AdapterAPIImpl trên HU. */
internal object ClimateProperties {
    const val FAN_DIRECTION_ID = 356517121
    const val SEAT_VENTILATION_ID = 356517139
    const val AREA_DIRECTION = 1
    const val AREA_SEAT_DRIVER = 1
    const val AREA_SEAT_PASSENGER = 4
    const val SETTLE_TIMEOUT_MS = 3_000L
    private const val CLIMATE_PERMISSION = "android.car.permission.CONTROL_CAR_CLIMATE"

    val specs =
        listOf(
            VehiclePropertySpec(FAN_DIRECTION_ID, listOf(AREA_DIRECTION), CLIMATE_PERMISSION, integer = true),
            VehiclePropertySpec(
                SEAT_VENTILATION_ID,
                listOf(AREA_SEAT_DRIVER, AREA_SEAT_PASSENGER),
                CLIMATE_PERMISSION,
                integer = true,
            ),
        )
}

internal enum class ClimateControlKey { FACE, LEG, SEAT_DRIVER, SEAT_PASSENGER }

/**
 * Policy Điều hòa trên máy pending/settle chung (VehiclePropertyMachine): bitmask hướng gió
 * và chu kỳ ghế là business rule; xác nhận ghi/settle thuộc máy.
 */
internal class ClimateController(
    link: VehicleLink,
    dispatch: (() -> Unit) -> Unit,
    schedule: (Long, () -> Unit) -> (() -> Unit),
    diagnostic: (String) -> Unit,
    private val publish: (ClimateState) -> Unit,
) {
    private val machine = VehiclePropertyMachine(link, dispatch, schedule, diagnostic, Rules())

    fun start() = machine.start()

    fun close() = machine.close()

    fun toggleFace() = toggleDirection(ClimatePolicy::toggleFace)

    fun toggleLeg() = toggleDirection(ClimatePolicy::toggleLeg)

    fun cycleSeat(driver: Boolean) {
        if (!machine.isActive) return
        val key = if (driver) ClimateControlKey.SEAT_DRIVER else ClimateControlKey.SEAT_PASSENGER
        requestWrite(
            setOf(key),
            ClimateProperties.SEAT_VENTILATION_ID to
                if (driver) ClimateProperties.AREA_SEAT_DRIVER else ClimateProperties.AREA_SEAT_PASSENGER,
            ClimatePolicy::nextSeatLevel,
        )
    }

    private fun toggleDirection(compute: (Int) -> Int?) {
        requestWrite(
            setOf(ClimateControlKey.FACE, ClimateControlKey.LEG),
            ClimateProperties.FAN_DIRECTION_ID to ClimateProperties.AREA_DIRECTION,
            compute,
        )
    }

    private fun requestWrite(
        affected: Set<ClimateControlKey>,
        source: Pair<Int, Int>,
        compute: (Int) -> Int?,
    ) {
        if (!machine.canWrite || machine.anyPending(affected)) return
        val current = machine.value(source) ?: return
        val next = compute(current) ?: return
        machine.addPending(affected)
        machine.publish()
        machine.submitWrite(source, next, affected, revertTo = null)
    }

    private inner class Rules : VehiclePropertyPolicy<ClimateControlKey> {
        override val specs = ClimateProperties.specs
        override val timeoutMs = ClimateProperties.SETTLE_TIMEOUT_MS
        override val armOnWriteFailure = true
        override val requirePendingToArm = false

        override fun keysOf(source: Pair<Int, Int>): Set<ClimateControlKey> =
            when (source) {
                ClimateProperties.FAN_DIRECTION_ID to ClimateProperties.AREA_DIRECTION ->
                    setOf(ClimateControlKey.FACE, ClimateControlKey.LEG)
                ClimateProperties.SEAT_VENTILATION_ID to ClimateProperties.AREA_SEAT_DRIVER ->
                    setOf(ClimateControlKey.SEAT_DRIVER)
                ClimateProperties.SEAT_VENTILATION_ID to ClimateProperties.AREA_SEAT_PASSENGER ->
                    setOf(ClimateControlKey.SEAT_PASSENGER)
                else -> emptySet()
            }

        override fun onReading(
            machine: VehiclePropertyMachine<ClimateControlKey>,
            reading: VehicleReading,
        ): Boolean {
            if (reading.status != 0) return false
            val value = reading.value as? Int ?: return false
            val source = reading.property to reading.area
            val affected = keysOf(source)
            if (affected.isEmpty()) return false
            val changed = machine.value(source) != value
            machine.confirm(source, affected, value, cancelSettles = changed)
            return true
        }

        override fun publish(machine: VehiclePropertyMachine<ClimateControlKey>) {
            val direction = machine.value(ClimateProperties.FAN_DIRECTION_ID to ClimateProperties.AREA_DIRECTION)
            val driver = machine.value(ClimateProperties.SEAT_VENTILATION_ID to ClimateProperties.AREA_SEAT_DRIVER)
            val passenger = machine.value(ClimateProperties.SEAT_VENTILATION_ID to ClimateProperties.AREA_SEAT_PASSENGER)
            publish(
                ClimateState(
                    connected = machine.isConnected,
                    face = control(direction?.let { if (ClimatePolicy.hasFace(it)) 1 else 0 }, ClimateControlKey.FACE),
                    leg = control(direction?.let { if (ClimatePolicy.hasLeg(it)) 1 else 0 }, ClimateControlKey.LEG),
                    seatDriver = control(driver, ClimateControlKey.SEAT_DRIVER),
                    seatPassenger = control(passenger, ClimateControlKey.SEAT_PASSENGER),
                ),
            )
        }

        private fun control(
            level: Int?,
            key: ClimateControlKey,
        ) = ClimateControl(level, machine.isPending(key))
    }
}

class AndroidClimateDataSource(
    owner: VehicleSessionOwner,
    diagnostic: (String) -> Unit = gatedLog("CoonClimate"),
) : ClimateDataSource {
    private val source =
        VehicleForegroundSource<ClimateState, ClimateSession>(
            owner,
            reset = { ClimateState() },
            publishOnReset = false,
            startSession = { res, publish ->
                ClimateSession(res.runtime, res.link, diagnostic) { state -> publish(state) }
            },
        )

    override fun observe(listener: (ClimateState) -> Unit): () -> Unit = source.observe(listener)

    override fun toggleFace() = source.withSession { it.toggleFace() }

    override fun toggleLeg() = source.withSession { it.toggleLeg() }

    override fun cycleSeat(driver: Boolean) = source.withSession { it.cycleSeat(driver) }
}

private class ClimateSession(
    private val runtime: SessionRuntime,
    link: VehicleLink,
    diagnostic: (String) -> Unit,
    listener: (ClimateState) -> Unit,
) : AutoCloseable {
    private val controller =
        ClimateController(
            link = link,
            dispatch = runtime::dispatch,
            schedule = runtime::schedule,
            diagnostic = diagnostic,
            publish = { state -> runtime.post { listener(state) } },
        )

    init {
        runtime.dispatch { controller.start() }
    }

    fun toggleFace() = runtime.dispatch { controller.toggleFace() }

    fun toggleLeg() = runtime.dispatch { controller.toggleLeg() }

    fun cycleSeat(driver: Boolean) = runtime.dispatch { controller.cycleSeat(driver) }

    override fun close() {
        runtime.dispatchCleanup { controller.close() }
    }
}
