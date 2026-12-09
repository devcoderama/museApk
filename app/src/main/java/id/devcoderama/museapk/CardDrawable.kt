package id.devcoderama.museapk

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable

/** Kartu sudut membulat dengan isi + garis tepi opsional. */
internal class CardDrawable internal constructor(
    private val fillColor: Int,
    private val radiusPx: Float,
    private val strokePx: Float,
    private val strokeColor: Int
) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    companion object {
        fun glass(theme: AppTheme, radiusPx: Float, strokePx: Float): CardDrawable =
            CardDrawable(theme.glassFill, radiusPx, strokePx, theme.glassStroke)

        fun glassTile(theme: AppTheme, radiusPx: Float, strokePx: Float): CardDrawable =
            CardDrawable(theme.tileGlassFill, radiusPx, strokePx, theme.tileGlassStroke)
    }

    override fun draw(canvas: Canvas) {
        val bounds = bounds
        if (bounds.width() <= 0 || bounds.height() <= 0) return
        paint.style = Paint.Style.FILL
        paint.color = fillColor
        rect.set(bounds)
        canvas.drawRoundRect(rect, radiusPx, radiusPx, paint)
        if (strokePx > 0f) {
            val half = strokePx / 2f
            rect.set(
                bounds.left + half, bounds.top + half,
                bounds.right - half, bounds.bottom - half
            )
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = strokePx
            paint.color = strokeColor
            val radius = maxOf(0f, radiusPx - half)
            canvas.drawRoundRect(rect, radius, radius, paint)
        }
    }

    override fun getOutline(outline: Outline) {
        outline.setRoundRect(bounds, radiusPx)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
