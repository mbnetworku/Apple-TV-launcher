package com.mb.tvlauncher

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View

// Hides or shows the system bar (back / home / volume buttons, system clock) along the bottom of the screen.
// The choice is the "hide_sys" setting (default: hidden). Old Android (4.x) brings the bar back on every touch or
// mouse move, so while the screen is open we check about once a second and hide it again if it came back.
object SystemBar {
    private val handler = Handler(Looper.getMainLooper())
    private var watching: Runnable? = null

    fun hidden(ctx: Context) = ctx.getSharedPreferences("home", Context.MODE_PRIVATE).getBoolean("hide_sys", true)

    private fun flagsFor(a: Activity): Int {
        if (!hidden(a)) return View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        val immersive = if (android.os.Build.VERSION.SDK_INT >= 19) View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY else 0
        return View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or immersive or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }

    // Applies the saved choice to this screen and keeps checking it until stop() is called.
    fun apply(a: Activity) {
        val decor = a.window.decorView
        decor.systemUiVisibility = flagsFor(a)
        stop()
        val check = object : Runnable {
            override fun run() {
                val flags = flagsFor(a)
                // windowSystemUiVisibility is what Android really shows right now (our own setting may have been force-cleared).
                if (hidden(a) && decor.windowSystemUiVisibility and View.SYSTEM_UI_FLAG_HIDE_NAVIGATION == 0) {
                    // Android 4.x ignores the same flags set twice after it force-cleared them, so drop them first, then set them.
                    decor.systemUiVisibility = flags and View.SYSTEM_UI_FLAG_HIDE_NAVIGATION.inv()
                    decor.systemUiVisibility = flags
                }
                handler.postDelayed(this, 800)
            }
        }
        watching = check
        handler.postDelayed(check, 800)
    }

    // Stops checking (call when the screen goes to the background).
    fun stop() {
        watching?.let { handler.removeCallbacks(it) }
        watching = null
    }
}
