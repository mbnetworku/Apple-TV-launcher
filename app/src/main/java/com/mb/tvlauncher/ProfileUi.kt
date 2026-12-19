package com.mb.tvlauncher

import android.accounts.AccountManager
import android.app.Activity
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.provider.Settings
import android.view.View
import com.mb.airplay.TvDialog

/** A round picture of a profile: its colour with the first letter of its name. */
class AvatarView(c: android.content.Context, private val p: Profiles.P) : View(c) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(cv: Canvas) {
        val r = minOf(width, height) / 2f
        paint.color = p.color
        cv.drawCircle(width / 2f, height / 2f, r, paint)
        paint.color = 0x44FFFFFF; cv.drawOval(android.graphics.RectF(width * 0.15f, height * 0.04f, width * 0.85f, height * 0.5f), paint)
        paint.color = Color.WHITE; paint.textAlign = Paint.Align.CENTER; paint.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        paint.textSize = r * 1.0f
        cv.drawText(p.initial, width / 2f, height / 2f - (paint.descent() + paint.ascent()) / 2f, paint)
    }
}

/**
 * All the pop-ups for profiles: first-run set-up, the "who is using the TV" switcher, adding and managing people,
 * and the Google account step. Google accounts are never typed into the launcher: it asks Android which account on the TV to
 * remember (Android shows its own picker) or opens the TV's own Google sign-in screen, where the password stays with Google.
 */
object ProfileUi {
    private const val REQ_ACCOUNT = 4711
    private var pendingAccount: ((String?) -> Unit)? = null

    // ---- first run ----
    /** Offers profile set-up once. Safe to call every time the home screen opens; it only shows on the very first run. */
    fun onboardingIfNeeded(a: Activity) {
        if (Profiles.onboarded(a) || a.isFinishing) return
        Profiles.setOnboarded(a)
        TvDialog(a, "Welcome", "Do you share this TV? Give everyone their own profile with their own apps, wallpaper and settings. You can do this later in Settings > Profiles.")
            .button("Set up profiles", primary = true) { askName(a, first = true) { askMore(a) } }
            .button("Not now")
            .show()
    }

    private fun askMore(a: Activity) {
        TvDialog(a, "Add another person?", "They get their own home screen. You can switch between profiles from the Control Center.")
            .button("Add a person", primary = true, side = true) { askName(a, first = false) { askMore(a) } }
            .button("Done", side = true) { if (Profiles.enabled(a)) LToast.show(a, "Profiles are on. Switch from the Control Center.") }
            .show()
    }

    // ---- adding ----
    /** name > colour > Google account. [first] changes the original profile instead of creating a new one. */
    fun askName(a: Activity, first: Boolean, done: () -> Unit) {
        val d = TvDialog(a, if (first) "What is your name?" else "Name of the new person").withInput(if (first) Profiles.current(a).name.takeIf { it != "Me" } ?: "" else "", "Name")
        d.button("Next", primary = true, side = true) {
            val name = d.text().trim().ifEmpty { if (first) "Me" else "Guest" }
            askColor(a) { color ->
                val id = if (first) { Profiles.update(a, 0, name = name, color = color); 0 } else Profiles.add(a, name, color).id
                askGoogle(a, id) { done() }
            }
        }.button("Cancel", side = true).show()
    }

    private fun askColor(a: Activity, next: (Int) -> Unit) {
        TvDialog(a, "Pick a colour").items(Profiles.PALETTE.map { it.first }, 0) { next(Profiles.PALETTE[it].second) }.button("Cancel").show()
    }

    // ---- Google account ----
    /** Link one Google account of this TV to a profile, or open Android\'s own screen to add one. */
    fun askGoogle(a: Activity, id: Int, next: () -> Unit) {
        TvDialog(a, "Google account", "Link a Google account that is already on this TV, or add one. You sign in on the TV\'s own Google screen: the launcher never sees your password.")
            .items(listOf("Use a Google account from this TV", "Add a Google account", "Skip for now")) { i ->
                when (i) {
                    0 -> chooseAccount(a) { email ->
                        if (email != null) { Profiles.update(a, id, google = email); LToast.show(a, "Linked $email") }
                        next()
                    }
                    1 -> { addAccount(a); next() }
                    else -> next()
                }
            }.show()
    }

