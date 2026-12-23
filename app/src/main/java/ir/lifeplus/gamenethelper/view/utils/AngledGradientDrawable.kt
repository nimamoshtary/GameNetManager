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
// Linear gradient drawable with an arbitrary angle; the start/end points are computed
// from the centre of the bounds and the angle vector, so the gradient covers the whole
// shape at any rotation. Used for the screen backgrounds (replaces the old Bitmap+Canvas).
// گرادیان خطی با زاویهٔ دلخواه؛ نقطهٔ شروع و پایان از مرکز و بردار زاویه محاسبه می‌شوند
// تا در هر چرخشی کل شکل پوشش بگیرد. برای پس‌زمینهٔ صفحه‌ها استفاده می‌شود.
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

        //Angle in radians -> unit direction vector (dirX, dirY).
        //زاویه به رادیان → بردار واحد جهت (dirX, dirY).
        val radians = Math.toRadians(angle)
        val dirX = cos(radians)
        val dirY = sin(radians)

        //Diagonal of the bounds: long enough that the gradient always covers the shape.
        //قطر مستطیل: آن‌قدر بلند که گرادیان همیشه کل شکل را بپوشاند.
        val length = hypot(w, h)

        //Start and end points: centre ± half of the direction vector.
        //نقطه‌های شروع و پایان: مرکز ± نصف بردار جهت.
        val x0 = (w / 2f - dirX * length / 2).toFloat()
        val y0 = (h / 2f - dirY * length / 2).toFloat()
        val x1 = (w / 2f + dirX * length / 2).toFloat()
        val y1 = (h / 2f + dirY * length / 2).toFloat()

        //Rebuild the shader on every draw so size/rotation changes are picked up.
        //ساخت دوبارهٔ shader در هر draw تا تغییر اندازه/چرخش اعمال شود.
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
