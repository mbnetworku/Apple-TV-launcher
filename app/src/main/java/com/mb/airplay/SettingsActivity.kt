package com.mb.airplay

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** An on/off switch drawn like the ones on Apple devices. */
private class SwitchView(c: Context) : View(c) {
    var on = false
        set(v) { field = v; invalidate() }
    var focused = false
        set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = resources.displayMetrics.density
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension((54 * d).toInt(), (32 * d).toInt())
    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        p.color = if (on) 0xFF34C759.toInt() else if (focused) 0xFFB9BEC8.toInt() else 0xFF59616F.toInt()
        cv.drawRoundRect(RectF(0f, 0f, w, h), h / 2, h / 2, p)
        p.color = Color.WHITE
        p.setShadowLayer(3 * d, 0f, 1 * d, 0x55000000)
        cv.drawCircle(if (on) w - h / 2 else h / 2, h / 2, h / 2 - 3 * d, p)
        p.clearShadowLayer()
    }
}

/** AirPlay options use the launcher-selected palette, with the focused setting previewed at left. */
class SettingsActivity : Activity() {
    // Same look on 1080p and 4K screens (see DisplayScale).
    override fun attachBaseContext(newBase: android.content.Context) { super.attachBaseContext(com.mb.tvlauncher.DisplayScale.wrap(newBase)) }


    private lateinit var list: LinearLayout
    private lateinit var iconBox: FrameLayout
    private lateinit var leftTitle: TextView
    private lateinit var leftSub: TextView
    private var focusIndex = 0

    // Cache the launcher appearance for this render; the launcher owns the theme choice.
    private var dark = false
    private val bgRow get() = if (dark) 0xE5262D38.toInt() else 0x99FFFFFF.toInt()
    private val rowTitle get() = if (dark) 0xFFF1F3F7.toInt() else 0xFF1D2430.toInt()
    private val rowSub get() = if (dark) 0xFFABB4C2.toInt() else 0xFF6B7585.toInt()
    private val arrow get() = if (dark) 0xFF929CAA.toInt() else 0xFF8A93A6.toInt()

    private fun dp(v: Int) = Ui.dp(this, v)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        dark = LauncherAppearance.sync(this)
        val root = FrameLayout(this).apply { background = Ui.themeBackground(this@SettingsActivity) }

        root.addView(TextView(this).apply {
            text = "Settings"; setTextColor(if (dark) 0xFFBCC5D4.toInt() else 0xFF7C8699.toInt()); textSize = 22f; gravity = Gravity.CENTER
        }, FrameLayout.LayoutParams(-1, -2, Gravity.TOP).apply { topMargin = dp(22) })