    // Android\'s own account picker: it shows the Google accounts on the TV and returns only the one chosen. No permission is needed.
    private fun chooseAccount(a: Activity, cb: (String?) -> Unit) {
        pendingAccount = cb
        @Suppress("DEPRECATION")
        val intent = AccountManager.newChooseAccountIntent(null, null, arrayOf("com.google"), null, null, null, null)
        val ok = runCatching { a.startActivityForResult(intent, REQ_ACCOUNT) }.isSuccess
        if (!ok) { pendingAccount = null; LToast.show(a, "This TV has no account picker. Use Add a Google account."); cb(null) }
    }

    // The TV\'s own Google sign-in (it can sign in with a code or QR from a phone).
    private fun addAccount(a: Activity) {
        val i = Intent(Settings.ACTION_ADD_ACCOUNT).putExtra(Settings.EXTRA_ACCOUNT_TYPES, arrayOf("com.google"))
        if (runCatching { a.startActivity(i) }.isFailure) runCatching { a.startActivity(Intent(Settings.ACTION_SYNC_SETTINGS)) }
    }

    /** Call from the screen\'s onActivityResult. */
    fun onResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode != REQ_ACCOUNT) return
        val cb = pendingAccount; pendingAccount = null
        cb?.invoke(if (resultCode == Activity.RESULT_OK) data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME) else null)
    }

    // ---- switching ----
    fun showSwitcher(a: Activity) {
        val ps = Profiles.list(a); val act = Profiles.active(a)
        val labels = ps.map { it.name + (if (it.google.isNotEmpty()) "  \u00B7  " + it.google else "") } + listOf("Add a profile", "Manage profiles")
        TvDialog(a, "Who is using the TV?").items(labels, ps.indexOfFirst { it.id == act }.coerceAtLeast(0)) { i ->
            when {
                i < ps.size -> switchTo(a, ps[i])
                i == ps.size -> askName(a, first = false) { LToast.show(a, "Profile added") }
                else -> manage(a)
            }
        }.button("Cancel").show()
    }

    fun switchTo(a: Activity, p: Profiles.P) {
        if (p.id == Profiles.active(a)) return
        Profiles.setActive(a, p.id)
        LToast.show(a, "Hello, ${p.name}")
        a.recreate()   // every screen reads the new profile\'s settings
    }

    // ---- managing ----
    fun manage(a: Activity) {
        val ps = Profiles.list(a)
        TvDialog(a, "Manage profiles", "Choose a person.").items(ps.map { it.name }) { i -> manageOne(a, ps[i]) }.button("Cancel").show()
    }

    private fun manageOne(a: Activity, p: Profiles.P) {
        val labels = ArrayList(listOf("Rename", "Change colour", if (p.google.isEmpty()) "Link a Google account" else "Google: ${p.google}"))
        if (p.id != 0) labels.add("Delete this profile")
        TvDialog(a, p.name).items(labels) { i ->
            when (i) {
                0 -> { val d = TvDialog(a, "Rename").withInput(p.name, "Name"); d.button("Save", primary = true, side = true) { Profiles.update(a, p.id, name = d.text()) }.button("Cancel", side = true).show() }
                1 -> askColor(a) { Profiles.update(a, p.id, color = it) }
                2 -> askGoogle(a, p.id) {}
                else -> TvDialog(a, "Delete ${p.name}?", "Their apps order, wallpaper and settings on this TV are removed. This cannot be undone.")
                                        .button("Delete", primary = true, side = true) { val wasActive = Profiles.active(a) == p.id; Profiles.remove(a, p.id); if (wasActive) a.recreate() }
                    .button("Cancel", side = true).show()
            }
        }.button("Close").show()
    }
}
