package id.devcoderama.museapk

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable

/**
 * Latar aurora: warna dasar tema ditimpa tiga cahaya radial (ungu di kiri atas,
 * teal di kanan, magenta di bawah) yang posisinya mengikuti ukuran bounds.
 * Bila [dimmed] true, veil gelap digambar di atasnya supaya konten terbaca.
 */
internal class AuroraBackground(
    private val theme: AppTheme,
    private val dimmed: Boolean
) : Drawable() {

    private val basePaint = Paint()
    private val veilPaint = Paint()
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var violetGlow: RadialGradient? = null
    private var tealGlow: RadialGradient? = null
    private var magentaGlow: RadialGradient? = null
    private var paintedBounds: Rect? = null

    init {
        basePaint.color = theme.bg
        veilPaint.color = (theme.bg and 0x00FFFFFF) or ((if (theme.dark) 180 else 166) shl 24)
    }

    override fun draw(canvas: Canvas) {
        val bounds = bounds
        if (bounds.width() <= 0 || bounds.height() <= 0) return
        if (paintedBounds == null || paintedBounds != bounds) {
            buildShaders(bounds)
            paintedBounds = Rect(bounds)
        }
        canvas.drawRect(bounds, basePaint)
        glowPaint.shader = violetGlow
        canvas.drawRect(bounds, glowPaint)
        glowPaint.shader = tealGlow
        canvas.drawRect(bounds, glowPaint)
        glowPaint.shader = magentaGlow
        canvas.drawRect(bounds, glowPaint)
        glowPaint.shader = null
        if (dimmed) {
            canvas.drawRect(bounds, veilPaint)
        }
    }

    /** Membangun ulang tiga gradasi radial untuk ukuran [rect] yang baru. */
    private fun buildShaders(rect: Rect) {
        val w = rect.width().toFloat()
        val h = rect.height().toFloat()
        val left = rect.left.toFloat()
        val top = rect.top.toFloat()
        when {
            theme.isObsidianLime() -> {
                violetGlow = RadialGradient(left + 0.08f * w, top, w * 1.05f,
                    intArrayOf(1087831871, 14090047), floatArrayOf(0f, 0.62f), Shader.TileMode.CLAMP)
                tealGlow = RadialGradient(left + w, top + 0.26f * h, w * 1.02f,
                    intArrayOf(859791890, 4153874), floatArrayOf(0f, 0.58f), Shader.TileMode.CLAMP)
                magentaGlow = RadialGradient(left + 0.55f * w, top + h * 1.08f, w * 1.18f,
                    intArrayOf(651624255, 14090047), floatArrayOf(0f, 0.6f), Shader.TileMode.CLAMP)
            }
            theme.dark -> {
                violetGlow = RadialGradient(left + 0.08f * w, top, w * 1.12f,
                    intArrayOf(-646164993, 8146431), floatArrayOf(0f, 0.62f), Shader.TileMode.CLAMP)
                tealGlow = RadialGradient(left + w, top + 0.26f * h, w * 1.08f,
                    intArrayOf(-1089559113, 959927), floatArrayOf(0f, 0.58f), Shader.TileMode.CLAMP)
                magentaGlow = RadialGradient(left + 0.55f * w, top + h * 1.08f, w * 1.28f,
                    intArrayOf(-1931794569, 14362487), floatArrayOf(0f, 0.6f), Shader.TileMode.CLAMP)
            }
            else -> {
                violetGlow = RadialGradient(left + 0.08f * w, top, w * 1.12f,
                    intArrayOf(1940360186, 10980346), floatArrayOf(0f, 0.62f), Shader.TileMode.CLAMP)
                tealGlow = RadialGradient(left + w, top + 0.26f * h, w * 1.08f,
                    intArrayOf(1496175807, 3003583), floatArrayOf(0f, 0.58f), Shader.TileMode.CLAMP)
                magentaGlow = RadialGradient(left + 0.55f * w, top + h * 1.08f, w * 1.28f,
                    intArrayOf(1643410102, 16020150), floatArrayOf(0f, 0.6f), Shader.TileMode.CLAMP)
            }
        }
    }

    override fun setAlpha(alpha: Int) {
        basePaint.alpha = alpha
        veilPaint.alpha = alpha
        glowPaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        basePaint.colorFilter = colorFilter
        veilPaint.colorFilter = colorFilter
        glowPaint.colorFilter = colorFilter
    }

    override fun getOpacity(): Int = PixelFormat.OPAQUE
}
