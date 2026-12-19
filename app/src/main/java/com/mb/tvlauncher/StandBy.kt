package com.mb.tvlauncher

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.dreams.DreamService
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The StandBy screen: a big quiet clock and the date on a dark, slowly moving background.
 * Background choice (Settings > Animations): one of the moving scenes, plain dark, or one of the user's own wallpaper pictures.
 * The clock drifts a little every minute so the same pixels are not lit all night.
 */
class StandByView(context: Context) : FrameLayout(context) {
    companion object {
        const val PREF_BG = "standby_bg"   // "aurora", "waves", "nebula", "ocean", "dark" or "photo"
        fun bgLabel(bg: String) = when (bg) { "dark" -> "Plain dark"; "photo" -> "My wallpaper"; else -> LiveScene.label(bg) }
    }

    private val prefs = context.getSharedPreferences("home", Context.MODE_PRIVATE)
    private val handler = Handler(Looper.getMainLooper())
    private val clock = TextView(context)
    private val date = TextView(context)
    private val column = LinearLayout(context)

    private val tick = object : Runnable {
        override fun run() {
            val now = Date()
            clock.text = SimpleDateFormat(if (prefs.getBoolean("clock24", false)) "HH:mm" else "h:mm", Locale.getDefault()).format(now)
            date.text = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now)
            handler.postDelayed(this, 1000)
        }
    }
    private val drift = object : Runnable {
        override fun run() {
            val d = resources.displayMetrics.density
            column.animate().translationX((Math.random() * 80 - 40).toFloat() * d).translationY((Math.random() * 50 - 25).toFloat() * d).setDuration(4000).start()
            handler.postDelayed(this, 60_000)
        }
    }

    init {
        setBackgroundColor(Color.BLACK)
        val bg = prefs.getString(PREF_BG, "aurora") ?: "aurora"
        when {
            bg == "dark" -> {}
            bg == "photo" -> addPhoto()
            else -> addView(LiveScene(context, bg).apply { dim = 0.35f }, LayoutParams(-1, -1))
        }
        clock.apply { textSize = 150f; setTextColor(Color.WHITE); typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL); gravity = Gravity.CENTER; includeFontPadding = false
            setShadowLayer(24f, 0f, 4f, 0x66000000) }
        date.apply { textSize = 26f; setTextColor(0xCCFFFFFF.toInt()); typeface = Typeface.create("sans-serif-light", Typeface.NORMAL); gravity = Gravity.CENTER }
        column.orientation = LinearLayout.VERTICAL
        column.gravity = Gravity.CENTER
        column.addView(clock, LinearLayout.LayoutParams(-2, -2))
        column.addView(date, LinearLayout.LayoutParams(-2, -2))
        addView(column, LayoutParams(-2, -2, Gravity.CENTER))
    }

    // The user's own wallpaper picture (the chosen one, or the first available), dimmed so the clock reads well.
    private fun addPhoto() {
        val names = WallpaperView.wallpaperNames(context)
        val pick = prefs.getString(WallpaperView.PREF_FIXED, null)?.takeIf { it in names } ?: names.firstOrNull() ?: return
        runCatching {
            val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565; inSampleSize = 2 }
            val bmp = WallpaperView.open(context, pick).use { BitmapFactory.decodeStream(it, null, opts) }
            addView(ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setImageBitmap(bmp); setColorFilter(0x88000000.toInt(), android.graphics.PorterDuff.Mode.SRC_ATOP) }, LayoutParams(-1, -1))
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); handler.post(tick); handler.postDelayed(drift, 60_000) }
    override fun onDetachedFromWindow() { handler.removeCallbacksAndMessages(null); super.onDetachedFromWindow() }
}

/** Opens the StandBy screen straight away (Control Center tile or Settings > Animations). Any key or touch closes it. */
class StandByActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or WindowManager.LayoutParams.FLAG_FULLSCREEN)
        val v = StandByView(this)
        setContentView(v)
        v.alpha = 0f
        v.animate().alpha(1f).setDuration(900).start()
    }
    override fun dispatchKeyEvent(e: KeyEvent): Boolean { if (e.action == KeyEvent.ACTION_UP) finish(); return true }
    override fun onTouchEvent(e: MotionEvent): Boolean { if (e.action == MotionEvent.ACTION_UP) finish(); return true }
}

/** The same screen as an Android screensaver: choose "Apple TV Home StandBy" in Android's screensaver settings. */
class StandByDream : DreamService() {
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        setContentView(StandByView(this))
    }
}
