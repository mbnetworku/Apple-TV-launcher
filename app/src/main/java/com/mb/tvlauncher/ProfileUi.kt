package com.mb.tvlauncher

import android.accounts.AccountManager
import android.app.Activity
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.provider.Settings
import android.view.View
import com.mb.airplay.TvDialog

/** A round picture of a profile: its photo, a drawn icon, or the first letter of its name, on the profile colour. */
class AvatarView(c: android.content.Context, private val p: Profiles.P, private val ring: Boolean = false) : View(c) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(cv: Canvas) {
        val r = minOf(width, height) / 2f
        val cx = width / 2f; val cy = height / 2f
        val photo = if (p.avatar.startsWith("f:")) Avatars.photo(p.avatar.substring(2)) else null
        if (photo != null) {
            val clip = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
            cv.save(); cv.clipPath(clip); cv.drawBitmap(photo, null, android.graphics.RectF(cx - r, cy - r, cx + r, cy + r), paint); cv.restore()
        } else {
            paint.color = p.color; cv.drawCircle(cx, cy, r, paint)
            if (p.avatar.startsWith("i:")) Avatars.drawIcon(cv, p.avatar.substring(2), cx, cy, r, p.color)
            else {
                paint.color = Color.WHITE; paint.textAlign = Paint.Align.CENTER; paint.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                paint.textSize = r; cv.drawText(p.initial, cx, cy - (paint.descent() + paint.ascent()) / 2f, paint)
            }
            paint.color = 0x33FFFFFF; cv.drawOval(android.graphics.RectF(cx - r * 0.7f, cy - r * 0.96f, cx + r * 0.7f, cy - r * 0.1f), paint)   // gloss
        }
        if (ring) { paint.style = Paint.Style.STROKE; paint.strokeWidth = r * 0.07f; paint.color = Color.WHITE; cv.drawCircle(cx, cy, r - paint.strokeWidth / 2f, paint); paint.style = Paint.Style.FILL }
    }
}

/**
 * All the pop-ups for profiles: first-run set-up, the "who is using the TV" switcher, adding and managing people (name, picture,
 * colour, Google account). Google accounts are never typed into the launcher: it asks Android which account on the TV to
 * remember (Android shows its own picker) or opens the TV's own Google sign-in screen, where the password stays with Google.
 */
