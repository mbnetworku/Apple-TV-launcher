package com.mb.tvlauncher

import android.content.Context
import android.net.Uri

/** Stores and exposes the launcher appearance so companion apps can match its selected theme. */
object LauncherAppearance {
    const val PREFS_NAME = "home"
    const val DARK_KEY = "dark_mode"
    const val AUTHORITY = "com.mb.appletvlauncher.appearance"
    val CONTENT_URI: Uri = Uri.parse("content://$AUTHORITY/theme")

    /** Return the theme selected by the user, with Light as the first-run default. */
    fun isDark(context: Context): Boolean = context
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(DARK_KEY, false)

    /** Save the selection and announce it so the AirPlay companion can refresh on next launch. */
    fun setDark(context: Context, dark: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(DARK_KEY, dark)
            .apply()
        context.contentResolver.notifyChange(CONTENT_URI, null)
    }
}
