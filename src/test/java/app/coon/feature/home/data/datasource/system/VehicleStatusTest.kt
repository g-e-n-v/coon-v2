package app.coon.feature.home.data.datasource.system

import app.coon.core.vehicle.VehicleLink
import app.coon.core.vehicle.VehiclePropertySpec
import app.coon.core.vehicle.VehicleReading
import app.coon.feature.home.domain.VehicleStatusState
import app.coon.feature.home.domain.VehicleStatusVerification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VehicleStatusTest {
    private val now = 100_000_000_000L
    private val verified = VehicleStatusVerification(true, true, true)

    private fun reading(
        id: Int,
        area: Int,
        value: Float,
    ) = VehicleReading(id, area, value, 0, now)

    @Test
    fun propertyErrorInvalidatesOnlyFailedWheelAndLaterReadingRecovers() {
        val link = ErrorLink()
        val states = mutableListOf<VehicleStatusState>()
        val policy = VehicleStatusPolicy(CarVehicleStatusConnection(link) {}, verified, { now }, states::add)
        policy.start()
        link.reading(reading(392168201, 1, 256f))
        link.reading(reading(392168201, 2, 266f))
        link.propertyError(392168201, 1)
        assertNull(states.last().status.frontLeftKpa)
        assertEquals(266, states.last().status.frontRightKpa)
        assertEquals(listOf("Property callback error: 392168201 area=1"), states.last().integrationErrors)
        link.reading(reading(392168201, 1, 258f).copy(timestampNanos = now - 1))
        assertEquals(258, states.last().status.frontLeftKpa)
        assertEquals(266, states.last().status.frontRightKpa)
        policy.close()
        val count = states.size
        link.propertyError(392168201, 2)
        assertEquals(count, states.size)
    }

    @Test
    fun failedInitialTemperatureReadRecoversWithoutChangingUnavailableReadingMerge() {
        val link = ErrorLink()
        val states = mutableListOf<VehicleStatusState>()
        val verification = VehicleStatusVerification(outsideTemperatureC = true)
        val policy = VehicleStatusPolicy(CarVehicleStatusConnection(link) {}, verification, { now }, states::add)
        policy.start()
        link.propertyError(OUTSIDE_TEMPERATURE, 0)
        assertNull(states.last().status.outsideTemperatureC)
        link.reading(reading(OUTSIDE_TEMPERATURE, 0, 24f))
        assertEquals(24f, states.last().status.outsideTemperatureC)
        link.reading(reading(OUTSIDE_TEMPERATURE, 0, 99f).copy(status = 2, timestampNanos = now + 1))
        assertEquals(24f, states.last().status.outsideTemperatureC)
    }

    @Test
    fun `wheel mapping floors each independently and does not double convert`() {
        val values = listOf(256.751f, 266.362f, 249.886f, 264.989f)
        val readings = listOf(1, 2, 4, 8).zip(values) { area, value -> reading(392168201, area, value) }
        val state = mapVehicleStatus(readings, now, verified)
        assertEquals(256, state.frontLeftKpa)
        assertEquals(266, state.frontRightKpa)
        assertEquals(249, state.rearLeftKpa)
        assertEquals(264, state.rearRightKpa)
        assertNull(state.fuelPercent)
        assertNull(state.subtotalLitresPer100Km)
    }

    @Test
    fun `unverified missing future nonfinite status and sentinel remain null`() {
        val pressure = reading(392168201, 1, 256f)
        assertNull(mapVehicleStatus(listOf(pressure), now, VehicleStatusVerification()).frontLeftKpa)
        val invalid =
            listOf(
                pressure.copy(value = Float.NaN),
                pressure.copy(value = Float.POSITIVE_INFINITY),
                pressure.copy(value = -1f),
                pressure.copy(value = 0f),
                pressure.copy(value = 350.115f),
                pressure.copy(status = 1),
                pressure.copy(timestampNanos = 0),
                pressure.copy(timestampNanos = now + 1),
            )
        invalid.forEach { assertNull(mapVehicleStatus(listOf(it), now, verified).frontLeftKpa) }
        val state = mapVehicleStatus(listOf(pressure, reading(291504644, 0, 0.00001f)), now, verified)
        assertEquals(256, state.frontLeftKpa)
        assertNull(state.frontRightKpa)
        assertNull(state.odometerKm)
    }

    @Test
    fun `live subtotal reaches card state without selecting current trip`() {
        val readings =
            listOf(
                reading(4194560, 1, 9f),
                reading(4194560, 2, 10.7f),
                reading(291504644, 0, 5649.9f),
                reading(4211968, 0, 0f).copy(status = 3),
            )
        val state = mapVehicleStatus(readings, now, verified)
        assertEquals(9f, state.subtotalLitresPer100Km)
        assertEquals(5649.9f, state.odometerKm)
        assertNull(state.fuelPercent)
        listOf(0f, -1f, 20f, Float.NaN).forEach { value ->
            assertNull(mapVehicleStatus(listOf(reading(4194560, 1, value)), now, verified).subtotalLitresPer100Km)
        }
        assertNull(
            mapVehicleStatus(listOf(reading(4194560, 1, 9f).copy(status = 3)), now, verified).subtotalLitresPer100Km,
        )
    }

    @Test
    fun `cluster fuel uses requested whole percent without clamping invalid values`() {
        val fuel = VehicleReading(557884777, 0, 56, 0, now)
        listOf(0, 56, 59, 100).forEach { percent ->
            val readings = listOf(fuel.copy(value = percent), reading(4211968, 0, 0f).copy(status = 3))
            assertEquals(percent, mapVehicleStatus(readings, now, verified).fuelPercent)
        }
        listOf(
            fuel.copy(value = -1),
            fuel.copy(value = 101),
            fuel.copy(value = 255),
            fuel.copy(value = 56f),
            fuel.copy(value = null),
            fuel.copy(status = 3),
            fuel.copy(area = 1),
            fuel.copy(timestampNanos = 0),
            fuel.copy(timestampNanos = now + 1),
        ).forEach { assertNull(mapVehicleStatus(listOf(it), now, verified).fuelPercent) }
        assertNull(mapVehicleStatus(emptyList(), now, verified).fuelPercent)
    }

    @Test
    fun `on change readings do not expire just because unchanged`() {
        val old = reading(291504904, 0, 562f).copy(timestampNanos = 1)
        assertEquals(562f, mapVehicleStatus(listOf(old), now, verified).rangeKm)
    }

    @Test
    fun `vendor gated readings survive until a good value arrives`() {
        val connection = FakeConnection()
        val states = mutableListOf<app.coon.feature.home.domain.VehicleStatusState>()
        val policy =
            VehicleStatusPolicy(
                connection,
                VehicleStatusVerification(true, true, true, true),
                { now },
                states::add,
            )
        policy.start()
        connection.reading(reading(OUTSIDE_TEMPERATURE, 0, 25f).copy(status = 3, timestampNanos = now - 1))
        assertEquals(25f, states.last().status.outsideTemperatureC)
        connection.reading(reading(OUTSIDE_TEMPERATURE, 0, 26.7f).copy(timestampNanos = now))
        assertEquals(26.7f, states.last().status.outsideTemperatureC)
        connection.reading(reading(OUTSIDE_TEMPERATURE, 0, 99f).copy(status = 3, timestampNanos = now + 1))
        assertEquals(26.7f, states.last().status.outsideTemperatureC)
        connection.reading(reading(OUTSIDE_TEMPERATURE, 0, 98f).copy(status = 3, timestampNanos = now - 1))
        assertEquals(26.7f, states.last().status.outsideTemperatureC)
        policy.close()
    }

    @Test
    fun `disconnect clears readings and reconnect burst repopulates`() {
        val connection = FakeConnection()
        val states = mutableListOf<app.coon.feature.home.domain.VehicleStatusState>()
        val policy = VehicleStatusPolicy(connection, verified, { now }, states::add)
        policy.start()
        policy.start()
        assertEquals(1, connection.opens)
        connection.reading(reading(392168201, 1, 256.9f))
        assertEquals(256, states.last().status.frontLeftKpa)
        connection.disconnected()
        assertNull(states.last().status.frontLeftKpa)
        policy.close()
        assertEquals(1, connection.closes)
        val count = states.size
        connection.reading(reading(291504904, 0, 562f))
        assertEquals(count, states.size)
    }

    @Test
    fun `outside temperature keeps fresh ranged value despite vendor NO_ACCESS status`() {
        val temp = reading(OUTSIDE_TEMPERATURE, 0, 29.4f)
        assertNull(mapVehicleStatus(listOf(temp), now, VehicleStatusVerification()).outsideTemperatureC)
        assertEquals(29.4f, mapVehicleStatus(listOf(temp), now, VehicleStatusVerification(true, true, true, true)).outsideTemperatureC)
        assertEquals(
            25f,
            mapVehicleStatus(
                listOf(temp.copy(status = 3, value = 25f)),
                now,
                VehicleStatusVerification(true, true, true, true),
            ).outsideTemperatureC,
        )
        val invalid =
            listOf(
                temp.copy(value = -60.1f),
                temp.copy(value = 60.1f),
                temp.copy(timestampNanos = now + 1),
                temp.copy(timestampNanos = 0),
            )
        invalid.forEach { assertNull(mapVehicleStatus(listOf(it), now, verified).outsideTemperatureC) }
    }

    private class ErrorLink : VehicleLink {
        lateinit var reading: (VehicleReading) -> Unit
        lateinit var propertyError: (Int, Int) -> Unit

        override fun observe(
            specs: List<VehiclePropertySpec>,
            onReading: (VehicleReading) -> Unit,
            onPropertyError: (Int, Int) -> Unit,
            onConnected: () -> Unit,
            onDisconnected: () -> Unit,
            onSetupFailed: (Throwable) -> Unit,
        ): () -> Unit {
            reading = onReading
            propertyError = onPropertyError
            return {}
        }

        override fun readInt(
            id: Int,
            area: Int,
        ): Int? = null

        override fun writeInt(
            id: Int,
            area: Int,
            value: Int,
        ) = Unit

        override fun release() = Unit
    }

    private class FakeConnection : VehicleStatusConnection {
        var opens = 0
        var closes = 0
        lateinit var reading: (VehicleReading) -> Unit
        lateinit var disconnected: () -> Unit

        override fun open(
            reading: (VehicleReading) -> Unit,
            error: (String) -> Unit,
            disconnected: () -> Unit,
            propertyError: (Int, Int) -> Unit,
        ) {
            opens++
            this.reading = reading
            this.disconnected = disconnected
        }

        override fun close() {
            closes++
        }
    }
}
