package com.mb.airplay

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Home screen of the receiver: how to connect, the TV's name, and a Settings button.
 * While a phone is mirroring, the picture fills the screen.
 */
class MainActivity : Activity(), AirPlayCore.Listener {

    private lateinit var core: AirPlayCore
    private lateinit var root: FrameLayout
    private lateinit var surfaceView: SurfaceView
    private lateinit var home: FrameLayout
    private lateinit var nameText: TextView
    private lateinit var step3: TextView
    private lateinit var passwordChip: TextView
    private lateinit var approvalChip: TextView
    private lateinit var statusText: TextView
    private lateinit var settingsPill: LinearLayout
    private lateinit var banner: LinearLayout
    private lateinit var bannerText: TextView
    private val ui = Handler(Looper.getMainLooper())
    private var approvalDialog: TvDialog? = null
    private var mirroring = false
    private var appliedDarkTheme = false

    private fun dp(v: Int) = Ui.dp(this, v)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        // Read the launcher's theme before creating any companion UI surfaces or icons.
        appliedDarkTheme = LauncherAppearance.sync(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        root = FrameLayout(this)   // see-through while the home screen shows (glass); black only while mirroring

        // The picture (hidden until a phone starts mirroring)
        surfaceView = SurfaceView(this).apply { visibility = View.INVISIBLE }
        surfaceView.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(h: SurfaceHolder) { core.setSurface(h.surface) }
            override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, hh: Int) {}
            override fun surfaceDestroyed(h: SurfaceHolder) { core.setSurface(null) }
        })
        root.addView(surfaceView, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))

        home = buildHome()
        root.addView(home, FrameLayout.LayoutParams(-1, -1))

        // A short "Mirroring from ..." banner that fades away after a few seconds
        bannerText = TextView(this).apply { setTextColor(Color.WHITE); textSize = 20f }
        banner = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(22), dp(12), dp(28), dp(12)); background = Ui.glass(this@MainActivity, 40, 0x55)
            alpha = 0f; visibility = View.GONE
            addView(Glyph(this@MainActivity, Glyph.PHONE), LinearLayout.LayoutParams(dp(34), dp(34)).apply { rightMargin = dp(12) })
            addView(bannerText)
        }
        root.addView(banner, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = dp(40) })

        setContentView(root)
        // The receiver itself lives in AirPlayHost (started with the launcher); this screen only shows it.
        if (!Prefs.enabled(this)) { startActivity(Intent(this, SettingsActivity::class.java)); finish(); return }
        AirPlayHost.ensureStarted(this)
        core = AirPlayHost.awaitCore(this)
        refreshAll()
        settingsPill.requestFocus()
        AirPlayHost.attach(this)
    }

    // ---- the home screen ----
    // Dark glass over a slowly moving background, in the same style as the launcher's Control Center and pop-ups.
    private fun glassBox(radiusDp: Int, fill: Int, rim: Int) = android.graphics.drawable.GradientDrawable().apply {
        cornerRadius = dp(radiusDp).toFloat(); setColor(fill); setStroke(maxOf(1, dp(1)), rim)
    }

    // One small status chip (password / approval).
    private fun chip(glyph: Int): Pair<LinearLayout, TextView> {
        val t = TextView(this).apply { setTextColor(0xE6FFFFFF.toInt()); textSize = 13f; maxLines = 1 }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(7), dp(14), dp(7)); background = glassBox(20, 0x24FFFFFF, 0x40FFFFFF)
            addView(Glyph(this@MainActivity, glyph).apply { ink = 0xE6FFFFFF.toInt() }, LinearLayout.LayoutParams(dp(18), dp(18)).apply { rightMargin = dp(8) })
            addView(t)
        }
        return box to t
    }

    // A numbered step.
    private fun step(n: Int, textView: TextView): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        addView(TextView(this@MainActivity).apply {
            text = n.toString(); setTextColor(Color.WHITE); textSize = 12f; gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            background = Ui.roundRect(this@MainActivity, 14, 0x663D8BFF)
        }, LinearLayout.LayoutParams(dp(26), dp(26)).apply { rightMargin = dp(12) })
        addView(textView, LinearLayout.LayoutParams(0, -2, 1f))
    }

    private fun stepText(s: String) = TextView(this).apply {
        text = s; setTextColor(0xE6FFFFFF.toInt()); textSize = 15f; maxLines = 2
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private fun buildHome(): FrameLayout {
        val hp = getSharedPreferences("home", MODE_PRIVATE)
        val animate = hp.getBoolean("anim_popup", true)   // Settings > Animations > Pop-up animations (launcher)
        val f = FrameLayout(this)
        // Glass: the launcher shows through. With a blurred picture of the launcher (built-in AirPlay) it is drawn behind;
        // otherwise the window is see-through. A light dark tint keeps the white text easy to read.
        val shot = Backdrop.shot
        if (shot != null) f.addView(android.widget.ImageView(this).apply { scaleType = android.widget.ImageView.ScaleType.CENTER_CROP; setImageBitmap(shot) }, FrameLayout.LayoutParams(-1, -1))
        f.addView(View(this).apply { setBackgroundColor(if (shot != null) 0x59000000 else 0x80000000.toInt()) }, FrameLayout.LayoutParams(-1, -1))

        // Everything is one simple column in the middle: a title, three big steps, and one line about this TV.
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        val rows = ArrayList<View>()
        fun add(v: View, topDp: Int = 0, w: Int = -2) { column.addView(v, LinearLayout.LayoutParams(w, -2).apply { topMargin = dp(topDp) }); rows.add(v) }

        val logo = Glyph(this, Glyph.AIRPLAY).apply { ink = Color.WHITE }
        column.addView(logo, LinearLayout.LayoutParams(dp(56), dp(56))); rows.add(logo)
        add(TextView(this).apply {
            text = "Show your iPhone on this TV"; setTextColor(Color.WHITE); textSize = 34f; gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }, 14)
        add(TextView(this).apply {
            text = "Do these three things on your iPhone, iPad or Mac"; setTextColor(0xCCFFFFFF.toInt()); textSize = 17f; gravity = Gravity.CENTER
        }, 6)

        // Three equal tiles side by side: a big number and one short sentence each.
        fun stepTile(n: Int, text: TextView): LinearLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), dp(20), dp(16), dp(20)); background = glassBox(24, 0x33101822, 0x40FFFFFF)
            addView(TextView(this@MainActivity).apply {
                this.text = n.toString(); setTextColor(Color.WHITE); textSize = 22f; gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                background = Ui.roundRect(this@MainActivity, 24, 0xFF2F7CF6.toInt())
            }, LinearLayout.LayoutParams(dp(48), dp(48)))
            addView(text, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })
        }
        fun bigText(s: String) = TextView(this).apply {
            text = s; setTextColor(Color.WHITE); textSize = 19f; gravity = Gravity.CENTER; minLines = 2
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        step3 = bigText("")
        val tiles = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        tiles.addView(stepTile(1, bigText("Open Control Center")), LinearLayout.LayoutParams(0, -2, 1f))
        tiles.addView(stepTile(2, bigText("Tap Screen Mirroring")), LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(14) })
        tiles.addView(stepTile(3, step3), LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(14) })
        add(tiles, 28, -1)

        // One quiet line about this TV.
        nameText = TextView(this).apply { setTextColor(Color.WHITE); textSize = 16f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD) }
        passwordChip = TextView(this); approvalChip = TextView(this)
        fun info(tv: TextView) = tv.apply { setTextColor(0xCCFFFFFF.toInt()); textSize = 15f }
        val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        line.addView(TextView(this).apply { text = "This TV is called  "; setTextColor(0xCCFFFFFF.toInt()); textSize = 16f })
        line.addView(nameText)
        line.addView(TextView(this).apply { text = "   ·   "; setTextColor(0x99FFFFFF.toInt()); textSize = 15f })
        line.addView(info(passwordChip))
        line.addView(TextView(this).apply { text = "   ·   "; setTextColor(0x99FFFFFF.toInt()); textSize = 15f })
        line.addView(info(approvalChip))
        add(line, 26)
        statusText = TextView(this).apply { setTextColor(0xFFFFC36B.toInt()); textSize = 13f; gravity = Gravity.CENTER; maxLines = 2 }
        add(statusText, 10, -1)
        f.addView(column, FrameLayout.LayoutParams(minOf(dp(820), resources.displayMetrics.widthPixels - dp(88)), -2, Gravity.CENTER))

        // Settings pill, top right: glass, white when selected.
        settingsPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(9), dp(20), dp(9)); isFocusable = true; isClickable = true; isFocusableInTouchMode = true
        }
        val gear = Glyph(this, Glyph.GEAR)
        val label = TextView(this).apply { text = "Settings"; textSize = 16f; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
        settingsPill.addView(gear, LinearLayout.LayoutParams(dp(26), dp(26)).apply { rightMargin = dp(9) })
        settingsPill.addView(label)
        fun paint(has: Boolean) {
            settingsPill.background = if (has) glassBox(36, Color.WHITE, Color.TRANSPARENT) else glassBox(36, 0x33FFFFFF, 0x55FFFFFF)
            label.setTextColor(if (has) 0xFF111114.toInt() else Color.WHITE)
            gear.ink = if (has) 0xFF111114.toInt() else Color.WHITE
            settingsPill.animate().scaleX(if (has) 1.04f else 1f).scaleY(if (has) 1.04f else 1f).setDuration(140).start()
        }
        paint(false)
        settingsPill.setOnFocusChangeListener { _, has -> paint(has) }
        settingsPill.setOnClickListener { openSettings() }
        f.addView(settingsPill, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply { topMargin = dp(24); rightMargin = dp(28) })

        // Opening: each part fades in and rises a little, one after another (off when animations are off).
        if (animate) {
            val ease = android.view.animation.PathInterpolator(0.32f, 0.72f, 0f, 1f)
            rows.forEachIndexed { n, v ->
                v.alpha = 0f; v.translationY = dp(12).toFloat()
                android.animation.ObjectAnimator.ofFloat(v, View.ALPHA, 0f, 1f).apply { startDelay = 60L + 70L * n; duration = 320; interpolator = ease; start() }
                android.animation.ObjectAnimator.ofFloat(v, View.TRANSLATION_Y, dp(12).toFloat(), 0f).apply { startDelay = 60L + 70L * n; duration = 320; interpolator = ease; start() }
            }
        }
        return f
    }

    private fun openSettings() { startActivity(Intent(this, SettingsActivity::class.java)) }

    private fun refreshAll() {
        nameText.text = core.tvName
        step3.text = "Choose \u201C${core.tvName}\u201D"
        passwordChip.text = if (Prefs.password(this).isEmpty()) "No password" else "Password on"
        approvalChip.text = if (Prefs.approval(this)) "Asks before connecting" else "Connects without asking"
    }

    override fun onResume() {
        super.onResume()
        AirPlayUpdater.autoCheck(this)       // the separate AirPlay TV app checks for updates here; the launcher does it itself
        // Repaint the dashboard when returning after the launcher appearance was changed.
        val currentDarkTheme = LauncherAppearance.sync(this)
        if (currentDarkTheme != appliedDarkTheme) {
            appliedDarkTheme = currentDarkTheme
            val homeIndex = root.indexOfChild(home).coerceAtLeast(1)
            root.removeView(home)
            home = buildHome()
            root.addView(home, homeIndex.coerceAtMost(root.childCount), FrameLayout.LayoutParams(-1, -1))
        }
        refreshAll()
        // Name or password changed in Settings: restart the receiver so the new values are used.
        if (Prefs.takeDirty(this)) {
            statusText.text = "Applying your changes..."
            core.restart { }
        }
    }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (e.action == KeyEvent.ACTION_DOWN && e.keyCode == KeyEvent.KEYCODE_MENU && !mirroring) { openSettings(); return true }
        // While mirroring, OK switches between "fit" (black bars) and "fill the TV" (crop the edges): handy for a full-screen video.
        if (mirroring && e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0 && (e.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || e.keyCode == KeyEvent.KEYCODE_ENTER)) {
            Prefs.setFill(this, !Prefs.fill(this)); applyFit()
            bannerText.text = if (Prefs.fill(this)) "Fill the TV  (press OK to fit again)" else "Fit the screen  (press OK to fill the TV)"
            banner.visibility = View.VISIBLE; Ui.fade(banner, true)
            ui.postDelayed({ if (mirroring) Ui.fade(banner, false) }, 2500)
            return true
        }
        return super.dispatchKeyEvent(e)
    }

    // ---- from the receiver ----
    override fun onStatus(text: String) {
        ui.post {
            // "Ready..." just means everything is fine: the steps on screen already say it.
            if (text.startsWith("Ready")) { statusText.text = ""; refreshAll() } else statusText.text = text
        }
    }

    override fun onSession(active: Boolean) {
        ui.post {
            mirroring = active
            if (active) {
                // Keep the AirPlay screen up until the first picture arrives. A phone that sends only sound (music, a YouTube
                // video sent as audio) then shows this screen instead of a black one.
                surfaceView.visibility = View.VISIBLE
                bannerText.text = "Connected: " + core.lastDeviceName.ifEmpty { "a device" }
                banner.visibility = View.VISIBLE; Ui.fade(banner, true)
                ui.postDelayed({ if (mirroring) Ui.fade(banner, false) }, 4000)
            } else {
                surfaceView.visibility = View.INVISIBLE
                banner.visibility = View.GONE
                home.visibility = View.VISIBLE
                root.setBackgroundColor(Color.TRANSPARENT)
                settingsPill.requestFocus()
                // Opened by itself for a phone: go back to where the user was when the phone disconnects.
                if (intent.getBooleanExtra("auto", false)) finish()
            }
        }
    }

    // Keep the picture's shape: fit it inside the screen with black bars.
    private var picW = 0; private var picH = 0
    override fun onVideoSize(w: Int, h: Int) {
        picW = w; picH = h
        ui.post {
            applyFit()
            if (mirroring && home.visibility == View.VISIBLE) {   // the first picture has arrived: show it full screen
                home.visibility = View.GONE
                root.setBackgroundColor(Color.BLACK)
                bannerText.text = "Mirroring from " + core.lastDeviceName.ifEmpty { "a device" }
                banner.visibility = View.VISIBLE; Ui.fade(banner, true)
                ui.postDelayed({ if (mirroring) Ui.fade(banner, false) }, 4000)
            }
        }
    }

    // Fit: the whole picture inside the screen. Fill: the picture covers the whole screen (edges are cropped).
    private fun applyFit() {
        val sw = root.width; val sh = root.height
        if (picW <= 0 || picH <= 0 || sw <= 0 || sh <= 0) return
        val sx = sw.toFloat() / picW; val sy = sh.toFloat() / picH
        val scale = if (Prefs.fill(this)) maxOf(sx, sy) else minOf(sx, sy)
        surfaceView.layoutParams = FrameLayout.LayoutParams((picW * scale).toInt(), (picH * scale).toInt(), Gravity.CENTER)
    }

    /**
     * A device wants to mirror. Shows Allow / Always allow / Deny on the TV and waits (up to 30 seconds)
     * for the answer. Runs on the AirPlay thread, so it blocks until the user chooses.
     */
    override fun askApproval(name: String, model: String, id: String): Boolean {
        val answer = AtomicInteger(0)           // 0 = no answer yet (counts as Deny), 1 = allow
        val latch = CountDownLatch(1)
        val who = if (name.isNotEmpty()) name else "A device"
        val isVideo = model == "video"
        val what = if (model.isNotEmpty() && !isVideo) "  ($model)" else ""
        ui.post {
            val d = TvDialog(this, if (isVideo) "Allow video?" else "Allow screen mirroring?",
                if (isVideo) "$who wants to play a video on this TV." else "$who$what wants to show its screen on this TV.", Glyph.PHONE)
            d.button("Allow", primary = true) { answer.set(1); latch.countDown() }
            d.button("Always allow") { answer.set(1); Prefs.addApproved(this, id); latch.countDown() }
            d.button("Deny") { latch.countDown() }
            d.onDismiss { latch.countDown() }
            approvalDialog = d
            d.show()
        }
        val answered = latch.await(30, TimeUnit.SECONDS)
        ui.post { approvalDialog?.dismiss(); approvalDialog = null }
        // A video cast opened this screen only for the question: close it so the video comes up on its own.
        if (isVideo && intent.getBooleanExtra("auto", false)) ui.postDelayed({ finish() }, 600)
        return answered && answer.get() == 1
    }

    override fun onDestroy() {
        approvalDialog?.dismiss()
        AirPlayHost.detach(this)   // the receiver keeps running in the launcher
        super.onDestroy()
    }
}
