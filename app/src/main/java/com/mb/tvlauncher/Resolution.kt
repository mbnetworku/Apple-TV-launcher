package com.mb.tvlauncher

import android.app.Activity
import android.content.Context
import android.os.Build
import android.view.Display

/**
 * Screen resolution helper (Settings > System > Screen resolution).
 * It asks the screen which picture sizes it supports, finds the biggest one, and can ask Android to use it for the launcher's windows.
 * Android only lets an app choose the mode for its own windows; changing it for the whole TV is done in the TV's own Display settings.
 */
object Resolution {
    class Mode(val id: Int, val w: Int, val h: Int, val hz: Float) {
        val label get() = "$w x $h  ${hz.toInt()} Hz"
        val name get() = when {
            h >= 2160 -> "4K"; h >= 1440 -> "1440p"; h >= 1080 -> "1080p"; h >= 720 -> "720p"; else -> "${h}p"
        }
    }

    private fun prefs(c: Context) = c.getSharedPreferences("home", Context.MODE_PRIVATE)
    /** Automatic (default): use the biggest mode the screen reports. */
    fun auto(c: Context) = prefs(c).getBoolean("res_auto", true)
    fun setAuto(c: Context, on: Boolean) = prefs(c).edit().putBoolean("res_auto", on).apply()
    /** The mode id chosen by hand (0 = none). */
    fun chosen(c: Context) = prefs(c).getInt("res_mode", 0)
    fun setChosen(c: Context, id: Int) = prefs(c).edit().putInt("res_mode", id).apply()

    @Suppress("DEPRECATION")
    fun display(a: Activity): Display = if (Build.VERSION.SDK_INT >= 30) (a.display ?: a.windowManager.defaultDisplay) else a.windowManager.defaultDisplay

    /** All modes the screen supports, biggest picture first, then highest refresh rate. Empty on Android older than 6. */
    fun modes(a: Activity): List<Mode> {
        if (Build.VERSION.SDK_INT < 23) return emptyList()
        return display(a).supportedModes.map { Mode(it.modeId, it.physicalWidth, it.physicalHeight, it.refreshRate) }
            .sortedWith(compareByDescending<Mode> { it.w.toLong() * it.h }.thenByDescending { it.hz })
    }

    /** The biggest supported mode: most pixels, and among those the smoothest refresh rate. */
    fun best(a: Activity): Mode? = modes(a).firstOrNull()

    /** The mode the screen is using right now. */
    fun current(a: Activity): Mode? {
        if (Build.VERSION.SDK_INT < 23) return null
        val m = display(a).mode
        return Mode(m.modeId, m.physicalWidth, m.physicalHeight, m.refreshRate)
    }

    /** Tells Android which mode this window prefers: the best one in automatic mode, the chosen one otherwise. Safe to call often. */
    fun apply(a: Activity) {
        if (Build.VERSION.SDK_INT < 23) return
        val id = if (auto(a)) (best(a)?.id ?: 0) else chosen(a)
        val lp = a.window.attributes
        if (lp.preferredDisplayModeId != id) { lp.preferredDisplayModeId = id; a.window.attributes = lp }
    }
}