object ProfileUi {
    private const val REQ_ACCOUNT = 4711
    private const val REQ_PICTURE = 4712
    private var pendingAccount: ((String?) -> Unit)? = null
    private var pendingPicture: ((Intent?) -> Unit)? = null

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
        TvDialog(a, "Add another person?", "They get their own home screen. You can switch between profiles from the top bar or the Control Center.")
            .button("Add a person", primary = true, side = true) { askName(a, first = false) { askMore(a) } }
            .button("Done", side = true) { LToast.show(a, "Switch profiles from the picture at the top.") }
            .show()
    }

    // ---- adding ----
    /** name > picture > colour > Google account. [first] changes the original profile instead of creating a new one. */
    fun askName(a: Activity, first: Boolean, done: () -> Unit) {
        val d = TvDialog(a, if (first) "What is your name?" else "Name of the new person").withInput(if (first) Profiles.current(a).name.takeIf { it != "Me" } ?: "" else "", "Name")
        d.button("Next", primary = true, side = true) {
            val name = d.text().trim().ifEmpty { if (first) "Me" else "Guest" }
            val id = if (first) { Profiles.update(a, 0, name = name); 0 } else Profiles.add(a, name, Profiles.PALETTE[0].second).id
            askPicture(a, id) { askColor(a) { color -> Profiles.update(a, id, color = color); askGoogle(a, id) { done() } } }
        }.button("Cancel", side = true).show()
    }

    private fun askColor(a: Activity, next: (Int) -> Unit) {
        TvDialog(a, "Pick a colour").items(Profiles.PALETTE.map { it.first }, 0) { next(Profiles.PALETTE[it].second) }.button("Cancel").show()
    }

    // ---- picture ----
    /** A grid of pictures: drawn icons, the first letter, or the user's own photo. */
    fun askPicture(a: Activity, id: Int, next: () -> Unit) {
        val p = Profiles.list(a).first { it.id == id }
        val dlg = TvDialog(a, "Choose a picture", "Pick one for ${p.name}, or use your own photo.")
        val grid = android.widget.LinearLayout(a).apply { orientation = android.widget.LinearLayout.VERTICAL; clipChildren = false; clipToPadding = false; setPadding(0, 0, 0, 0) }
        val dp = { v: Int -> (v * a.resources.displayMetrics.density).toInt() }
        val options = ArrayList<Pair<String, String>>()   // avatar text to label
        options.add("" to "Letter"); Avatars.ICONS.forEach { options.add("i:" + it.first to it.second) }; options.add("photo" to "My photo")
        var row: android.widget.LinearLayout? = null
        options.forEachIndexed { i, (value, label) ->
            if (i % 5 == 0) { row = android.widget.LinearLayout(a).apply { orientation = android.widget.LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER; clipChildren = false; clipToPadding = false }; grid.addView(row, android.widget.LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }) }
            val shown = Profiles.P(id, p.name, p.color, "", if (value == "photo") "i:photo" else value)
            val cell = android.widget.FrameLayout(a).apply {
                isFocusable = true; isClickable = true; isFocusableInTouchMode = true
                addView(AvatarView(a, shown), android.widget.FrameLayout.LayoutParams(dp(56), dp(56), android.view.Gravity.CENTER))
                // Same focus look as the reference launcher's profile picture: a thin white ring around the circle (fades in over 150 ms).
                val bg = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(Color.TRANSPARENT); setStroke(dp(2), Color.TRANSPARENT) }
                background = bg
                setOnFocusChangeListener { v, has -> bg.setStroke(dp(2), if (has) Color.WHITE else Color.TRANSPARENT); v.animate().scaleX(if (has) 1.1f else 1f).scaleY(if (has) 1.1f else 1f).setDuration(150).start() }
                setOnClickListener {
                    if (value == "photo") choosePhoto(a, id) { saved -> if (saved != null) Profiles.update(a, id, avatar = saved); next() }
                    else { Profiles.update(a, id, avatar = value); next() }
                    dlg.dismiss()
                }
            }
            row!!.addView(cell, android.widget.LinearLayout.LayoutParams(dp(70), dp(70)))
        }
        dlg.withContent(grid).button("Skip", side = true) { next() }.show()
    }

    // The system's own picture chooser (a file manager or gallery on the TV). If the TV has none, tell the user.
    private fun choosePhoto(a: Activity, id: Int, done: (String?) -> Unit) {
        pendingPicture = { data ->
            val uri = data?.data
            done(if (uri != null) Avatars.saveFromUri(a, id, uri) else null)
        }
        val intent = Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE)
        if (runCatching { a.startActivityForResult(intent, REQ_PICTURE) }.isFailure) {
            pendingPicture = null; LToast.show(a, "This TV has no app to pick a photo. Use one of the pictures."); done(null)
        }
    }

    // ---- Google account ----
    /** Link one Google account of this TV to a profile, or open Android's own screen to add one. */
    fun askGoogle(a: Activity, id: Int, next: () -> Unit) {
        TvDialog(a, "Google account", "Link a Google account that is already on this TV, or add one. You sign in on the TV's own Google screen: the launcher never sees your password.")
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

    // Android's own account picker: it shows the Google accounts on the TV and returns only the one chosen. No permission is needed.
    private fun chooseAccount(a: Activity, cb: (String?) -> Unit) {
        pendingAccount = cb
        @Suppress("DEPRECATION")
        val intent = AccountManager.newChooseAccountIntent(null, null, arrayOf("com.google"), null, null, null, null)
        val ok = runCatching { a.startActivityForResult(intent, REQ_ACCOUNT) }.isSuccess
        if (!ok) { pendingAccount = null; LToast.show(a, "This TV has no account picker. Use Add a Google account."); cb(null) }
    }

    // The TV's own Google sign-in (it can sign in with a code or QR from a phone).
    private fun addAccount(a: Activity) {
        val i = Intent(Settings.ACTION_ADD_ACCOUNT).putExtra(Settings.EXTRA_ACCOUNT_TYPES, arrayOf("com.google"))
        if (runCatching { a.startActivity(i) }.isFailure) runCatching { a.startActivity(Intent(Settings.ACTION_SYNC_SETTINGS)) }
    }

    /** Call from the screen's onActivityResult. */
    fun onResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == REQ_ACCOUNT) {
            val cb = pendingAccount; pendingAccount = null
            cb?.invoke(if (resultCode == Activity.RESULT_OK) data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME) else null)
        } else if (requestCode == REQ_PICTURE) {
            val cb = pendingPicture; pendingPicture = null
            cb?.invoke(if (resultCode == Activity.RESULT_OK) data else null)
        }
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
        a.recreate()   // every screen reads the new profile's settings
    }

    // ---- managing ----
    fun manage(a: Activity) {
        val ps = Profiles.list(a)
        TvDialog(a, "Manage profiles", "Choose a person to edit.").items(ps.map { it.name }) { i -> manageOne(a, ps[i]) }.button("Cancel").show()
    }

    private fun manageOne(a: Activity, p: Profiles.P) {
        val labels = ArrayList(listOf("Rename", "Change picture", "Change colour", if (p.google.isEmpty()) "Link a Google account" else "Google: ${p.google}"))
        if (p.id != 0) labels.add("Delete this profile")
        TvDialog(a, p.name).items(labels) { i ->
            val refresh = { if (p.id == Profiles.active(a)) a.recreate() }   // show the new look at once when it is the active profile
            when (i) {
                0 -> { val d = TvDialog(a, "Rename").withInput(p.name, "Name"); d.button("Save", primary = true, side = true) { Profiles.update(a, p.id, name = d.text()); refresh() }.button("Cancel", side = true).show() }
                1 -> askPicture(a, p.id) { refresh() }
                2 -> askColor(a) { Profiles.update(a, p.id, color = it); refresh() }
                3 -> askGoogle(a, p.id) { refresh() }
                else -> TvDialog(a, "Delete ${p.name}?", "Their apps order, wallpaper and settings on this TV are removed. This cannot be undone.")
                    .button("Delete", primary = true, side = true) { val wasActive = Profiles.active(a) == p.id; Profiles.remove(a, p.id); if (wasActive) a.recreate() }
                    .button("Cancel", side = true).show()
            }
        }.button("Close").show()
    }
}
