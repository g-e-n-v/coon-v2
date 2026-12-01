package app.coon.core.ui

import android.graphics.drawable.GradientDrawable

/** Nền bo góc dùng chung (pill, row, card) — một định nghĩa thay cho bản copy mỗi feature. */
fun roundedShape(
    radius: Float,
    color: Int,
): GradientDrawable =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius
    }

/** Mask giới hạn vùng ripple theo hình bo góc của nền. */
const val RIPPLE_MASK = 0xFF000000.toInt()
