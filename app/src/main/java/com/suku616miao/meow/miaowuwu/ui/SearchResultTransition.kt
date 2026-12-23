package com.suku616miao.meow.miaowuwu.ui

import android.view.View
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.suku616miao.meow.miaowuwu.R
import kotlin.math.roundToLong
import kotlin.math.sqrt

object SearchResultTransition {
    @JvmStatic
    fun show(view: View) {
        // A new response can replace visible rows while the entry animation is still running.
        if (view.getTag(R.id.search_results_shown) == true) return
        view.setTag(R.id.search_results_shown, true)
        view.animate().cancel()
        if (view.visibility != View.VISIBLE) {
            view.alpha = 0f
            view.translationY = 24 * view.resources.displayMetrics.density
        }
        view.visibility = View.VISIBLE
        view.animate().withEndAction(null).alpha(1f).translationY(0f).setDuration(duration(view, 320))
            .setInterpolator(FastOutSlowInInterpolator()).start()
    }

    @JvmStatic
    fun hide(view: View) {
        if (view.getTag(R.id.search_results_shown) == false) return
        view.setTag(R.id.search_results_shown, false)
        if (view.visibility != View.VISIBLE) {
            reset(view)
            return
        }
        view.animate().cancel()
        view.animate().alpha(0f).translationY(16 * view.resources.displayMetrics.density)
            .setDuration(duration(view, 240)).setInterpolator(FastOutSlowInInterpolator())
            .withEndAction { reset(view) }.start()
    }

    @JvmStatic
    fun reset(view: View) {
        view.animate().cancel()
        view.animate().withEndAction(null)
        view.setTag(R.id.search_results_shown, false)
        view.visibility = View.INVISIBLE
        view.alpha = 1f
        view.translationY = 0f
    }

    private fun duration(view: View, baseMillis: Int) =
        (baseMillis * sqrt(UiPreferences.DEFAULT_SPRING_STIFFNESS / UiPreferences.stiffness(view.context))).roundToLong()
}