        val body = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(64), dp(48), dp(64), dp(32)) }

        // Left: big icon + name of the focused row
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL or Gravity.CENTER_VERTICAL }
        iconBox = FrameLayout(this).apply { background = GradientDrawable().apply { cornerRadius = dp(44).toFloat(); setColor(if (dark) 0xFF28313F.toInt() else 0xFF8B9BB5.toInt()) } }
        left.addView(iconBox, LinearLayout.LayoutParams(dp(180), dp(180)).apply { topMargin = dp(70) })
        leftTitle = TextView(this).apply { setTextColor(rowTitle); textSize = 30f; gravity = Gravity.CENTER; setPadding(0, dp(24), 0, 0) }
        leftSub = TextView(this).apply { setTextColor(rowSub); textSize = 18f; gravity = Gravity.CENTER; setPadding(dp(16), dp(8), dp(16), 0) }
        left.addView(leftTitle); left.addView(leftSub)
        body.addView(left, LinearLayout.LayoutParams(0, -1, 4f))

        // Right: the rows
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; clipChildren = false; clipToPadding = false; setPadding(dp(8), dp(40), dp(8), dp(80)) }
        body.addView(ScrollView(this).apply { addView(list); clipChildren = false; clipToPadding = false; isVerticalScrollBarEnabled = false; isVerticalFadingEdgeEnabled = true; setFadingEdgeLength(dp(48)) }, LinearLayout.LayoutParams(0, -1, 6f))

        root.addView(body, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        build()
        if (!AirPlayUpdater.isLauncher(this)) MoreApps.refresh(this) { if (!isFinishing) { currentFocus?.let { focusIndex = rowIndexOf(it) }; build() } }   // keeps the selected row
    }

    private fun setLeft(title: String, sub: String, glyph: Int, icon: android.graphics.drawable.Drawable? = null) {
        leftTitle.text = title; leftSub.text = sub
        iconBox.removeAllViews()
        if (icon != null) iconBox.addView(MoreApps.picture(this, icon), FrameLayout.LayoutParams(dp(140), dp(140), Gravity.CENTER))
        else iconBox.addView(Glyph(this, glyph), FrameLayout.LayoutParams(dp(100), dp(100), Gravity.CENTER))
    }

    // A small grey group title above a few rows (cannot be focused).
    private fun header(text: String) {
        list.addView(TextView(this).apply {
            this.text = text.uppercase(); textSize = 12f; setTextColor(rowSub); letterSpacing = 0.1f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            setPadding(dp(20), dp(12), 0, dp(3))
        }, LinearLayout.LayoutParams(-1, -2))
    }

    /** One compact line: the name on the left, the value (or an on/off switch) on the right. The longer text shows at the left while the row is selected. */
    private fun row(title: String, value: String?, desc: String, glyph: Int, switch: Boolean? = null, icon: android.graphics.drawable.Drawable? = null, onClick: () -> Unit): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(7), dp(14), dp(7))
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(bgRow) }
            isFocusable = true; isClickable = true; isFocusableInTouchMode = true
        }
        val t = TextView(this).apply { text = title; setTextColor(rowTitle); textSize = 17f; maxLines = 1; typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL) }
        // The picture of an app in front of its name ("More apps").
        if (icon != null) box.addView(MoreApps.picture(this, icon), LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(14) })
        box.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        var v: TextView? = null
        var sw: SwitchView? = null
        var chevron: TextView? = null
        if (switch != null) {
            sw = SwitchView(this).also { it.on = switch }
            box.addView(sw, LinearLayout.LayoutParams(-2, -2))
        } else {
            if (!value.isNullOrBlank()) {
                v = TextView(this).apply { text = value; setTextColor(rowSub); textSize = 14f; maxLines = 1; maxWidth = dp(330); ellipsize = android.text.TextUtils.TruncateAt.END; gravity = Gravity.END }
                box.addView(v, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(10) })
            }
            chevron = TextView(this).apply { text = "\u203A"; setTextColor(arrow); textSize = 22f }
            box.addView(chevron)
        }
        box.setOnFocusChangeListener { x, has ->
            (x.background as GradientDrawable).setColor(if (has) 0xFFF2F2F5.toInt() else bgRow)
            t.setTextColor(if (has) 0xFF111111.toInt() else rowTitle)
            v?.setTextColor(if (has) 0xFF4A4F5A.toInt() else rowSub)
            chevron?.setTextColor(if (has) 0xFF4A4F5A.toInt() else arrow)
            sw?.focused = has
            x.animate().scaleX(if (has) 1.03f else 1f).scaleY(if (has) 1.03f else 1f).translationZ(if (has) dp(10).toFloat() else 0f).setDuration(160).start()
            if (has) setLeft(title, desc, glyph, icon)
        }
        box.setOnClickListener { focusIndex = rowIndexOf(it); onClick() }
        list.addView(box, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(4) })
        return box
    }
    // Position among the rows (the group titles are not counted).
    private fun rowIndexOf(v: View): Int {
        var n = 0
        for (i in 0 until list.childCount) { val c = list.getChildAt(i); if (c === v) return n; if (c.isFocusable) n++ }
        return 0
    }

    private fun build() {
        list.removeAllViews()

        header("AirPlay")
        val on = Prefs.enabled(this)
        row("AirPlay", null, if (on) "On. iPhones, iPads and Macs can show their screen on this TV." else "Off. The TV is hidden from iPhones, iPads and Macs.", Glyph.PHONE, on) {
            AirPlayHost.setEnabled(this, !on); build()
        }
        if (!on) { focusIndex = 0; list.post { list.getChildAt(1)?.requestFocus() }; return }

        header("This TV")
        row("Name", Prefs.name(this), "\"${Prefs.name(this)}\" is how this TV appears on your iPhone, iPad or Mac", Glyph.TV) {
            TvDialog(this, "Name of this TV", "Shown in the AirPlay list on your iPhone, iPad or Mac.", Glyph.TV)
                .withInput(Prefs.name(this), "For example Living Room TV")
                .also { d ->
                    d.button("Save", primary = true) {
                        val v = d.text().trim()
                        if (v.isEmpty()) com.mb.tvlauncher.LToast.show(this, "The name cannot be empty")
                        else { Prefs.setName(this, v.take(40)); build() }
                    }
                    d.button("Cancel")
                }.show()
        }

        header("Security")
        val pw = Prefs.password(this)
        row("Password", null, if (pw.isEmpty()) "Off. Anyone on your Wi-Fi can ask to mirror." else "On. Devices must enter the password.", Glyph.LOCK, pw.isNotEmpty()) {
            TvDialog(this, "AirPlay password", "Your iPhone will ask for this password when it connects. At least 4 characters.", Glyph.LOCK)
                .withInput(pw, "Password")
                .also { d ->
                    d.button("Save", primary = true) {
                        val v = d.text().trim()
                        if (v.length < 4) com.mb.tvlauncher.LToast.show(this, "Use at least 4 characters")
                        else { Prefs.setPassword(this, v); build() }
                    }
                    if (pw.isNotEmpty()) d.button("Turn off") { Prefs.setPassword(this, ""); build() }
                    d.button("Cancel")
                }.show()
        }

        val ap = Prefs.approval(this)
        row("Ask before connecting", null, if (ap) "On. The TV asks Allow or Deny when a new device connects." else "Off. Devices connect straight away.", Glyph.SHIELD, ap) {
            Prefs.setApproval(this, !ap); build()
        }

        val n = Prefs.approved(this).size
        row("Always-allowed devices", if (n == 0) "None" else "$n device${if (n == 1) "" else "s"}", if (n == 0) "None yet. Choose \"Always allow\" when a device asks." else "$n device${if (n == 1) "" else "s"}. Press OK to forget them.", Glyph.DEVICES) {
            if (n > 0) TvDialog(this, "Forget always-allowed devices?", "They will have to ask again next time.", Glyph.DEVICES)
                .also { d ->
                    d.button("Forget", primary = true) { Prefs.clearApproved(this); build() }
                    d.button("Cancel")
                }.show()
        }

        // YouTube mode: the iPhone YouTube app cannot send video here, so the TV opens that video in its own YouTube app instead.
        val yt = !Prefs.video(this)
        row("YouTube from iPhone", null, if (yt) "On. When you AirPlay a YouTube video, the TV opens it in its own YouTube app. Photos and Safari videos cannot be sent while this is on." else "Off. Photos and Safari can send videos to the TV, but YouTube cannot.", Glyph.TV, yt) {
            Prefs.setVideo(this, yt); build()
        }

        header("Display")
        val fill = Prefs.fill(this)
        row("Mirror picture", if (fill) "Fill the TV" else "Fit the screen", "Fit shows the whole phone screen with black bars. Fill crops the edges so a full-screen video covers the whole TV. While mirroring you can also press OK to switch.", Glyph.TV) {
            Prefs.setFill(this, !fill); build()
        }
        // The question for a connecting phone can appear over any app, once Android allows it.
        val pop = AirPlayHost.canPopUp()
        row("Pop-up over other apps", null, if (pop) "On. A connecting phone asks to be allowed, whatever app is open." else "Off. Press OK, then allow Apple TV Home, so the question appears over any app.", Glyph.PHONE, pop) {
            if (!pop) runCatching {
                startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    android.net.Uri.parse("package:" + packageName)))
            }.onFailure { com.mb.tvlauncher.LToast.show(this, "Open Settings > Apps > Special access > Display over other apps") }
        }

        // The other free apps by the same maker. Inside the launcher they have their own page in its Settings.
        header("More apps")
        if (AirPlayUpdater.isLauncher(this)) row("More apps", MoreApps.summary(this), "Free apps by the same maker. Press OK to see them.", Glyph.DEVICES) {
            runCatching { startActivity(android.content.Intent().setClassName(packageName, "com.mb.tvlauncher.SettingsActivity").putExtra("page", "moreapps")) }
        } else MoreApps.others(this).forEach { a ->
            row(a.name, MoreApps.stateText(this, a), a.about, Glyph.TV, icon = MoreApps.icon(this, a)) { MoreApps.press(this, a) { if (!isFinishing) build() } }
        }

        header("Software update")
        val ver = AirPlayUpdater.current(this)
        if (AirPlayUpdater.isLauncher(this)) {
            // Inside the launcher the launcher updates itself (and AirPlay with it): open its update screen.
            row("Software update", "Version $ver", "AirPlay is part of the Apple TV Home launcher, so it is updated together with it. Press OK to open the update screen.", Glyph.TV) {
                runCatching { startActivity(android.content.Intent().setClassName(packageName, "com.mb.tvlauncher.SettingsActivity").putExtra("page", "update")) }
            }
        } else {
            row("Check for updates", "Version $ver", "Looks for a newer AirPlay TV on GitHub and installs it for you.", Glyph.TV) {
                com.mb.tvlauncher.LToast.show(this, "Checking…")
                Prefs.setUpdateSkip(this, "")
                AirPlayUpdater.check(this) { info, failed ->
                    if (isFinishing) return@check
                    when {
                        info != null -> AirPlayUpdater.showPrompt(this, info)
                        failed -> com.mb.tvlauncher.LToast.show(this, "Could not check. Is the TV online?")
                        else -> com.mb.tvlauncher.LToast.show(this, "You have the newest version ($ver)")
                    }
                }
            }
            val auto = Prefs.updateAuto(this)
            row("Automatic check", null, if (auto) "On. A pop-up appears when a new version is out." else "Off. Use Check for updates when you want.", Glyph.SHIELD, auto) {
                Prefs.setUpdateAuto(this, !auto); build()
            }
            val ch = AirPlayUpdater.channel(this)
            row("Update channel", AirPlayUpdater.channelName(ch), "Production: only normal releases. Beta: also test releases, to try a new version first.", Glyph.DEVICES) {
                TvDialog(this, "Update channel", "Production = normal releases. Beta = also test releases before they go to everyone.")
                    .items(listOf("Production (recommended)", "Beta (test releases first)"), ch) { w -> Prefs.setUpdateChannel(this, w); Prefs.setUpdateSkip(this, ""); build() }
                    .button("Cancel").show()
            }
        }

        list.post {
            val rows = (0 until list.childCount).map { list.getChildAt(it) }.filter { it.isFocusable }
            rows.getOrNull(focusIndex.coerceIn(0, maxOf(0, rows.size - 1)))?.requestFocus()
        }
    }

    override fun onResume() {
        super.onResume()
        // Back from the "display over other apps" screen: show the new On / Off state.
        if (list.childCount > 0) build()
        // Follow changes made in Apple TV Home when the user returns to AirPlay Settings.
        val currentTheme = LauncherAppearance.sync(this)
        if (currentTheme != dark) {
            dark = currentTheme
            recreate()
        }
    }
}
