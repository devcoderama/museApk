package id.devcoderama.museapk

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Navigasi bawah 4 tab (Akun, Monitor, Sesi, Pengaturan) dengan pil geser
 * yang mengikuti tab aktif — termasuk saat halaman digeser (swipe).
 * Badge angka di tab Sesi menunjukkan jumlah slot yang sedang hangat.
 */
internal class BottomNav(
    activity: Activity,
    appTheme: AppTheme,
    density: Float,
    initialTab: Int,
    private val listener: Listener?
) : FrameLayout(activity) {

    fun interface Listener {
        fun onTabSelected(tab: Int)
    }

    private val theme = appTheme
    private val density = density
    private var active = initialTab
    private val cells = arrayOfNulls<FrameLayout>(TAB_COUNT)
    private val glyphs = arrayOfNulls<NavGlyph>(TAB_COUNT)
    private val labels = arrayOfNulls<TextView>(TAB_COUNT)
    private val badges = arrayOfNulls<TextView>(TAB_COUNT)
    private val colorEvaluator = ArgbEvaluator()
    private val pill: View
    private val row: LinearLayout
    private var pillAnim: ValueAnimator? = null
    private var pillPlaced = false
    private var renderedBadgeCount = -1
    private var swipePosition = Float.NaN

    init {
        setPadding(dp(6), dp(6), dp(6), dp(6))
        background = CardDrawable(theme.pillGlassFill, dp(30).toFloat(), dp(1).toFloat(), theme.pillGlassStroke)
        elevation = dp(14).toFloat()
        outlineAmbientShadowColor = SHADOW_COLOR
        outlineSpotShadowColor = SHADOW_COLOR
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        pill = View(activity).apply {
            val pillBg = GradientDrawable().apply {
                setColor(theme.pillSolidBg)
                cornerRadius = dp(24).toFloat()
            }
            background = pillBg
            layoutParams = LayoutParams(0, 0).apply {
                gravity = Gravity.START or Gravity.TOP
                topMargin = dp(TAB_PENGATURAN)
            }
        }
        addView(pill)
        clipChildren = false
        row = LinearLayout(activity).apply {
            clipChildren = false
            orientation = LinearLayout.HORIZONTAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        addView(row)
        val glyphKinds = intArrayOf(
            NavGlyph.PEOPLE, NavGlyph.PULSE, NavGlyph.CHIP, NavGlyph.GEAR
        )
        val tabLabels = arrayOf("Akun", "Monitor", "Sesi", "Pengaturan")
        for (i in 0 until TAB_COUNT) {
            row.addView(buildCell(activity, i, glyphKinds[i], tabLabels[i]))
        }
        refreshBadges()
    }

    private fun buildCell(activity: Activity, index: Int, glyphKind: Int, label: String): View {
        val isActive = index == active
        val color = if (isActive) theme.pillSolidText else theme.textMuted
        val cell = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f)
            clipChildren = false
        }
        val inner = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(7), 0, dp(7))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            isClickable = true
            setOnClickListener {
                if (index != active) {
                    listener?.onTabSelected(index)
                }
            }
        }
        val glyph = NavGlyph(activity, glyphKind, color).apply {
            layoutParams = LinearLayout.LayoutParams(dp(22), dp(22))
        }
        inner.addView(glyph)
        val labelView = TextView(activity).apply {
            text = Lang.tr(activity, label)
            setTextColor(color)
            textSize = 11.0f
            if (isActive) {
                typeface = Typeface.DEFAULT_BOLD
            }
            setSingleLine(true)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(TAB_SESI) }
        }
        inner.addView(labelView)
        cell.addView(inner)
        if (index == TAB_SESI) {
            val badge = TextView(activity).apply {
                setTextColor(theme.onAccent)
                textSize = 9.0f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                includeFontPadding = false
                setSingleLine(true)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(theme.accent)
                }
                val badgeSize = dp(16)
                layoutParams = LayoutParams(badgeSize, badgeSize).apply {
                    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    leftMargin = dp(11)
                    topMargin = dp(TAB_PENGATURAN)
                }
                visibility = View.GONE
            }
            cell.addView(badge)
            badges[index] = badge
        }
        cells[index] = cell
        glyphs[index] = glyph
        labels[index] = labelView
        return cell
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        val firstCell = cells[TAB_AKUN] ?: return
        if (firstCell.width <= 0) return
        if (!swipePosition.isNaN()) {
            setSwipeProgress(swipePosition)
        } else if (pillAnim == null) {
            seatPill(active)
        }
        pillPlaced = true
    }

    private fun pillWidth(): Int {
        var widest = dp(22)
        for (i in 0 until TAB_COUNT) {
            val label = labels[i] ?: continue
            val paint = Paint(label.paint)
            paint.typeface = Typeface.DEFAULT_BOLD
            val measured = Math.ceil(paint.measureText(label.text.toString()).toDouble()).toInt()
            if (measured > widest) widest = measured
        }
        val wanted = widest + dp(32)
        val maxWidth = (cells[TAB_AKUN]?.width ?: 0) - dp(TAB_COUNT)
        return if (maxWidth > 0 && wanted > maxWidth) maxWidth else wanted
    }

    private fun pillHeight(): Int {
        return (cells[TAB_AKUN]?.height ?: 0) - dp(6)
    }

    private fun seatPill(tab: Int) {
        val cell = cells[tab] ?: return
        if (cell.width <= 0) return
        ensurePillSize()
        pill.x = pillXFor(tab)
    }

    private fun ensurePillSize() {
        val params = pill.layoutParams as LayoutParams
        val width = pillWidth()
        val height = pillHeight()
        if (params.width != width || params.height != height) {
            params.width = width
            params.height = height
            pill.layoutParams = params
        }
    }

    private fun pillXFor(tab: Int): Float {
        val cell = cells[tab] ?: return 0f
        return row.left + cell.left + (cell.width - pillWidth()) / 2.0f
    }

    fun getActive(): Int = active

    fun setSwipeProgress(position: Float) {
        val firstCell = cells[TAB_AKUN] ?: return
        if (firstCell.width <= 0) return
        pillAnim?.cancel()
        pillAnim = null
        swipePosition = position.coerceIn(0.0f, 3.0f)
        ensurePillSize()
        val floor = Math.floor(swipePosition.toDouble()).toInt()
        val next = minOf(TAB_PENGATURAN, floor + 1)
        val fraction = swipePosition - floor
        val fromX = pillXFor(floor)
        pill.x = fromX + (pillXFor(next) - fromX) * fraction
        val rounded = Math.round(swipePosition)
        for (i in 0 until TAB_COUNT) {
            val weight = maxOf(0.0f, 1.0f - Math.abs(swipePosition - i))
            val blended = colorEvaluator.evaluate(weight, theme.textMuted, theme.pillSolidText) as Int
            applyColors(i, blended)
            labels[i]?.typeface = if (i == rounded) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        pillPlaced = true
    }

    fun finishSwipe(tab: Int) {
        swipePosition = Float.NaN
        pillAnim?.cancel()
        pillAnim = null
        active = tab
        seatPill(tab)
        for (i in 0 until TAB_COUNT) {
            applyColors(i, if (i == tab) theme.pillSolidText else theme.textMuted)
            labels[i]?.typeface = if (i == tab) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
    }

    fun setActive(tab: Int, animate: Boolean) {
        swipePosition = Float.NaN
        if (tab == active) return
        val previous = active
        active = tab
        labels[previous]?.typeface = Typeface.DEFAULT
        labels[tab]?.typeface = Typeface.DEFAULT_BOLD
        pillAnim?.cancel()
        pillAnim = null
        val solidText = theme.pillSolidText
        val muted = theme.textMuted
        val targetCell = cells[tab]
        if (!animate || !pillPlaced || targetCell == null || targetCell.width <= 0) {
            seatPill(tab)
            applyColors(previous, muted)
            applyColors(tab, solidText)
            return
        }
        val startX = pill.x
        val endX = pillXFor(tab)
        val evaluator = ArgbEvaluator()
        pillAnim = ValueAnimator.ofFloat(0.0f, 1.0f).apply {
            duration = 250L
            interpolator = NavAnim.EMPHASIZED
            addUpdateListener { valueAnimator ->
                val progress = valueAnimator.animatedValue as Float
                pill.x = startX + (endX - startX) * progress
                applyColors(previous, evaluator.evaluate(progress, solidText, muted) as Int)
                applyColors(tab, evaluator.evaluate(progress, muted, solidText) as Int)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    pillAnim = null
                }

                override fun onAnimationCancel(animation: Animator) {
                    pillAnim = null
                }
            })
            start()
        }
    }

    private fun applyColors(index: Int, color: Int) {
        glyphs[index]?.setColor(color)
        labels[index]?.setTextColor(color)
    }

    fun refreshBadges() {
        setBadge(TAB_SESI, SlotStore.warmSlots(context, SLOT_COUNT).size)
    }

    private fun setBadge(index: Int, count: Int) {
        val badge = badges[index] ?: return
        val changed = renderedBadgeCount >= 0 && renderedBadgeCount != count
        renderedBadgeCount = count
        if (count <= 0) {
            badge.visibility = View.GONE
            return
        }
        badge.text = if (count > 99) "99" else count.toString()
        badge.visibility = View.VISIBLE
        if (changed) {
            MotionFx.badgePop(badge)
        }
    }

    private fun dp(value: Int): Int = Math.round(value * density)

    companion object {
        private const val SLOT_COUNT = 10
        const val TAB_AKUN = 0
        private const val TAB_COUNT = 4
        const val TAB_MONITOR = 1
        const val TAB_PENGATURAN = 3
        const val TAB_SESI = 2
        private const val SHADOW_COLOR = 1073741824
    }

    /** Ikon garis untuk tiap tab, digambar manual dengan Path. */
    private class NavGlyph(context: Context, private val kind: Int, private var color: Int) : View(context) {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val cog = Path()
        private var cogSize = -1.0f

        fun setColor(newColor: Int) {
            if (color != newColor) {
                color = newColor
                invalidate()
            }
        }

        private fun u(value: Float): Float = value / 24.0f

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val width = width.toFloat()
            val height = height.toFloat()
            if (width <= 0f || height <= 0f) return
            val unit = u(width)
            paint.color = color
            paint.style = Paint.Style.STROKE
            val stroke = unit * 2.0f
            paint.strokeWidth = stroke
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            when (kind) {
                PEOPLE -> {
                    canvas.drawCircle(12.0f * unit, 7.0f * unit, 4.0f * unit, paint)
                    val path = Path()
                    val right = 19.0f * unit
                    val bottom = 21.0f * unit
                    path.moveTo(right, bottom)
                    path.lineTo(right, right)
                    val midY = 15.0f * unit
                    val lower = 23.0f * unit
                    path.arcTo(RectF(11.0f * unit, midY, right, lower), 0.0f, -90.0f)
                    path.lineTo(9.0f * unit, midY)
                    val left = 5.0f * unit
                    path.arcTo(RectF(left, midY, 13.0f * unit, lower), 270.0f, -90.0f)
                    path.lineTo(left, bottom)
                    canvas.drawPath(path, paint)
                }
                PULSE -> {
                    val path = Path()
                    val mid = 12.0f * unit
                    path.moveTo(22.0f * unit, mid)
                    path.lineTo(18.0f * unit, mid)
                    path.lineTo(15.0f * unit, 21.0f * unit)
                    path.lineTo(9.0f * unit, 3.0f * unit)
                    path.lineTo(6.0f * unit, mid)
                    path.lineTo(stroke, mid)
                    canvas.drawPath(path, paint)
                }
                GEAR -> {
                    if (cogSize != width) {
                        cogSize = width
                        buildCog(width / 2.0f, height / 2.0f, (width * 0.92f) / 24.0f)
                    }
                    canvas.drawPath(cog, paint)
                }
                else -> {
                    val edge = 4.0f * unit
                    val far = 20.0f * unit
                    canvas.drawRoundRect(RectF(edge, edge, far, far), stroke, stroke, paint)
                    val innerNear = 9.0f * unit
                    val innerFar = 15.0f * unit
                    canvas.drawRect(innerNear, innerNear, innerFar, innerFar, paint)
                    canvas.drawLine(innerNear, stroke, innerNear, edge, paint)
                    canvas.drawLine(innerFar, stroke, innerFar, edge, paint)
                    val outer = 22.0f * unit
                    canvas.drawLine(innerNear, far, innerNear, outer, paint)
                    canvas.drawLine(innerFar, far, innerFar, outer, paint)
                    canvas.drawLine(stroke, innerNear, edge, innerNear, paint)
                    canvas.drawLine(stroke, innerFar, edge, innerFar, paint)
                    canvas.drawLine(far, innerNear, outer, innerNear, paint)
                    canvas.drawLine(far, innerFar, outer, innerFar, paint)
                }
            }
        }

        private fun buildCog(cx: Float, cy: Float, unit: Float) {
            cog.reset()
            val outer = 9.4f * unit
            val inner = 7.3f * unit
            val hole = 3.6f * unit
            val toothEdge = Math.toRadians(9.0)
            val toothSlope = Math.toRadians(15.0)
            var degrees = 0
            while (degrees <= 360) {
                val angle = degrees * (Math.PI * 2.0 / 360.0)
                val phase = Math.abs(((angle + Math.PI / 8.0) % (Math.PI / 4.0)) - Math.PI / 8.0)
                val radius = when {
                    phase <= toothEdge -> outer.toDouble()
                    phase <= toothSlope -> outer + (inner - outer) * ((phase - toothEdge) / (toothSlope - toothEdge))
                    else -> inner.toDouble()
                }
                val shifted = angle - Math.PI / 2.0
                val x = (Math.cos(shifted) * radius).toFloat() + cx
                val y = (radius * Math.sin(shifted)).toFloat() + cy
                if (degrees == 0) {
                    cog.moveTo(x, y)
                } else {
                    cog.lineTo(x, y)
                }
                degrees++
            }
            cog.close()
            cog.addCircle(cx, cy, hole, Path.Direction.CW)
        }

        companion object {
            const val CHIP = 2
            const val GEAR = 4
            const val PEOPLE = 0
            const val PULSE = 1
        }
    }
}
