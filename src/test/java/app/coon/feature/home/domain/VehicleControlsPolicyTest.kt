package app.coon.feature.home.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class VehicleControlsPolicyTest {
    @Test
    fun `toggle flips off to on and on to off`() {
        assertEquals(VehicleControlsPolicy.LEVEL_ON, VehicleControlsPolicy.toggle(VehicleControlsPolicy.LEVEL_OFF))
        assertEquals(VehicleControlsPolicy.LEVEL_OFF, VehicleControlsPolicy.toggle(VehicleControlsPolicy.LEVEL_ON))
    }

    @Test
    fun `toggle treats any non-zero level as on`() {
        assertEquals(VehicleControlsPolicy.LEVEL_OFF, VehicleControlsPolicy.toggle(7))
    }

    @Test
    fun `state exposes control per key`() {
        val state =
            VehicleControlsState(
                connected = true,
                hillDescent = VehicleControl(1),
                escOff = VehicleControl(0, pending = true),
            )
        assertEquals(VehicleControl(1), state[VehicleControlKey.HILL_DESCENT])
        assertEquals(VehicleControl(null), state[VehicleControlKey.AUTO_HOLD])
        assertEquals(VehicleControl(0, pending = true), state[VehicleControlKey.ESC_OFF])
    }
}
