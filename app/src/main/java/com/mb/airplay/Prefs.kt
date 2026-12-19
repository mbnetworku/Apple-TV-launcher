package com.mb.airplay

import android.content.Context

/** The options the user can change in Settings (kept on the box). */
object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("airplay", Context.MODE_PRIVATE)

    // The name iPhones and Macs show in their AirPlay list.
    fun name(c: Context): String = sp(c).getString("name", "AirPlay TV")?.takeIf { it.isNotBlank() } ?: "AirPlay TV"
    fun setName(c: Context, v: String) { sp(c).edit().putString("name", v.trim()).putBoolean("dirty", true).apply() }

    // Empty = no password.
    fun password(c: Context): String = sp(c).getString("password", "") ?: ""
    fun setPassword(c: Context, v: String) { sp(c).edit().putString("password", v).putBoolean("dirty", true).apply() }

    // Settings look: false = light (pale blue, like the launcher), true = dark.
    fun dark(c: Context): Boolean = sp(c).getBoolean("dark", false)
    fun setDark(c: Context, v: Boolean) { sp(c).edit().putBoolean("dark", v).apply() }

    // AirPlay on or off. Off: the receiver is stopped and the TV is not shown on phones and Macs.
    fun enabled(c: Context): Boolean = sp(c).getBoolean("enabled", true)
    fun setEnabled(c: Context, v: Boolean) { sp(c).edit().putBoolean("enabled", v).apply() }

    // Mirror picture: false = fit inside the screen (black bars), true = fill the whole TV (crop the edges).
    // "Video from apps": when on (normal), phones may send videos (Photos, Safari) to the TV as a link. Off = apps send only sound,
    // so keep it on. Changing it restarts the receiver.
    fun video(c: Context): Boolean = sp(c).getBoolean("video", false)
    fun setVideo(c: Context, v: Boolean) { sp(c).edit().putBoolean("video", v).putBoolean("dirty", true).apply() }

    fun fill(c: Context): Boolean = sp(c).getBoolean("fill", false)
    fun setFill(c: Context, v: Boolean) { sp(c).edit().putBoolean("fill", v).apply() }

    // Updates of the separate AirPlay TV app (the launcher has its own update settings).
    fun updateAuto(c: Context): Boolean = sp(c).getBoolean("update_auto", true)
    fun setUpdateAuto(c: Context, v: Boolean) { sp(c).edit().putBoolean("update_auto", v).apply() }
    fun updateChannel(c: Context, default: Int): Int = sp(c).getInt("update_channel", default)
    fun setUpdateChannel(c: Context, v: Int) { sp(c).edit().putInt("update_channel", v).apply() }
    fun updateLast(c: Context): Long = sp(c).getLong("update_last", 0L)
    fun setUpdateLast(c: Context, v: Long) { sp(c).edit().putLong("update_last", v).apply() }
    fun updateSkip(c: Context): String = sp(c).getString("update_skip", "") ?: ""
    fun setUpdateSkip(c: Context, v: String) { sp(c).edit().putString("update_skip", v).apply() }

    // Ask on the TV before a device may mirror.
    fun approval(c: Context): Boolean = sp(c).getBoolean("approval", true)
    fun setApproval(c: Context, v: Boolean) { sp(c).edit().putBoolean("approval", v).apply() }

    // Devices the owner chose "Always allow" for (by their device id).
    fun approved(c: Context): Set<String> = sp(c).getStringSet("approved", emptySet()) ?: emptySet()
    fun addApproved(c: Context, id: String) { if (id.isNotEmpty()) sp(c).edit().putStringSet("approved", HashSet(approved(c)) + id).apply() }
    fun clearApproved(c: Context) { sp(c).edit().remove("approved").apply() }

    // Settings sets this when the name or password changed, so the receiver restarts with the new values.
    fun takeDirty(c: Context): Boolean {
        val d = sp(c).getBoolean("dirty", false)
        if (d) sp(c).edit().putBoolean("dirty", false).apply()
        return d
    }
}
