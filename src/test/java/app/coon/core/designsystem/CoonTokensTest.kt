package app.coon.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test

class CoonTokensTest {
    @Test
    fun `day mode controls preserve palette`() {
        val tokens = coonTokens(night = false)
        val controls = tokens.modeControl

        assertEquals(0x14272B3E, controls.inset)
        assertEquals(0xE6FFFFFF.toInt(), controls.selected)
        assertEquals(0x1F2E344B, controls.rippleInk)
        assertEquals(0xFF006EB1.toInt(), tokens.accent)
        assertEquals(
            listOf(0xFF006EB1.toInt(), 0xFF237344.toInt(), 0xFF7445BF.toInt(), 0xFFB53A29.toInt()),
            controls.accents,
        )
    }

    @Test
    fun `night mode controls preserve palette`() {
        val tokens = coonTokens(night = true)
        val controls = tokens.modeControl

        assertEquals(0x59050812, controls.inset)
        assertEquals(0xC73C455F.toInt(), controls.selected)
        assertEquals(0x1FE7E9EE, controls.rippleInk)
        assertEquals(0xFF9FD0F5.toInt(), tokens.accent)
        assertEquals(
            listOf(0xFF9FD0F5.toInt(), 0xFF78BD91.toInt(), 0xFFC2A6FA.toInt(), 0xFFFF9F8D.toInt()),
            controls.accents,
        )
    }

    @Test
    fun `theme changes select original palette without changing prior tokens`() {
        val day = coonTokens(night = false)
        val night = coonTokens(night = true)

        assertEquals(0xE6FFFFFF.toInt(), day.modeControl.selected)
        assertEquals(0xC73C455F.toInt(), night.modeControl.selected)
        assertEquals(day, coonTokens(night = false))
        assertEquals(night, coonTokens(night = true))
    }
}
