package ir.lifeplus.gamenethelper.view.utils

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.drawable.Drawable
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// گرادیان خطی با زاویهٔ دلخواه؛ points از مرکز و بردار زاویه محاسبه می‌شود
class AngledGradientDrawable(
    private val angle: Double,
    private val colors: IntArray,
    private val stops: FloatArray? = null
) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(canvas: Canvas) {
        val bounds = bounds
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()

        val radians = Math.toRadians(angle)
        val dirX = cos(radians)
        val dirY = sin(radians)

        val length = hypot(w, h)

        val x0 = (w / 2f - dirX * length / 2).toFloat()
        val y0 = (h / 2f - dirY * length / 2).toFloat()
        val x1 = (w / 2f + dirX * length / 2).toFloat()
        val y1 = (h / 2f + dirY * length / 2).toFloat()

        paint.shader = LinearGradient(
            x0, y0, x1, y1,
            colors,
            stops,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(bounds, paint)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
