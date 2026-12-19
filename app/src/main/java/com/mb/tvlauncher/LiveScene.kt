package com.mb.tvlauncher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A moving background drawn with maths instead of a video: a very small picture (96 x 54 dots) is
 * recalculated about 15 times a second and stretched over the screen, which also makes it soft.
 * That keeps it light enough for a TV box. Scenes: aurora, waves (sunset sea), nebula, ocean.
 */
class LiveScene(context: Context, var kind: String = "aurora") : View(context) {
    companion object {
        val KINDS = listOf("aurora" to "Aurora", "waves" to "Sunset waves", "nebula" to "Nebula", "ocean" to "Ocean glow")
        fun label(kind: String) = KINDS.firstOrNull { it.first == kind }?.second ?: "Off"
        // Settings > Animations > Speed: how fast the scene moves.
        fun speed(context: Context): Float = when (context.getSharedPreferences("home", Context.MODE_PRIVATE).getInt("anim_speed", 1)) { 0 -> 0.45f; 2 -> 1.8f; else -> 1f }
    }

    private val w = 96
    private val h = 54
    private val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    private val px = IntArray(w * h)
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val dst = Rect()
    private val handler = Handler(Looper.getMainLooper())
    private val start = SystemClock.uptimeMillis()
    private var running = false
    private var speed = 1f
    private val dimPaint = Paint()

    /** 0 = normal, up to 1 = darker (the home screen dims the background while a panel is open). */
    var dim = 0f
        set(v) { field = v; invalidate() }

    private val frame = object : Runnable {
        override fun run() {
            if (!running) return
            render((SystemClock.uptimeMillis() - start) / 1000f * speed)
            invalidate()
            handler.postDelayed(this, 66)
        }
    }

    /** false = draw one still picture instead of moving (Settings > Animations switched off). */
    var animated = true

    fun startScene() {
        if (!animated) { render(0f); invalidate(); return }
        if (!running) { speed = speed(context); running = true; handler.post(frame) }
    }
    fun stopScene() { running = false; handler.removeCallbacks(frame) }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (visibility == VISIBLE) startScene() }
    override fun onDetachedFromWindow() { stopScene(); super.onDetachedFromWindow() }
    override fun onWindowVisibilityChanged(v: Int) { super.onWindowVisibilityChanged(v); if (v == VISIBLE && visibility == VISIBLE) startScene() else stopScene() }
    override fun onVisibilityChanged(changed: View, v: Int) { super.onVisibilityChanged(changed, v); if (v == VISIBLE) startScene() else stopScene() }

    override fun onDraw(canvas: Canvas) {
        dst.set(0, 0, width, height)
        canvas.drawBitmap(bmp, null, dst, paint)
        if (dim > 0.01f) { dimPaint.color = Color.argb((dim * 255).toInt().coerceIn(0, 255), 0, 0, 0); canvas.drawRect(dst, dimPaint) }
    }

    private fun c(v: Float) = (v * 255f).toInt().coerceIn(0, 255)
    private fun rgb(r: Float, g: Float, b: Float) = (0xFF shl 24) or (c(r) shl 16) or (c(g) shl 8) or c(b)

    private fun render(t: Float) {
        for (j in 0 until h) {
            val y = j / (h - 1f)
            for (i in 0 until w) {
                val x = i / (w - 1f)
                val xa = x * 1.78f
                px[j * w + i] = when (kind) {
                    "waves" -> waves(xa, y, t)
                    "nebula" -> nebula(xa, y, t)
                    "ocean" -> ocean(xa, y, t)
                    else -> aurora(xa, y, t)
                }
            }
        }
        bmp.setPixels(px, 0, w, 0, 0, w, h)
    }

    // Green and violet curtains of light over a dark blue night sky.
    private fun aurora(x: Float, y: Float, t: Float): Int {
        var r = 0.02f + 0.03f * y; var g = 0.04f + 0.05f * y; var b = 0.12f + 0.12f * y
        for (k in 0..2) {
            val centre = 0.30f + 0.10f * k + 0.12f * sin(x * 1.9f + t * 0.35f + k * 2.1f) + 0.04f * sin(x * 4.3f - t * 0.22f + k)
            val d = abs(y - centre)
            val a = exp(-d * d * 55f) * (0.55f + 0.45f * sin(x * 3.1f - t * 0.5f + k * 1.3f))
            when (k) { 0 -> { r += 0.10f * a; g += 0.95f * a; b += 0.55f * a }
                1 -> { r += 0.25f * a; g += 0.70f * a; b += 0.90f * a }
                else -> { r += 0.70f * a; g += 0.25f * a; b += 0.85f * a } }
        }
        return rgb(r, g, b)
    }

    // A warm sky with a low sun and layers of sea that slide sideways.
    private fun waves(x: Float, y: Float, t: Float): Int {
        var r = 0.95f - 0.55f * y; var g = 0.45f - 0.30f * y; var b = 0.35f + 0.25f * y
        val dx = x - 0.89f; val dy = y - 0.52f
        val sun = exp(-(dx * dx + dy * dy) * 14f)
        r += 0.5f * sun; g += 0.35f * sun; b += 0.1f * sun
        for (k in 0..3) {
            val line = 0.56f + 0.09f * k + 0.018f * sin(x * (5f + k) + t * (0.5f + 0.15f * k) + k * 1.7f)
            if (y > line) { val s = 0.30f - 0.06f * k; r = 0.10f * s + 0.05f; g = 0.22f * s + 0.08f; b = 0.45f * s + 0.18f + 0.10f * sun }
        }
        return rgb(r, g, b)
    }

    // Slow drifting clouds of pink, blue and violet.
    private fun nebula(x: Float, y: Float, t: Float): Int {
        val v = sin(x * 3.2f + t * 0.30f) + sin(y * 4.1f - t * 0.25f) + sin((x + y) * 2.6f + t * 0.20f) + sin(sqrt(x * x + y * y) * 4.8f - t * 0.35f)
        val n = (v + 4f) / 8f
        val r = 0.10f + 0.65f * n * n
        val g = 0.05f + 0.20f * n
        val b = 0.25f + 0.60f * (1f - 0.5f * n)
        return rgb(r, g, b)
    }

    // Blue water with moving points of light, like sun on a pool.
    private fun ocean(x: Float, y: Float, t: Float): Int {
        val v = sin(x * 9f + t * 0.8f + sin(y * 5f + t * 0.4f)) * sin(y * 8f - t * 0.6f + sin(x * 4f - t * 0.3f))
        val glow = (v * 0.5f + 0.5f).let { it * it * it }
        return rgb(0.03f + 0.25f * glow, 0.22f + 0.45f * glow + 0.15f * y, 0.45f + 0.45f * glow)
    }
}
