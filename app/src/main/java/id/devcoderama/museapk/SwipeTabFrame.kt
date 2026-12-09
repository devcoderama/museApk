package id.devcoderama.museapk

import android.content.Context
import android.graphics.Rect
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.SeekBar

/**
 * Frame penampung halaman tab yang mengenali gestur geser horizontal untuk
 * berpindah tab. Geser hanya dimulai dari tepi yang aman (bukan di atas
 * kontrol interaktif seperti tombol, kolom teks, seekbar, atau WebView) dan
 * hanya bila gerakannya dominan horizontal.
 */
internal class SwipeTabFrame(context: Context, private val listener: Listener) : FrameLayout(context) {

    interface Listener {
        fun canSwipe(): Boolean
        fun onSwipeDrag(dx: Float)
        fun onSwipeEnd(dx: Float, velocityX: Float)
        fun onSwipeCancel()
    }

    private var activePointerId = -1
    private var directionLockedOut = false
    private var downX = 0f
    private var downY = 0f
    private var dragging = false
    private val edgeGuardPx = resources.displayMetrics.density * 20.0f
    private var gestureBlocked = false
    private var lastDx = 0f
    private var releaseVelocityX = 0f
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var tracking = false
    private var velocityTracker: VelocityTracker? = null

    init {
        clipChildren = true
        clipToPadding = false
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        if (action == MotionEvent.ACTION_DOWN) {
            recycleVelocityTracker()
            velocityTracker = VelocityTracker.obtain()
        }
        velocityTracker?.let { tracker ->
            tracker.addMovement(event)
            if (action == MotionEvent.ACTION_UP && activePointerId != -1) {
                tracker.computeCurrentVelocity(1000)
                releaseVelocityX = tracker.getXVelocity(activePointerId)
            }
        }
        val handled = super.dispatchTouchEvent(event)
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            recycleVelocityTracker()
        }
        return handled
    }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        if (gestureBlocked) {
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                resetGesture()
            }
            return true
        }
        return when (action) {
            MotionEvent.ACTION_DOWN -> {
                beginTracking(event)
                false
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                resetGesture()
                false
            }
            MotionEvent.ACTION_MOVE -> {
                if (dragging) true else maybeStartDrag(event)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (dragging) {
                    cancelDrag()
                    gestureBlocked = true
                    true
                } else {
                    resetGesture()
                    gestureBlocked = true
                    true
                }
            }
            else -> false
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        if (gestureBlocked) {
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                resetGesture()
            }
            return true
        }
        when (action) {
            MotionEvent.ACTION_DOWN -> {
                if (!tracking) beginTracking(event)
            }
            MotionEvent.ACTION_UP -> {
                if (dragging) {
                    updateDrag(event)
                    val dx = lastDx
                    val velocity = releaseVelocityX
                    resetGesture()
                    listener.onSwipeEnd(dx, velocity)
                } else {
                    resetGesture()
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (dragging || maybeStartDrag(event)) {
                    updateDrag(event)
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                if (dragging) {
                    cancelDrag()
                } else {
                    resetGesture()
                }
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (dragging) {
                    cancelDrag()
                }
                gestureBlocked = true
            }
        }
        return true
    }

    private fun beginTracking(event: MotionEvent) {
        resetGesture()
        if (!listener.canSwipe()) return
        val x = event.x
        if (x < edgeGuardPx || x > width - edgeGuardPx ||
            startsOnProtectedControl(event.rawX, event.rawY)
        ) {
            return
        }
        tracking = true
        activePointerId = event.getPointerId(0)
        downX = x
        downY = event.y
        lastDx = 0f
        releaseVelocityX = 0f
    }

    private fun maybeStartDrag(event: MotionEvent): Boolean {
        if (!tracking || directionLockedOut) return false
        val pointerIndex = event.findPointerIndex(activePointerId)
        if (pointerIndex < 0) {
            resetGesture()
            return false
        }
        val dx = event.getX(pointerIndex) - downX
        val dy = event.getY(pointerIndex) - downY
        val absDx = Math.abs(dx)
        val absDy = Math.abs(dy)
        if (absDx <= touchSlop && absDy <= touchSlop) return false
        if (absDy > touchSlop && absDy >= absDx) {
            directionLockedOut = true
            return false
        }
        if (absDx <= touchSlop || absDx < absDy * 1.35f) return false
        dragging = true
        parent?.requestDisallowInterceptTouchEvent(true)
        return true
    }

    private fun updateDrag(event: MotionEvent) {
        val pointerIndex = event.findPointerIndex(activePointerId)
        if (pointerIndex < 0) return
        lastDx = event.getX(pointerIndex) - downX
        listener.onSwipeDrag(lastDx)
    }

    private fun cancelDrag() {
        resetGesture()
        listener.onSwipeCancel()
    }

    private fun resetGesture() {
        tracking = false
        dragging = false
        directionLockedOut = false
        gestureBlocked = false
        activePointerId = -1
        lastDx = 0f
        releaseVelocityX = 0f
    }

    private fun recycleVelocityTracker() {
        velocityTracker?.recycle()
        velocityTracker = null
    }

    private fun startsOnProtectedControl(rawX: Float, rawY: Float): Boolean {
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == View.VISIBLE && isProtectedAt(child, rawX, rawY)) {
                return true
            }
        }
        return false
    }

    private fun isProtectedAt(view: View, rawX: Float, rawY: Float): Boolean {
        if (view.visibility != View.VISIBLE) return false
        if (view is CompoundButton || view is EditText || view is SeekBar ||
            view is HorizontalScrollView || view is WebView
        ) {
            val rect = Rect()
            return view.getGlobalVisibleRect(rect) &&
                rect.contains(Math.round(rawX), Math.round(rawY))
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                if (isProtectedAt(view.getChildAt(i), rawX, rawY)) return true
            }
        }
        return false
    }
}
