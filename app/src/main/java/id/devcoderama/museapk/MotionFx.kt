package id.devcoderama.museapk

import android.view.View
import android.view.animation.OvershootInterpolator

/** Animasi mikro untuk badge dan pergantian teks status. */
internal object MotionFx {

    fun badgePop(view: View?) {
        if (view == null) return
        view.animate().cancel()
        view.scaleX = 0.55f
        view.scaleY = 0.55f
        view.alpha = 0f
        view.animate()
            .scaleX(1.0f).scaleY(1.0f).alpha(1.0f)
            .setDuration(220L)
            .setInterpolator(OvershootInterpolator(1.35f))
            .start()
    }

    fun textSwapIn(view: View?) {
        if (view == null) return
        val offset = view.resources.displayMetrics.density * 5.0f
        view.animate().cancel()
        view.alpha = 0f
        view.translationY = offset
        view.animate()
            .alpha(1.0f).translationY(0.0f)
            .setDuration(190L)
            .setInterpolator(NavAnim.EMPHASIZED)
            .start()
    }
}
