package com.mb.tvlauncher

import android.content.Context
import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import android.widget.FrameLayout

@SuppressLint("ViewConstructor") // Constructed by the launcher with a per-tile corner radius.
class RoundFrame(context: Context, private val radius: Float) : FrameLayout(context) {

    private val path = Path()
    private val rect = RectF()

    init {
        // Use Android's hardware-accelerated rounded outline for normal TVs; retain Path clipping on API 17-20.
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            clipToOutline = true
            outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(view: android.view.View, outline: android.graphics.Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, radius)
                }
            }
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rect.set(0f, 0f, w.toFloat(), h.toFloat())
        path.reset()
        path.addRoundRect(rect, radius, radius, Path.Direction.CW)
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            super.dispatchDraw(canvas)
            return
        }
        val save = canvas.save()
        canvas.clipPath(path)
        super.dispatchDraw(canvas)
        canvas.restoreToCount(save)
    }

    override fun performClick(): Boolean { super.performClick(); return true }
}
