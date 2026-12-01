package app.coon.feature.home.data.datasource.system

import app.coon.core.vehicle.VehiclePropertySpec
import app.coon.core.vehicle.VehicleReading
import app.coon.feature.home.domain.VehicleStatus
import app.coon.feature.home.domain.VehicleStatusVerification
import kotlin.math.floor

internal const val TIRE_PRESSURE = 392168201
internal const val RANGE_REMAINING = 291504904
internal const val PERF_ODOMETER = 291504644
internal const val FUEL_LEVEL = 291504903
internal const val INFO_FUEL_CAPACITY = 291504388
internal const val FUEL_PERCENTAGE = 4211968
internal const val REMAINING_OIL = 557884777
internal const val AVG_FUEL_CONSUMPTION = 4194560
internal const val FUEL_CONSUMPTION_UNIT = 557885030
internal const val OUTSIDE_TEMPERATURE = 0x11600703
internal const val AC_AMBIENT_TEMPERATURE = 0x2140A377

internal const val WHEEL_AREA_FRONT_LEFT = 1
internal const val WHEEL_AREA_FRONT_RIGHT = 2
internal const val WHEEL_AREA_REAR_LEFT = 4
internal const val WHEEL_AREA_REAR_RIGHT = 8

internal const val TRIP_AREA = 1

internal const val MAX_TIRE_PRESSURE_KPA = 350f
internal const val MIN_ODOMETER_KM = 0.00001f
internal const val MAX_AVG_CONSUMPTION_L_100KM = 20f
internal const val MAX_FUEL_PERCENT = 100
internal const val MIN_OUTSIDE_TEMPERATURE_C = -60f
internal const val MAX_OUTSIDE_TEMPERATURE_C = 60f

internal val vehicleProperties =
    listOf(
        VehiclePropertySpec(
            TIRE_PRESSURE,
            listOf(WHEEL_AREA_FRONT_LEFT, WHEEL_AREA_FRONT_RIGHT, WHEEL_AREA_REAR_LEFT, WHEEL_AREA_REAR_RIGHT),
            "android.car.permission.CAR_TIRES",
        ),
        VehiclePropertySpec(RANGE_REMAINING, listOf(0), "android.car.permission.CAR_ENERGY"),
        VehiclePropertySpec(PERF_ODOMETER, listOf(0), "android.car.permission.CAR_MILEAGE"),
        VehiclePropertySpec(FUEL_LEVEL, listOf(0), "android.car.permission.CAR_ENERGY"),
        VehiclePropertySpec(INFO_FUEL_CAPACITY, listOf(0), "android.car.permission.CAR_INFO", static = true),
        VehiclePropertySpec(FUEL_PERCENTAGE, listOf(0), "android.car.permission.CAR_VENDOR_EXTENSION", integer = true),
        VehiclePropertySpec(REMAINING_OIL, listOf(0), "android.car.permission.CAR_VENDOR_EXTENSION", integer = true),
        VehiclePropertySpec(AVG_FUEL_CONSUMPTION, listOf(TRIP_AREA), "android.car.permission.CAR_VENDOR_EXTENSION"),
        VehiclePropertySpec(FUEL_CONSUMPTION_UNIT, listOf(0), "android.car.permission.CAR_VENDOR_EXTENSION", integer = true),
        VehiclePropertySpec(OUTSIDE_TEMPERATURE, listOf(0), "android.car.permission.CAR_EXTERIOR_ENVIRONMENT"),
        VehiclePropertySpec(AC_AMBIENT_TEMPERATURE, listOf(0), "android.car.permission.CAR_VENDOR_EXTENSION"),
    )

internal fun mapVehicleStatus(
    readings: Collection<VehicleReading>,
    nowNanos: Long,
    verified: VehicleStatusVerification,
): VehicleStatus =
    VehicleStatus(
        frontLeftKpa = tirePressure(readings, WHEEL_AREA_FRONT_LEFT, nowNanos, verified),
        frontRightKpa = tirePressure(readings, WHEEL_AREA_FRONT_RIGHT, nowNanos, verified),
        rearLeftKpa = tirePressure(readings, WHEEL_AREA_REAR_LEFT, nowNanos, verified),
        rearRightKpa = tirePressure(readings, WHEEL_AREA_REAR_RIGHT, nowNanos, verified),
        rangeKm = if (verified.rangeKm) fresh(readings, RANGE_REMAINING, nowNanos)?.takeIf { it >= 0f } else null,
        odometerKm =
            if (verified.odometerKm) fresh(readings, PERF_ODOMETER, nowNanos)?.takeIf { it > MIN_ODOMETER_KM } else null,
        fuelPercent = fuelPercent(readings, nowNanos),
        subtotalLitresPer100Km =
            fresh(readings, AVG_FUEL_CONSUMPTION, nowNanos, TRIP_AREA)?.takeIf { it > 0f && it < MAX_AVG_CONSUMPTION_L_100KM },
        outsideTemperatureC = outsideTemperature(readings, nowNanos, verified),
    )

private fun fresh(
    readings: Collection<VehicleReading>,
    id: Int,
    nowNanos: Long,
    area: Int = 0,
): Float? {
    val reading = readings.firstOrNull { it.property == id && it.area == area } ?: return null
    if (reading.status != 0 || reading.timestampNanos <= 0 || reading.timestampNanos > nowNanos) return null
    return reading.value?.toFloat()?.takeIf { it.isFinite() }
}

private fun tirePressure(
    readings: Collection<VehicleReading>,
    area: Int,
    nowNanos: Long,
    verified: VehicleStatusVerification,
): Int? =
    if (verified.pressureKpa) {
        fresh(readings, TIRE_PRESSURE, nowNanos, area)
            ?.takeIf { it > 0f && it <= MAX_TIRE_PRESSURE_KPA }
            ?.let { floor(it.toDouble()).toInt() }
    } else {
        null
    }

private fun outsideTemperature(
    readings: Collection<VehicleReading>,
    nowNanos: Long,
    verified: VehicleStatusVerification,
): Float? {
    if (!verified.outsideTemperatureC) return null
    val reading = readings.firstOrNull { it.property == OUTSIDE_TEMPERATURE && it.area == 0 } ?: return null
    if (reading.timestampNanos <= 0 || reading.timestampNanos > nowNanos) return null
    return reading.value
        ?.toFloat()
        ?.takeIf { it.isFinite() && it >= MIN_OUTSIDE_TEMPERATURE_C && it <= MAX_OUTSIDE_TEMPERATURE_C }
}

private fun fuelPercent(
    readings: Collection<VehicleReading>,
    nowNanos: Long,
): Int? =
    readings
        .firstOrNull { it.property == REMAINING_OIL && it.area == 0 }
        ?.takeIf { it.status == 0 && it.timestampNanos > 0 && it.timestampNanos <= nowNanos }
        ?.let { it.value as? Int }
        ?.takeIf { it in 0..MAX_FUEL_PERCENT }
