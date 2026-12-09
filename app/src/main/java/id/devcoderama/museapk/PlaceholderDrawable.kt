package id.devcoderama.museapk

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable

/**
 * Placeholder avatar: lingkaran garis putus-putus + tanda plus di tengahnya.
 * [sizeHint] dipakai sebagai lebar/tinggi intrinsik.
 */
internal class PlaceholderDrawable @JvmOverloads constructor(
    private val sizeHint: Int,
    whiteOnDark: Boolean = false
) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val color: Int = if (whiteOnDark) WHITE_ON_DARK else VIOLET

    init {
        paint.color = color
    }

    override fun draw(canvas: Canvas) {
        val bounds = bounds
        val min = minOf(bounds.width(), bounds.height()).toFloat()
        if (min <= 0f) return
        val left = bounds.left + (bounds.width() - min) / 2f
        val top = bounds.top + (bounds.height() - min) / 2f
        val half = min / 2f
        val cx = left + half
        val cy = top + half
        // Lingkaran putus-putus: 14 ruas, 55% garis dan 45% celah per ruas.
        val stroke = 0.03f * min
        val radius = (min - stroke) / 2f
        val segment = (radius * Math.PI * 2.0 / DASH_COUNT).toFloat()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        paint.strokeCap = Paint.Cap.ROUND
        paint.pathEffect = DashPathEffect(floatArrayOf(0.55f * segment, 0.45f * segment), 0f)
        canvas.drawCircle(cx, cy, radius, paint)
        paint.pathEffect = null
        val plusStroke = 0.06f * min
        val arm = min * 0.19f
        paint.strokeWidth = plusStroke
        canvas.drawLine(cx - arm, cy, cx + arm, cy, paint)
        canvas.drawLine(cx, cy - arm, cx, cy + arm, paint)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    override fun getIntrinsicWidth(): Int = sizeHint

    override fun getIntrinsicHeight(): Int = sizeHint

    companion object {
        private const val DASH_COUNT = 14
        private const val VIOLET = -9683735
        private const val WHITE_ON_DARK = -1493172225
    }
}
