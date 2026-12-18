package com.mb.tvlauncher

import android.app.Activity
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast

/**
 * A short message in the launcher's own style (a dark glass pill at the bottom of the screen)
 * instead of Android's toast bubble with the little robot icon.
 */
object LToast {
    private const val TAG = "ltoast"

    @JvmStatic
    fun show(ctx: Context, text: CharSequence) {
        val act = ctx as? Activity
        val root = act?.window?.decorView as? FrameLayout
        if (act == null || root == null || act.isFinishing) {
            // No screen to draw on (for example a message from a background receiver): fall back to the system one.
            Toast.makeText(ctx, text, Toast.LENGTH_SHORT).show()
            return
        }
        val d = act.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        root.findViewWithTag<View>(TAG)?.let { root.removeView(it) }   // one message at a time
        val pill = TextView(act).apply {
            tag = TAG
            this.text = text
            textSize = 16f
            setTextColor(0xFFF1F3F7.toInt())
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            maxWidth = dp(760)
            setPadding(dp(24), dp(12), dp(24), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(26).toFloat()
                setColor(0xF01E232B.toInt())
                setStroke(dp(1), 0x33FFFFFF)
            }
            elevation = dp(12).toFloat()
            alpha = 0f
        }
        root.addView(pill, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(56) })
        pill.animate().alpha(1f).setDuration(180).start()
        val hold = if (text.length > 60) 3800L else 2400L
        pill.postDelayed({
            pill.animate().alpha(0f).setDuration(260).withEndAction { (pill.parent as? FrameLayout)?.removeView(pill) }.start()
        }, hold)
    }
}
