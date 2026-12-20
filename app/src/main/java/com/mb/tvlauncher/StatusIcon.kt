package com.mb.tvlauncher

import android.content.Context
import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

@SuppressLint("ViewConstructor") // Directly created by the programmatic launcher UI.
class StatusIcon(context: Context, private val kind: Int) : View(context) {

    // Slightly lower the white icon brightness in Dark mode while keeping its shape and contrast.
    private val baseInk = if (LauncherAppearance.isDark(context)) 0xD9FFFFFF.toInt() else Color.WHITE

    companion object {
        const val WIFI = 0
        const val LAN = 1
        const val BLUETOOTH = 2
        const val GEAR = 3
        const val VOLUME = 4
        const val INPUT = 5
        const val HDMI = 6
        const val AV = 7
        const val VGA = 8
        const val ANTENNA = 9
        const val CONTROL_CENTER = 10
        const val SEARCH = 11
        const val ACCESSIBILITY = 12
        const val DND = 13
        const val GAMEPAD = 14
        const val AIRPLAY = 15
        const val RECENTS = 16
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = baseInk
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = baseInk }
    private val rect = RectF()
    private val path = Path()

    // Lets a parent tile turn the icon dark when the tile itself turns white.
    fun setInk(c: Int) { paint.color = c; fill.color = c; invalidate() }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        paint.strokeWidth = w * 0.09f
        when (kind) {
            WIFI -> {
                val cx = w / 2f
                val cy = h * 0.82f
                for (i in 1..3) {
                    val r = w * 0.2f * i
                    rect.set(cx - r, cy - r, cx + r, cy + r)
                    c.drawArc(rect, 225f, 90f, false, paint)
                }
                c.drawCircle(cx, cy, w * 0.06f, fill)
            }
            LAN -> {
                val s = w * 0.26f
                c.drawRect(w / 2 - s / 2, h * 0.08f, w / 2 + s / 2, h * 0.08f + s, paint)
                c.drawRect(w * 0.04f, h * 0.68f, w * 0.04f + s, h * 0.68f + s, paint)
                c.drawRect(w * 0.96f - s, h * 0.68f, w * 0.96f, h * 0.68f + s, paint)
                c.drawLine(w / 2, h * 0.08f + s, w / 2, h * 0.52f, paint)
                c.drawLine(w * 0.04f + s / 2, h * 0.68f, w * 0.04f + s / 2, h * 0.52f, paint)
                c.drawLine(w * 0.96f - s / 2, h * 0.68f, w * 0.96f - s / 2, h * 0.52f, paint)
                c.drawLine(w * 0.04f + s / 2, h * 0.52f, w * 0.96f - s / 2, h * 0.52f, paint)
            }
            GEAR -> {
                val cx = w / 2f
                val cy = h / 2f
                // The reference design Settings gear: toothed ring with a round opening and three spokes meeting in a hub.
                val r = w * 0.48f
                val gear = path
                gear.reset()
                gear.fillType = Path.FillType.EVEN_ODD
                val teeth = 14
                val pitch = Math.PI * 2 / teeth
                for (i in 0 until teeth) {
                    val a = pitch * i
                    val pts = arrayOf(doubleArrayOf(a - 0.30 * pitch, 0.86), doubleArrayOf(a - 0.20 * pitch, 1.0), doubleArrayOf(a + 0.20 * pitch, 1.0), doubleArrayOf(a + 0.30 * pitch, 0.86))
                    for ((j, p) in pts.withIndex()) {
                        val x = (cx + Math.cos(p[0]) * r * p[1]).toFloat(); val y = (cy + Math.sin(p[0]) * r * p[1]).toFloat()
                        if (i == 0 && j == 0) gear.moveTo(x, y) else gear.lineTo(x, y)
                    }
                }
                gear.close()
                gear.addCircle(cx, cy, r * 0.62f, Path.Direction.CW)
                c.drawPath(gear, fill)
                // three spokes (down, up-left, up-right) and the hub
                val spokeW = r * 0.13f
                for (deg in intArrayOf(90, 210, 330)) {
                    val ang = Math.toRadians(deg.toDouble())
                    c.drawLine(cx, cy, (cx + Math.cos(ang) * r * 0.62f).toFloat(), (cy + Math.sin(ang) * r * 0.62f).toFloat(),
                        android.graphics.Paint(fill).apply { style = Paint.Style.STROKE; strokeWidth = spokeW; strokeCap = Paint.Cap.BUTT })
                }
                c.drawCircle(cx, cy, r * 0.17f, fill)
            }
            CONTROL_CENTER -> {
                // Two horizontal toggles, one above the other (landscape), like the reference Control Center icon.
                val trackHeight = h * 0.24f
                for (i in 0..1) {
                    val y = h * (0.32f + 0.36f * i)
                    rect.set(w * 0.10f, y - trackHeight / 2f, w * 0.90f, y + trackHeight / 2f)
                    c.drawRoundRect(rect, trackHeight / 2f, trackHeight / 2f, paint)
                    val knobX = if (i == 0) w * 0.70f else w * 0.30f
                    c.drawCircle(knobX, y, trackHeight * 0.34f, fill)
                }
            }
            SEARCH -> {
                // A magnifier icon opens the quick app list from the Control Center.
                c.drawCircle(w * 0.42f, h * 0.42f, w * 0.25f, paint)
                c.drawLine(w * 0.60f, h * 0.60f, w * 0.88f, h * 0.88f, paint)
            }
            AIRPLAY -> {
                // The outlined screen and solid triangle match the familiar AirPlay receiver mark.
                rect.set(w * 0.16f, h * 0.10f, w * 0.84f, h * 0.58f)
                c.drawRoundRect(rect, w * 0.06f, w * 0.06f, paint)
                path.reset()
                path.moveTo(w * 0.50f, h * 0.44f)
                path.lineTo(w * 0.84f, h * 0.90f)
                path.lineTo(w * 0.16f, h * 0.90f)
                path.close()
                c.drawPath(path, fill)
            }
            RECENTS -> {
                // Two stacked cards: the recent apps.
                path.reset()
                path.moveTo(w * 0.30f, h * 0.30f); path.lineTo(w * 0.30f, h * 0.18f)
                path.lineTo(w * 0.86f, h * 0.18f); path.lineTo(w * 0.86f, h * 0.62f); path.lineTo(w * 0.74f, h * 0.62f)
                c.drawPath(path, paint)
                rect.set(w * 0.14f, h * 0.36f, w * 0.70f, h * 0.84f)
                c.drawRoundRect(rect, w * 0.07f, w * 0.07f, paint)
            }
            ACCESSIBILITY -> {
                // Simple person glyph for the TV's built-in accessibility settings shortcut.
                c.drawCircle(w * 0.5f, h * 0.16f, w * 0.07f, fill)
                c.drawLine(w * 0.5f, h * 0.26f, w * 0.5f, h * 0.62f, paint)
                c.drawLine(w * 0.2f, h * 0.35f, w * 0.8f, h * 0.35f, paint)
                c.drawLine(w * 0.5f, h * 0.6f, w * 0.25f, h * 0.92f, paint)
                c.drawLine(w * 0.5f, h * 0.6f, w * 0.75f, h * 0.92f, paint)
            }
            DND -> {
                // A crescent moon marks Do Not Disturb without relying on a missing TV font glyph.
                path.reset()
                path.moveTo(w * 0.66f, h * 0.08f)
                path.cubicTo(w * 0.35f, h * 0.08f, w * 0.12f, h * 0.30f, w * 0.12f, h * 0.54f)
                path.cubicTo(w * 0.12f, h * 0.81f, w * 0.35f, h * 0.98f, w * 0.64f, h * 0.92f)
                path.cubicTo(w * 0.44f, h * 0.75f, w * 0.38f, h * 0.56f, w * 0.42f, h * 0.39f)
                path.cubicTo(w * 0.45f, h * 0.24f, w * 0.53f, h * 0.14f, w * 0.66f, h * 0.08f)
                path.close()
                c.drawPath(path, fill)
            }
            GAMEPAD -> {
                // A compact gamepad shape fills the first small shortcut bubble like the reference.
                rect.set(w * 0.08f, h * 0.28f, w * 0.92f, h * 0.78f)
                c.drawRoundRect(rect, h * 0.25f, h * 0.25f, paint)
                c.drawLine(w * 0.28f, h * 0.42f, w * 0.28f, h * 0.65f, paint)
                c.drawLine(w * 0.17f, h * 0.535f, w * 0.39f, h * 0.535f, paint)
                c.drawCircle(w * 0.69f, h * 0.47f, w * 0.035f, fill)
                c.drawCircle(w * 0.79f, h * 0.61f, w * 0.035f, fill)
            }
            VOLUME -> {
                val sp = path
                sp.reset()
                sp.moveTo(w * 0.08f, h * 0.38f)
                sp.lineTo(w * 0.28f, h * 0.38f)
                sp.lineTo(w * 0.50f, h * 0.18f)
                sp.lineTo(w * 0.50f, h * 0.82f)
                sp.lineTo(w * 0.28f, h * 0.62f)
                sp.lineTo(w * 0.08f, h * 0.62f)
                sp.close()
                c.drawPath(sp, fill)
                for (i in 1..2) {
                    val r = w * 0.17f * i
                    rect.set(w * 0.5f - r, h / 2 - r, w * 0.5f + r, h / 2 + r)
                    c.drawArc(rect, -45f, 90f, false, paint)
                }
            }
            INPUT -> {
                // A screen with an arrow coming in from the left (TV source / input).
                val r = w * 0.10f
                rect.set(w * 0.34f, h * 0.16f, w * 0.94f, h * 0.84f)
                c.drawRoundRect(rect, r, r, paint)
                val cy = h / 2f
                c.drawLine(w * 0.06f, cy, w * 0.64f, cy, paint)
                val head = path
                head.reset()
                head.moveTo(w * 0.48f, cy - h * 0.16f)
                head.lineTo(w * 0.64f, cy)
                head.lineTo(w * 0.48f, cy + h * 0.16f)
                c.drawPath(head, paint)
            }
            HDMI -> {
                val p = path
                p.reset()
                p.moveTo(w * 0.08f, h * 0.28f); p.lineTo(w * 0.92f, h * 0.28f); p.lineTo(w * 0.92f, h * 0.54f)
                p.lineTo(w * 0.76f, h * 0.76f); p.lineTo(w * 0.24f, h * 0.76f); p.lineTo(w * 0.08f, h * 0.54f); p.close()
                c.drawPath(p, paint)
                c.drawLine(w * 0.3f, h * 0.42f, w * 0.7f, h * 0.42f, paint)
            }
            AV -> {
                val old = fill.color
                val cy = h * 0.5f; val r = w * 0.14f
                fill.color = Color.rgb(255, 214, 10); c.drawCircle(w * 0.2f, cy, r, fill)
                fill.color = Color.WHITE; c.drawCircle(w * 0.5f, cy, r, fill)
                fill.color = Color.rgb(255, 69, 58); c.drawCircle(w * 0.8f, cy, r, fill)
                fill.color = old
            }
            VGA -> {
                val p = path
                p.reset()
                p.moveTo(w * 0.06f, h * 0.26f); p.lineTo(w * 0.94f, h * 0.26f); p.lineTo(w * 0.80f, h * 0.74f); p.lineTo(w * 0.20f, h * 0.74f); p.close()
                c.drawPath(p, paint)
                for (i in 0 until 5) c.drawCircle(w * (0.22f + 0.14f * i), h * 0.42f, w * 0.03f, fill)
                for (i in 0 until 4) c.drawCircle(w * (0.29f + 0.14f * i), h * 0.58f, w * 0.03f, fill)
            }
            ANTENNA -> {
                c.drawLine(w * 0.5f, h * 0.34f, w * 0.26f, h * 0.92f, paint)
                c.drawLine(w * 0.5f, h * 0.34f, w * 0.74f, h * 0.92f, paint)
                c.drawLine(w * 0.34f, h * 0.72f, w * 0.66f, h * 0.72f, paint)
                c.drawCircle(w * 0.5f, h * 0.28f, w * 0.05f, fill)
                for (i in 1..2) {
                    val r = w * 0.16f * i
                    rect.set(w * 0.5f - r, h * 0.28f - r, w * 0.5f + r, h * 0.28f + r)
                    c.drawArc(rect, 205f, 130f, false, paint)
                }
            }
            else -> {
                val p = path
                p.reset()
                p.moveTo(w * 0.28f, h * 0.30f)
                p.lineTo(w * 0.72f, h * 0.70f)
                p.lineTo(w * 0.50f, h * 0.90f)
                p.lineTo(w * 0.50f, h * 0.10f)
                p.lineTo(w * 0.72f, h * 0.30f)
                p.lineTo(w * 0.28f, h * 0.70f)
                c.drawPath(p, paint)
            }
        }
    }
}
