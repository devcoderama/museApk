package id.devcoderama.museapk

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable

/**
 * Ikon "tambah akun": lingkaran garis + tanda plus di tengahnya.
 * [sizeHint] dipakai sebagai lebar/tinggi intrinsik; [density] untuk tebal garis.
 */
internal class AddAccountDrawable(
    private val sizeHint: Int,
    theme: AppTheme,
    private val density: Float
) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fillColor: Int = theme.pillGlassFill
    private val strokeColor: Int = theme.pillGlassStroke
    private val glyphColor: Int

    init {
        val glyphBase = when {
            theme.isObsidianLime() -> theme.accent
            theme.dark -> -1 // putih
            else -> VIOLET
        }
        // Paksa alpha 0xCC, pertahankan RGB dari warna dasar.
        glyphColor = (glyphBase and 0x00FFFFFF) or -872415232
    }

    override fun draw(canvas: Canvas) {
        val bounds = bounds
        val min = minOf(bounds.width(), bounds.height()).toFloat()
        if (min <= 0f) return
        val cx = bounds.left + bounds.width() / 2f
        val cy = bounds.top + bounds.height() / 2f
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = maxOf(1f, density * 1.2f)
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = glyphColor
        canvas.drawCircle(cx, cy, 0.36f * min, paint)
        val arm = min * 0.13f
        canvas.drawLine(cx, cy - arm, cx, cy + arm, paint)
        canvas.drawLine(cx - arm, cy, cx + arm, cy, paint)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Suppress("DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    override fun getIntrinsicWidth(): Int = sizeHint

    override fun getIntrinsicHeight(): Int = sizeHint

    companion object {
        private const val VIOLET = -9683735
    }
}
