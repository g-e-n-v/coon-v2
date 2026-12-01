package app.coon.feature.home.data.datasource.system

import app.coon.core.vehicle.VehicleLink
import app.coon.core.vehicle.VehicleReading

internal class CarVehicleStatusConnection(
    private val link: VehicleLink,
    private val diagnostic: (String) -> Unit,
) : VehicleStatusConnection {
    private var handle: (() -> Unit)? = null

    override fun open(
        reading: (VehicleReading) -> Unit,
        error: (String) -> Unit,
        disconnected: () -> Unit,
        propertyError: (Int, Int) -> Unit,
    ) {
        fun fail(message: String) {
            diagnostic(message)
            error(message)
        }
        handle =
            link.observe(
                specs = vehicleProperties,
                onReading = reading,
                onPropertyError = { propertyId, areaId ->
                    fail("Property callback error: $propertyId area=$areaId")
                    propertyError(propertyId, areaId)
                },
                onConnected = {},
                onDisconnected = disconnected,
                onSetupFailed = { failure ->
                    fail("CarService setup: ${failure.javaClass.simpleName}: ${failure.message}")
                },
            )
    }

    override fun close() {
        handle?.invoke()
        handle = null
    }
}
