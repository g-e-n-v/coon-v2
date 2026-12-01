package app.coon.feature.home.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClimatePolicyTest {
    @Test
    fun `seat cycle follows OEM order off-high-medium-low-off`() {
        assertEquals(3, ClimatePolicy.nextSeatLevel(0))
        assertEquals(2, ClimatePolicy.nextSeatLevel(3))
        assertEquals(1, ClimatePolicy.nextSeatLevel(2))
        assertEquals(0, ClimatePolicy.nextSeatLevel(1))
    }

    @Test
    fun `seat cycle maps out-of-range to off`() {
        assertEquals(0, ClimatePolicy.nextSeatLevel(7))
        assertEquals(0, ClimatePolicy.nextSeatLevel(-1))
    }

    @Test
    fun `face toggle adds face and keeps other bits`() {
        assertEquals(1, ClimatePolicy.toggleFace(0))
        assertEquals(3, ClimatePolicy.toggleFace(2))
        assertEquals(5, ClimatePolicy.toggleFace(4))
    }

    @Test
    fun `face toggle clears face only`() {
        assertEquals(2, ClimatePolicy.toggleFace(3))
        assertEquals(4, ClimatePolicy.toggleFace(5))
    }

    @Test
    fun `face toggle refuses turning off the only active wind bit`() {
        assertNull(ClimatePolicy.toggleFace(1))
        assertNull(ClimatePolicy.toggleLeg(2))
    }

    @Test
    fun `leg toggle adds leg and keeps other bits`() {
        assertEquals(2, ClimatePolicy.toggleLeg(0))
        assertEquals(3, ClimatePolicy.toggleLeg(1))
        assertEquals(6, ClimatePolicy.toggleLeg(4))
        assertEquals(1, ClimatePolicy.toggleLeg(3))
        assertEquals(4, ClimatePolicy.toggleLeg(6))
    }

    @Test
    fun `direction bit helpers read mask`() {
        assertTrue(ClimatePolicy.hasFace(3))
        assertTrue(ClimatePolicy.hasLeg(3))
        assertFalse(ClimatePolicy.hasFace(2))
        assertFalse(ClimatePolicy.hasLeg(1))
    }
}
