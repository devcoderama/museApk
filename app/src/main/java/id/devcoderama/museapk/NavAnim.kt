package id.devcoderama.museapk

import android.app.Activity
import android.view.animation.Interpolator
import android.view.animation.PathInterpolator

/** Interpolator dan transisi antar-activity yang dipakai navigasi utama. */
internal object NavAnim {
    val EMPHASIZED: Interpolator = PathInterpolator(0.2f, 0.0f, 0.0f, 1.0f)
    const val PUSH_MS = 300L
    const val TAB_MS = 250L

    fun push(activity: Activity) {
        activity.overridePendingTransition(R.anim.push_in, R.anim.push_out)
    }

    fun pop(activity: Activity) {
        activity.overridePendingTransition(R.anim.pop_in, R.anim.pop_out)
    }
}
