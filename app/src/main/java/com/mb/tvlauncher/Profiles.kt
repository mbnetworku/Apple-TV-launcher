package com.mb.tvlauncher

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * Profiles: several people can share one TV, each with their own home screen.
 * Profile 0 is the original set-up and keeps using the normal "home" settings file, so nothing is lost on update.
 * Every other profile gets its own file ("home_p1", "home_p2", ...). Screens are wrapped with [wrap], which quietly
 * points every read and write of "home" to the file of the profile that is active, so the rest of the launcher needs no changes.
 * The list of profiles and the active one live in a separate file ("profiles") that is the same for everybody.
 * A profile can remember the name of one Google account on this TV (just the account name, never a password).
 */
object Profiles {
    class P(val id: Int, val name: String, val color: Int, val google: String, val avatar: String = "") {
        val initial: String get() = name.trim().take(1).uppercase().ifEmpty { "?" }
    }

    val PALETTE = listOf(
        "Blue" to 0xFF0A84FF.toInt(), "Green" to 0xFF30D158.toInt(), "Orange" to 0xFFFF9F0A.toInt(),
        "Pink" to 0xFFFF375F.toInt(), "Purple" to 0xFFBF5AF2.toInt(), "Teal" to 0xFF40C8E0.toInt()
    )

    private fun prefs(c: Context): SharedPreferences = c.applicationContext.getSharedPreferences("profiles", Context.MODE_PRIVATE)

    fun list(c: Context): List<P> {
        val raw = prefs(c).getString("list", null)
        val out = ArrayList<P>()
        if (raw != null) runCatching {
            val a = JSONArray(raw)
            for (i in 0 until a.length()) { val o = a.getJSONObject(i); out.add(P(o.getInt("id"), o.getString("name"), o.getInt("color"), o.optString("google"), o.optString("avatar"))) }
        }
        if (out.none { it.id == 0 }) out.add(0, P(0, "Me", PALETTE[0].second, ""))   // the original set-up is always there
        return out
    }

    private fun save(c: Context, l: List<P>) {
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("id", it.id).put("name", it.name).put("color", it.color).put("google", it.google).put("avatar", it.avatar)) }
        prefs(c).edit().putString("list", a.toString()).apply()
    }

    fun active(c: Context): Int = prefs(c).getInt("active", 0).let { id -> if (list(c).any { it.id == id }) id else 0 }
    fun current(c: Context): P = list(c).first { it.id == active(c) }
    fun setActive(c: Context, id: Int) = prefs(c).edit().putInt("active", id).apply()
    /** More than one profile: the switcher is shown. */
    fun enabled(c: Context) = list(c).size > 1
    fun onboarded(c: Context) = prefs(c).getBoolean("onboarded", false)
    fun setOnboarded(c: Context) = prefs(c).edit().putBoolean("onboarded", true).apply()

    fun add(c: Context, name: String, color: Int, avatar: String = ""): P {
        val l = list(c)
        val p = P((l.maxOf { it.id }) + 1, name.trim().ifEmpty { "Guest" }, color, "", avatar)
        save(c, l + p); return p
    }
    fun update(c: Context, id: Int, name: String? = null, color: Int? = null, google: String? = null, avatar: String? = null) {
        save(c, list(c).map { if (it.id == id) P(id, name?.trim()?.ifEmpty { null } ?: it.name, color ?: it.color, google ?: it.google, avatar ?: it.avatar) else it })
    }
    /** Deletes a profile and its settings file. The original profile (0) cannot be deleted. */
    fun remove(c: Context, id: Int) {
        if (id == 0) return
        if (active(c) == id) setActive(c, 0)
        save(c, list(c).filter { it.id != id })
        runCatching { c.applicationContext.deleteSharedPreferences("home_p$id") }
        Avatars.deleteFor(c, id)
    }

    fun fileFor(id: Int) = if (id == 0) "home" else "home_p$id"

    /** Wraps a screen's context so "home" means the active profile's file. */
    fun wrap(base: Context): Context = ProfileContext(base)

    private class ProfileContext(base: Context) : ContextWrapper(base) {
        override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences {
            if (name == "home") return super.getSharedPreferences(fileFor(active(baseContext)), mode)
            return super.getSharedPreferences(name, mode)
        }
    }
}
