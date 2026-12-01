package app.coon.feature.home.domain

data class VehicleStatus(
    val frontLeftKpa: Int? = null,
    val frontRightKpa: Int? = null,
    val rearLeftKpa: Int? = null,
    val rearRightKpa: Int? = null,
    val rangeKm: Float? = null,
    val odometerKm: Float? = null,
    val fuelPercent: Int? = null,
    val subtotalLitresPer100Km: Float? = null,
    val outsideTemperatureC: Float? = null,
)

const val LOW_PRESSURE_KPA = 230

fun isLowPressure(kpa: Int?): Boolean = kpa != null && kpa < LOW_PRESSURE_KPA

data class VehicleStatusVerification(
    val pressureKpa: Boolean = false,
    val rangeKm: Boolean = false,
    val odometerKm: Boolean = false,
    val outsideTemperatureC: Boolean = false,
)

data class VehicleStatusState(
    val status: VehicleStatus = VehicleStatus(),
    val integrationErrors: List<String> = emptyList(),
)
