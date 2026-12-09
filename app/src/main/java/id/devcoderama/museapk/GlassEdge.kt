package id.devcoderama.museapk

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.widget.ScrollView

/** Efek tepi kaca: scrim header/scrim bawah dan fading tepi untuk scroll. */
internal class GlassEdge private constructor() {

    companion object {
        /** Scrim header: memudar vertikal (pekat di atas) dan horizontal (di kedua sisi). */
        fun headerScrim(theme: AppTheme): Drawable = HeaderScrimDrawable(theme.bg)

        /** Scrim bawah: transparan di atas, makin pekat ke bawah. */
        fun bottomScrim(theme: AppTheme): GradientDrawable =
            GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(
                withAlpha(theme.bg, 0),
                withAlpha(theme.bg, 64),
                withAlpha(theme.bg, 168),
                withAlpha(theme.bg, 216)
            ))

        /** Mengaktifkan fading edge vertikal pada [scrollView]; [density] = densitas layar. */
        fun scrollFade(scrollView: ScrollView, density: Float) {
            scrollView.isVerticalFadingEdgeEnabled = true
            scrollView.setFadingEdgeLength(Math.round(density * 56f))
            scrollView.clipToPadding = false
        }
    }

    /** Gradasi vertikal warna dasar yang dipotong mask horizontal (DST_IN). */
    private class HeaderScrimDrawable(private val baseColor: Int) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val maskPaint = Paint()
        private var colorFilter: ColorFilter? = null
        private var alpha = 255

        init {
            maskPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }

        override fun draw(canvas: Canvas) {
            val bounds = bounds
            if (bounds.width() <= 0 || bounds.height() <= 0) return
            paint.shader = LinearGradient(
                0f, bounds.top.toFloat(), 0f, bounds.bottom.toFloat(),
                intArrayOf(
                    withAlpha(baseColor, 132),
                    withAlpha(baseColor, 96),
                    withAlpha(baseColor, 36),
                    withAlpha(baseColor, 0)
                ),
                floatArrayOf(0f, 0.45f, 0.8f, 1f),
                Shader.TileMode.CLAMP
            )
            paint.alpha = alpha
            paint.colorFilter = colorFilter
            val saved = canvas.saveLayer(
                bounds.left.toFloat(), bounds.top.toFloat(),
                bounds.right.toFloat(), bounds.bottom.toFloat(), null
            )
            canvas.drawRect(bounds, paint)
            maskPaint.shader = LinearGradient(
                bounds.left.toFloat(), 0f, bounds.right.toFloat(), 0f,
                intArrayOf(0, Color.BLACK, Color.BLACK, 0),
                floatArrayOf(0f, 0.22f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(bounds, maskPaint)
            canvas.restoreToCount(saved)
        }

        override fun setAlpha(alpha: Int) {
            this.alpha = alpha
            invalidateSelf()
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            this.colorFilter = colorFilter
            invalidateSelf()
        }

        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}

/** [color] dengan saluran alpha diganti [alpha] (0-255). */
private fun withAlpha(color: Int, alpha: Int): Int =
    Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
