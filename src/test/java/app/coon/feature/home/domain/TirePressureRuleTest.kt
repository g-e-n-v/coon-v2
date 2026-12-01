package app.coon.feature.home.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TirePressureRuleTest {
    @Test
    fun `below threshold is low`() {
        assertTrue(isLowPressure(LOW_PRESSURE_KPA - 1))
        assertTrue(isLowPressure(0))
    }

    @Test
    fun `at or above threshold is not low`() {
        assertFalse(isLowPressure(LOW_PRESSURE_KPA))
        assertFalse(isLowPressure(LOW_PRESSURE_KPA + 1))
    }

    @Test
    fun `unavailable is not low`() {
        assertFalse(isLowPressure(null))
    }

    @Test
    fun `threshold is 230 kPa`() {
        assertEquals(230, LOW_PRESSURE_KPA)
    }
}
