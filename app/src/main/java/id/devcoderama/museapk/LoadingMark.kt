package id.devcoderama.museapk

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.view.animation.PathInterpolator

/**
 * Indikator loading: cincin berputar dengan denyut di tengah dan glyph aplikasi.
 * Animator hanya berjalan saat view menempel dan terlihat.
 */
internal class LoadingMark(context: Context) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val oval = RectF()
    private var animator: ValueAnimator? = null
    private var phase = 0f

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncAnimator()
    }

    override fun onDetachedFromWindow() {
        stopAnimator()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        syncAnimator()
    }

    private fun syncAnimator() {
        if (isAttachedToWindow && visibility == View.VISIBLE) {
            startAnimator()
        } else {
            stopAnimator()
        }
    }

    private fun startAnimator() {
        if (animator != null) return
        animator = ValueAnimator.ofFloat(0.0f, 1.0f).apply {
            duration = TURN_MS
            repeatCount = ValueAnimator.INFINITE
            interpolator = PathInterpolator(0.42f, 0.0f, 0.58f, 1.0f)
            addUpdateListener { valueAnimator ->
                phase = valueAnimator.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun stopAnimator() {
        animator?.cancel()
        animator = null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val width = width.toFloat()
        val height = height.toFloat()
        if (width <= 0f || height <= 0f) return
        val density = resources.displayMetrics.density
        val cx = width / 2.0f
        val cy = height / 2.0f
        val radius = minOf(width, height) / 2.0f
        val theme = AppTheme.of(context)
        val pulse = Math.sin(phase.toDouble() * Math.PI * 2.0)
        paint.style = Paint.Style.FILL
        paint.color = theme.accent
        paint.alpha = (((pulse * 0.5) + 0.5) * 22.0 + 30.0).toInt()
        canvas.drawCircle(cx, cy, ((0.1 * pulse) + 0.8).toFloat() * radius, paint)
        val strokeWidth = maxOf(2.0f, density * 2.4f)
        val ringRadius = radius - strokeWidth
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = strokeWidth
        paint.strokeCap = Paint.Cap.ROUND
        oval.set(cx - ringRadius, cy - ringRadius, cx + ringRadius, cy + ringRadius)
        paint.color = theme.accent
        paint.alpha = 42
        canvas.drawCircle(cx, cy, ringRadius, paint)
        paint.alpha = 255
        canvas.drawArc(oval, (phase * 360.0f) - 90.0f, 110.0f, false, paint)
        val glyph = Brand.glyphBitmap(context, theme.dark)
        if (glyph != null) {
            val half = (radius * 1.02f) / 2.0f
            val dest = RectF(cx - half, cy - half, cx + half, cy + half)
            paint.style = Paint.Style.FILL
            paint.alpha = 255
            canvas.drawBitmap(glyph, null, dest, paint)
        }
    }

    companion object {
        private const val TURN_MS = 1050L
    }
}
