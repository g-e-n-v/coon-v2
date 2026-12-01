@file:Suppress("MagicNumber")

package app.coon.core.designsystem

import android.content.Context
import android.content.res.Configuration

class CoonTokens(
    val ink: Int,
    val accent: Int,
    val mutedInk: Int,
    val faintInk: Int,
    val tile: Int,
    val stage: IntArray,
    val border: Int,
    val glassTint: Int,
    val modalScrim: Int,
    val modalPanel: Int,
    val tintAlpha: Int,
    val warningTint: Int,
    val warningBorder: Int,
    val warningInk: Int,
    val dangerInk: Int,
    val modeControl: CoonModeControlTokens,
) {
    fun tint(ink: Int): Int = (ink and 0x00FFFFFF) or tintAlpha
}

class CoonModeControlTokens(
    val inset: Int,
    val selected: Int,
    val rippleInk: Int,
    val accents: List<Int>,
)

private val dayTokens =
    CoonTokens(
        0xFF2E344B.toInt(),
        0xFF006EB1.toInt(),
        0x942E344B.toInt(),
        0x662E344B.toInt(),
        0xC2FFFFFF.toInt(),
        intArrayOf(0xFFE3E7F3.toInt(), 0xFFE7E3F5.toInt(), 0xFFE5E5F5.toInt(), 0xFFF3E7EF.toInt()),
        0x99D2DCE9.toInt(),
        0xFFC6DAEB.toInt(),
        0x99000000.toInt(),
        0xF0FFFFFF.toInt(),
        0x1A000000,
        0xFFF5EBE3.toInt(),
        0xFFF2DAC6.toInt(),
        0xFF9A5720.toInt(),
        0xFFB53A29.toInt(),
        CoonModeControlTokens(
            inset = 0x14272B3E,
            selected = 0xE6FFFFFF.toInt(),
            rippleInk = 0x1F2E344B,
            accents = listOf(0xFF006EB1.toInt(), 0xFF237344.toInt(), 0xFF7445BF.toInt(), 0xFFB53A29.toInt()),
        ),
    )

private val nightTokens =
    CoonTokens(
        0xFFE7E9EE.toInt(),
        0xFF9FD0F5.toInt(),
        0x9EE7E9EE.toInt(),
        0x66E7E9EE.toInt(),
        0x852E3745.toInt(),
        intArrayOf(0xFF13161C.toInt(), 0xFF181D24.toInt(), 0xFF161B21.toInt(), 0xFF192128.toInt()),
        0x993D4E6A.toInt(),
        0xFF3C455F.toInt(),
        0xB3000000.toInt(),
        0xF72A303A.toInt(),
        0x33000000,
        0xFF47413B.toInt(),
        0xFF6C5D52.toInt(),
        0xFFF4B385.toInt(),
        0xFFFF9F8D.toInt(),
        CoonModeControlTokens(
            inset = 0x59050812,
            selected = 0xC73C455F.toInt(),
            rippleInk = 0x1FE7E9EE,
            accents = listOf(0xFF9FD0F5.toInt(), 0xFF78BD91.toInt(), 0xFFC2A6FA.toInt(), 0xFFFF9F8D.toInt()),
        ),
    )

fun coonTokens(context: Context): CoonTokens =
    coonTokens(
        night =
            context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
                Configuration.UI_MODE_NIGHT_YES,
    )

internal fun coonTokens(night: Boolean): CoonTokens = if (night) nightTokens else dayTokens
