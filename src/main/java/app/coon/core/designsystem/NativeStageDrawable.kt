package app.coon.core.designsystem

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.drawable.Drawable

internal class NativeStageDrawable(
    private val colors: IntArray,
) : Drawable() {
    private val paint = Paint()
    private val stops = floatArrayOf(0f, 0.38f, 0.70f, 1f)

    override fun onBoundsChange(bounds: android.graphics.Rect) {
        paint.shader =
            LinearGradient(
                0f,
                0f,
                bounds.width().toFloat(),
                bounds.height().toFloat(),
                colors,
                stops,
                Shader.TileMode.CLAMP,
            )
    }

    override fun draw(canvas: Canvas) = canvas.drawRect(bounds, paint)

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in framework")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}
