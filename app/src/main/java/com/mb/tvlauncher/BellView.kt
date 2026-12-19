package com.mb.tvlauncher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

/** A small white bell with a red dot, drawn in code. Used for the notifications button at the top of the home screen. */
class BellView(c: Context, private val dot: Boolean = true) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        p.style = Paint.Style.FILL; p.color = Color.WHITE
        // dome and flared bottom
        val bell = Path().apply {
            moveTo(w * 0.18f, h * 0.74f)
            quadTo(w * 0.28f, h * 0.62f, w * 0.28f, h * 0.42f)
            cubicTo(w * 0.28f, h * 0.2f, w * 0.72f, h * 0.2f, w * 0.72f, h * 0.42f)
            quadTo(w * 0.72f, h * 0.62f, w * 0.82f, h * 0.74f)
            close()
        }
        cv.drawPath(bell, p)
        cv.drawRoundRect(RectF(w * 0.46f, h * 0.12f, w * 0.54f, h * 0.24f), w * 0.04f, w * 0.04f, p)   // top knob
        cv.drawOval(RectF(w * 0.4f, h * 0.76f, w * 0.6f, h * 0.92f), p)                                  // clapper
        if (dot) {
            p.color = 0xFFFF3B30.toInt(); cv.drawCircle(w * 0.78f, h * 0.2f, w * 0.17f, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = w * 0.05f; p.color = 0x66000000; cv.drawCircle(w * 0.78f, h * 0.2f, w * 0.17f, p)
        }
    }
}
