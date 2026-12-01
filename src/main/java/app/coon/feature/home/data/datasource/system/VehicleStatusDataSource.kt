package app.coon.feature.home.data.datasource.system

import app.coon.core.vehicle.VehicleReading
import app.coon.feature.home.domain.VehicleStatusState
import app.coon.feature.home.domain.VehicleStatusVerification

interface VehicleStatusDataSource {
    fun observe(listener: (VehicleStatusState) -> Unit): () -> Unit
}

internal interface VehicleStatusConnection {
    fun open(
        reading: (VehicleReading) -> Unit,
        error: (String) -> Unit,
        disconnected: () -> Unit,
        propertyError: (propertyId: Int, areaId: Int) -> Unit,
    )

    fun close()
}

/**
 * Merge/verification của Trạng thái xe. Reconnect và connect-timeout thuộc về
 * VehicleLinkCore (core/vehicle) — policy chỉ hợp nhất reading và phát state.
 */
internal class VehicleStatusPolicy(
    private val connection: VehicleStatusConnection,
    private val verification: VehicleStatusVerification,
    private val now: () -> Long,
    private val publish: (VehicleStatusState) -> Unit,
) {
    private var active = false
    private var generation = 0
    private val readings = linkedMapOf<Pair<Int, Int>, VehicleReading>()
    private val errors = linkedSetOf<String>()

    fun start() {
        if (active) return
        active = true
        val token = ++generation
        connection.open(
            reading = {
                if (active && token == generation) {
                    merge(it.property to it.area, it)
                    emit()
                }
            },
            error = {
                if (active && token == generation) {
                    errors += it
                    emit()
                }
            },
            propertyError = { propertyId, areaId ->
                if (active && token == generation) {
                    readings.remove(propertyId to areaId)
                    emit()
                }
            },
            disconnected = {
                if (active && token == generation) {
                    errors += "CarService disconnected"
                    readings.clear()
                    emit()
                }
            },
        )
    }

    private fun merge(
        key: Pair<Int, Int>,
        reading: VehicleReading,
    ) {
        val previous = readings[key]
        val usable = previous != null && previous.status == 0
        if (reading.status == 0 || !usable) {
            if (previous == null || reading.timestampNanos >= previous.timestampNanos) {
                readings[key] = reading
            }
        }
    }

    private fun emit() {
        publish(VehicleStatusState(mapVehicleStatus(readings.values, now(), verification), errors.toList()))
    }

    fun close() {
        if (!active) return
        active = false
        generation++
        readings.clear()
        connection.close()
    }
}
