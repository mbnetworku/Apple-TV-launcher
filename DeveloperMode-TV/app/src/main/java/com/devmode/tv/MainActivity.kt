package com.devmode.tv

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Developer Mode: one screen that turns Android's hidden "Developer options" on.
 * It shows three steps with live ticks and one big button that does the next useful thing:
 *  1. switch Developer options on directly (works if the permission was granted with adb),
 *  2. open About and let the helper press "Build" 7 times (needs the helper switched on once),
 *  3. otherwise open the Accessibility screen so the helper can be switched on.
 */
class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var stepViews: List<StepRow>
    private lateinit var button: TextView
    private lateinit var hint: TextView
    private var started = false   // the user pressed the button and the helper is working

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    // One row of the checklist: a round number or tick, a title and a short line under it.
    private inner class StepRow(number: Int, title: String) {
        val view = LinearLayout(this@MainActivity)
        private val badge = TextView(this@MainActivity)
        private val titleView = TextView(this@MainActivity)
        private val subView = TextView(this@MainActivity)
        private val num = number
        init {
            view.orientation = LinearLayout.HORIZONTAL
            view.gravity = Gravity.CENTER_VERTICAL
            view.setPadding(dp(18), dp(12), dp(18), dp(12))
            view.background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(0xCC262D38.toInt()) }
            badge.gravity = Gravity.CENTER
            badge.textSize = 16f
            badge.typeface = Typeface.DEFAULT_BOLD
            view.addView(badge, LinearLayout.LayoutParams(dp(34), dp(34)))
            val col = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
            titleView.text = title
            titleView.textSize = 18f
            titleView.setTextColor(0xFFF1F3F7.toInt())
            titleView.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            subView.textSize = 13f
            subView.setTextColor(0xFFABB4C2.toInt())
            col.addView(titleView); col.addView(subView)
            view.addView(col, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(16) })
        }
        fun set(done: Boolean, sub: String) {
            subView.text = sub
            badge.text = if (done) "✓" else num.toString()
            badge.setTextColor(if (done) Color.WHITE else 0xFFABB4C2.toInt())
            badge.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (done) 0xFF34C759.toInt() else 0x33FFFFFF)
            }
        }
    }

    // The big rounded icon tile on the left (drawn in code so there is no image to load).
    private inner class IconTile(ctx: Context) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val r = RectF()
        override fun onDraw(c: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            p.shader = LinearGradient(0f, 0f, w, h, 0xFF0EA5A4.toInt(), 0xFF1D3FB8.toInt(), Shader.TileMode.CLAMP)
            r.set(0f, 0f, w, h)
            c.drawRoundRect(r, w * 0.24f, w * 0.24f, p)
            p.shader = null
            p.style = Paint.Style.STROKE
            p.strokeWidth = w * 0.058f
            p.strokeCap = Paint.Cap.ROUND
            p.strokeJoin = Paint.Join.ROUND
            p.color = Color.WHITE
            val path = android.graphics.Path()
            path.moveTo(w * 0.39f, h * 0.35f); path.lineTo(w * 0.24f, h * 0.5f); path.lineTo(w * 0.39f, h * 0.65f)
            path.moveTo(w * 0.61f, h * 0.35f); path.lineTo(w * 0.76f, h * 0.5f); path.lineTo(w * 0.61f, h * 0.65f)
            c.drawPath(path, p)
            p.color = 0xCCFFFFFF.toInt()
            c.drawLine(w * 0.555f, h * 0.31f, w * 0.445f, h * 0.69f, p)
            p.style = Paint.Style.FILL
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(this).apply { clipChildren = false; clipToPadding = false }
        root.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFF0B1020.toInt(), 0xFF1A2250.toInt()))

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(64), dp(40), dp(64), dp(32))
            clipChildren = false; clipToPadding = false
        }
        // Left: big icon, name and one line of explanation (like the Apple TV Home settings).
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        left.addView(IconTile(this), LinearLayout.LayoutParams(dp(150), dp(150)))
        left.addView(TextView(this).apply {
            text = "Developer Mode"; textSize = 30f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setPadding(0, dp(22), 0, 0)
        })
        left.addView(TextView(this).apply {
            text = "Turns on Android’s hidden Developer options"; textSize = 16f
            setTextColor(0xFFABB4C2.toInt()); gravity = Gravity.CENTER; setPadding(dp(16), dp(8), dp(16), 0)
        })
        content.addView(left, LinearLayout.LayoutParams(0, -1, 4f))

        // Right: the three steps, the main button and a tip.
        val right = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL; clipChildren = false; clipToPadding = false; setPadding(dp(10), 0, dp(10), 0) }
        stepViews = listOf(
            StepRow(1, "Switch on the helper"),
            StepRow(2, "Press Build 7 times"),
            StepRow(3, "Developer options are on")
        )
        stepViews.forEach { right.addView(it.view, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }) }

        button = TextView(this).apply {
            textSize = 20f
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            isFocusable = true; isFocusableInTouchMode = true; isClickable = true
            setPadding(dp(28), dp(14), dp(28), dp(14))
            paint.isFakeBoldText = false
        }
        styleButton(false)
        button.setOnFocusChangeListener { _, has ->
            styleButton(has)
            button.animate().scaleX(if (has) 1.04f else 1f).scaleY(if (has) 1.04f else 1f).setDuration(140).start()
        }
        right.addView(button, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })

        hint = TextView(this).apply {
            textSize = 13f; setTextColor(0xFF8F99AA.toInt()); setPadding(dp(6), dp(18), dp(6), 0)
            text = "Nothing happens? Open Settings › Device Preferences › About and press OK on “Build” (or “Build number”, " +
                "“Android TV OS build”) seven times, quickly."
        }
        right.addView(hint)
        content.addView(right, LinearLayout.LayoutParams(0, -1, 6f))

        root.addView(content, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        button.requestFocus()
    }

    private fun styleButton(focused: Boolean) {
        button.background = GradientDrawable().apply {
            cornerRadius = dp(30).toFloat()
            setColor(if (focused) 0xFFF2F2F5.toInt() else 0xFF2D6BFF.toInt())
        }
        button.setTextColor(if (focused) 0xFF111111.toInt() else Color.WHITE)
    }

    // Refresh the ticks now and once a second while the screen is open (the helper can be switched on in another screen).
    override fun onResume() { super.onResume(); refresh(); handler.postDelayed(tick, 1000) }
    override fun onPause() { super.onPause(); handler.removeCallbacks(tick) }
    private val tick = object : Runnable { override fun run() { refresh(); handler.postDelayed(this, 1000) } }

    private fun refresh() {
        val helper = ClickService.instance != null
        val dev = devOptionsOn()
        stepViews[0].set(helper || dev, if (helper || dev) "On" else "One time only: switch on “Developer Mode helper” in Accessibility")
        stepViews[1].set(dev, if (dev) "Done" else if (started && helper) "Working in Settings…" else "Done for you in Settings › About")
        stepViews[2].set(dev, if (dev) "You can now use USB debugging" else "Not yet")
        when {
            dev -> setButton("Open Developer options") { openDevSettings() }
            helper -> setButton(if (started) "Try again" else "Turn on Developer options") { turnOn() }
            else -> setButton("Open Accessibility settings") { openAccessibility() }
        }
    }

    private fun setButton(text: String, onClick: () -> Unit) {
        button.text = text
        button.setOnClickListener { onClick() }
    }

    private fun turnOn() {
        // Step 1: direct switch (only possible if WRITE_SECURE_SETTINGS was granted with adb).
        try {
            Settings.Global.putInt(contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 1)
            if (devOptionsOn()) { refresh(); openDevSettings(); return }
        } catch (e: SecurityException) { /* no permission: use the helper */ }
        // Step 2: open About and let the helper press Build 7 times.
        started = true
        ClickService.armed = true
        val intents = listOf(
            Intent(Settings.ACTION_DEVICE_INFO_SETTINGS),
            Intent().setComponent(ComponentName("com.android.tv.settings", "com.android.tv.settings.about.AboutActivity")),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (i in intents) {
            try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return } catch (e: Exception) { }
        }
    }

    private fun openDevSettings() {
        try { startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }
        catch (e: Exception) { try { startActivity(Intent(Settings.ACTION_SETTINGS)) } catch (_: Exception) { } }
    }

    private fun openAccessibility() {
        try { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        catch (e: Exception) { try { startActivity(Intent(Settings.ACTION_SETTINGS)) } catch (_: Exception) { } }
    }

    private fun devOptionsOn() =
        Settings.Global.getInt(contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
}
