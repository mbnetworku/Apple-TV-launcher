package com.mb.tvlauncher

import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityOptions
import android.app.AlertDialog
import android.bluetooth.BluetoothAdapter
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.PorterDuff
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@SuppressLint("SetTextI18n", "ViewConstructor")
class MainActivity : Activity() {
    // Same look on 1080p and 4K screens (see DisplayScale).
    override fun attachBaseContext(newBase: android.content.Context) { super.attachBaseContext(Profiles.wrap(DisplayScale.wrap(newBase))) }


    private class AppEntry(val label: String, val component: ComponentName?, val info: ResolveInfo?, val kind: Int = 0) {
        val pkg: String? get() = component?.packageName
    }

    private lateinit var rows: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var clock: TextView
    private lateinit var bigClock: TextView
    private lateinit var bigAmPm: TextView
    private lateinit var bigDate: TextView
    private lateinit var bigBox: LinearLayout
    private lateinit var inputGroup: View
    private val topKeyed = HashMap<String, View>()
    private val recentClosedAt = HashMap<String, Long>()
    // Top bar buttons the user switched off in Settings > Top bar.
    private fun topHidden(key: String) = (prefs.getString("top_hidden", "") ?: "").split(',').contains(key)
    private fun applyTopPrefs() {
        topKeyed.forEach { (k, v) -> v.visibility = if (topHidden(k)) View.GONE else View.VISIBLE }
    }
    private lateinit var btGroup: View
    private lateinit var lanGroup: View
    private lateinit var wifiGroup: View
    private lateinit var wifiText: TextView
    private lateinit var wallpaperView: WallpaperView
    // Dimming amount: more in the app grid, a little in dark mode, none in light mode.
    private fun baseDim(grid: Boolean) = if (grid) 0.22f else if (LauncherAppearance.isDark(this)) 0.12f else 0f
    private fun setShade(grid: Boolean, animate: Boolean) = wallpaperView.setDim(baseDim(grid), animate)
    private lateinit var shelfBox: FrameLayout
    private lateinit var shelfBack: ImageView
    private lateinit var shelfLogo: ImageView
    private lateinit var shelfName: TextView
    private var gridMode = false
    private var spacerH = 0
    private var gridTop = 0
    private var dockFrame: View? = null   // the glass frame around the first row
    private var movingPkg: String? = null
    // When the app was picked up; the same long press would otherwise drop it again straight away.
    private var moveStartedAt = 0L
    private var visibleApps: MutableList<AppEntry> = ArrayList()
    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("home", Context.MODE_PRIVATE) }
    private var appliedDarkTheme = false
    private val tick = object : Runnable {
        override fun run() {
            val now = Date()
            val h24 = prefs.getBoolean("clock24", false)
            // Settings > Clock time zone shows another zone in the launcher when the device's own zone is wrong or unset.
            val zone = prefs.getString("clock_tz", null)?.let { java.util.TimeZone.getTimeZone(it) }
            fun fmt(p: String, l: Locale) = SimpleDateFormat(p, l).also { if (zone != null) it.timeZone = zone }
            clock.text = fmt(if (h24) "HH:mm" else "h:mm a", Locale.US).format(now)
            bigClock.text = fmt(if (h24) "HH:mm" else "h:mm", Locale.US).format(now)
            bigAmPm.text = if (h24) "" else fmt("a", Locale.US).format(now)
            bigDate.text = fmt("EEEE, d MMMM", Locale.getDefault()).format(now)
            updateStatus()
            handler.postDelayed(this, 5_000)
        }
    }

    // Icons per row: 8 = small, 6 = medium (default), 5 = large, 4 = extra large (set in Settings > Icon size).
    // True when the screen is taller than wide (device rotated to portrait).
    private val portrait: Boolean get() = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT
    // Six tiles is the roomy default; the saved choice still controls the grid, capped at three in portrait.
    private val perRow: Int get() = prefs.getInt("cols", 6).coerceIn(3, 10).let { if (portrait) minOf(it, 3) else it }
    private lateinit var pill: LinearLayout
    // The top-bar buttons (Input, clock, Control Center, Settings). Each one is its own frosted-glass button like the dock.
    private val topButtons = ArrayList<Pair<View, Float>>()
    private fun topBg(v: View, radius: Float, focused: Boolean = v.hasFocus()) {
        v.background = when {
            // Selected: the same glass, just brighter (not a milky white fill).
            focused -> glass(radius, 0x78)
            // In the full app list the icons scroll up under the bar: solid dark buttons keep them from showing through.
            gridMode -> GradientDrawable().apply { cornerRadius = radius; setColor(0xF2121418.toInt()); setStroke(1, 0x44FFFFFF) }
            // Exactly the glass of the first row (the dock): same strength, same thin edge.
            else -> glass(radius, 0x28)
        }
    }
    // ---- notifications ----
    private var notifBell: View? = null

    /** Shows the bell at the top only when something is waiting; hides it when there is nothing. */
    fun refreshNotifications() {
        notifBell?.visibility = if (UpdateChecker.pending(this) != null) View.VISIBLE else View.GONE
    }

    // The list behind the bell. Today it holds the software update; picking it opens the update card.
    private fun showNotifications() {
        val u = UpdateChecker.pending(this)
        if (u == null) { refreshNotifications(); LToast.show(this, "No notifications"); return }
        com.mb.airplay.TvDialog(this, "Notifications")
            .items(listOf("Software update: version ${u.version} is ready")) { UpdateChecker.showPrompt(this, u) }
            .button("Close")
            .show()
    }

    private fun registerTop(v: View, radius: Float) { topButtons.add(v to radius); topBg(v, radius, false) }
    private var controlPanelDepth = 0
    private var panelBackdropSaved = false
    private var savedShelfLogoAlpha = 0.8f
    private var savedShelfNameAlpha = 1f
    private var panelBackdropRestore: Runnable? = null

    private var wheelAt = 0L  // time of the last mouse-wheel step

    private fun hoverFocus(v: View) {
        v.isFocusableInTouchMode = true
        v.setOnHoverListener { x, e ->
            if (e.action == android.view.MotionEvent.ACTION_HOVER_ENTER && !x.hasFocus() &&
                android.os.SystemClock.uptimeMillis() - wheelAt > 500) x.requestFocus()
            false
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    // Fade the enlarged selected-app art while a glass panel is open, without hiding launcher icons.
    private fun beginControlPanelBackdrop() {
        panelBackdropRestore?.let(handler::removeCallbacks)
        panelBackdropRestore = null
        if (!panelBackdropSaved) {
            savedShelfLogoAlpha = shelfLogo.alpha
            savedShelfNameAlpha = shelfName.alpha
            panelBackdropSaved = true
        }
        controlPanelDepth++
        shelfLogo.animate().cancel()
        shelfName.animate().cancel()
        shelfLogo.animate().alpha(0.16f).setDuration(180L).start()
        shelfName.animate().alpha(0.22f).setDuration(180L).start()
    }

    // Restore selected-app art only after nested Control Center popups have all closed.
    private fun endControlPanelBackdrop() {
        controlPanelDepth = (controlPanelDepth - 1).coerceAtLeast(0)
        if (controlPanelDepth > 0) return
        val restore = Runnable {
            if (controlPanelDepth == 0 && panelBackdropSaved) {
                shelfLogo.animate().cancel()
                shelfName.animate().cancel()
                shelfLogo.animate().alpha(savedShelfLogoAlpha).setDuration(180L).start()
                shelfName.animate().alpha(savedShelfNameAlpha).setDuration(180L).withEndAction {
                    if (controlPanelDepth == 0) panelBackdropSaved = false
                }.start()
            }
            panelBackdropRestore = null
        }
        panelBackdropRestore = restore
        handler.postDelayed(restore, 180L)
    }

    // A real pane of glass is never one flat tint: light catches its top edge and it's dimmer
    // lower down. A two-stop diagonal gradient plus a soft white edge gives that in one drawable,
    // cheap enough to use everywhere instead of the flat semi-transparent fills this file had before.
    private fun glass(radius: Float, baseAlpha: Int = 0x55): GradientDrawable {
        val hi = (minOf(0xFF, baseAlpha + 0x22) shl 24) or 0xFFFFFF
        val lo = (maxOf(0x00, baseAlpha - 0x25) shl 24) or 0xFFFFFF
        return GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(hi, lo)).apply {
            cornerRadius = radius
            setStroke(1, 0x55FFFFFF)
        }
    }

    private fun hiddenSet(): MutableSet<String> = HashSet(prefs.getStringSet("hidden", emptySet()) ?: emptySet())
    private fun saveHidden(s: Set<String>) = prefs.edit().putStringSet("hidden", s).apply()
    private fun savedOrder(): List<String> = (prefs.getString("order", "") ?: "").split("|").filter { it.isNotEmpty() }
    private fun saveOrder(list: List<String>) = prefs.edit().putString("order", list.joinToString("|")).apply()

    private fun statusGroup(kind: Int, label: String, labelView: TextView? = null, target: String? = null): LinearLayout {
        val g = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(dp(14), dp(4), dp(16), dp(4))
            isFocusable = true
            isClickable = true
            hoverFocus(this)
            setOnFocusChangeListener { v, has ->
                if (has) Tick.play(this@MainActivity, 0)
                topBg(v, dp(19).toFloat(), has)
                v.animate().scaleX(if (has) 1.1f else 1f).scaleY(if (has) 1.1f else 1f).setDuration(140).start()
            }
            setOnClickListener {
                Tick.play(this@MainActivity, 1)
                open(Intent(this@MainActivity, SettingsActivity::class.java).putExtra("page", target ?: "main"))
            }
        }
        registerTop(g, dp(19).toFloat())
        g.addView(StatusIcon(this, kind), LinearLayout.LayoutParams(dp(20), dp(20)))
        val t = labelView ?: TextView(this)
        t.text = label
        t.setTextColor(Color.WHITE)
        t.textSize = 14f
        t.maxLines = 1
        t.setPadding(dp(4), 0, 0, 0)
        g.addView(t)
        return g
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        PowerService.ensureOn(this)   // switch the helper back on after an app update, when Android allows it
        super.onCreate(savedInstanceState)
        // Remember the palette used to build the home controls so they can refresh after Settings closes.
        appliedDarkTheme = LauncherAppearance.isDark(this)
        SystemBar.apply(this)  // hide or show the bottom system bar (Settings > System bar)

        val root = FrameLayout(this)
        wallpaperView = WallpaperView(this)
        root.addView(wallpaperView, FrameLayout.LayoutParams(-1, -1))
        // "Top shelf": in the reference design the big picture above the dock follows the icon you are on. Android apps
        // do not supply that artwork, so this shows the focused app art large, blurred and tinted, with
        // its logo and name in the middle. It fades out when you go down into the full app grid.
        shelfBack = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        shelfLogo = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            if (android.os.Build.VERSION.SDK_INT >= 21) {
                elevation = dp(14).toFloat()
                clipToOutline = true
                outlineProvider = object : android.view.ViewOutlineProvider() {
                    override fun getOutline(v: View, o: android.graphics.Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(30).toFloat()) }
                }
            }
        }
        shelfName = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 26f; gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setShadowLayer(14f, 0f, 3f, 0xAA000000.toInt())
        }
        shelfBox = FrameLayout(this).apply {
            alpha = 0f
            // Only the top part of the screen: below it the wash is invisible, and a smaller layer is cheaper to draw on a weak GPU.
            addView(shelfBack, FrameLayout.LayoutParams(-1, dp(250)))
            addView(shelfLogo, FrameLayout.LayoutParams(dp(120), dp(120), Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply { topMargin = dp(150) })
            addView(shelfName, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply { topMargin = dp(290) })
        }
        root.addView(shelfBox, FrameLayout.LayoutParams(-1, -1))
        // Dimming is done by the wallpaper itself (colour filter), so there is no extra full-screen layer on top of it.
        wallpaperView.setDim(baseDim(false), false)

        pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
            // Room around the buttons so the selected one can grow a little without being cut off at the edge of this box.
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        btGroup = statusGroup(StatusIcon.BLUETOOTH, "Bluetooth", null, "bt")
        lanGroup = statusGroup(StatusIcon.LAN, "LAN", null, "main")
        wifiText = TextView(this)
        wifiGroup = statusGroup(StatusIcon.WIFI, "Wi-Fi", wifiText, "wifi")
        clock = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 18f
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(4), dp(16), dp(4))
            isFocusable = true
            isClickable = true
            hoverFocus(this)
            // The clock opens the launcher's own Date and time page (it has a row that opens the TV's own screen).
            setOnClickListener { open(Intent(this@MainActivity, SettingsActivity::class.java).putExtra("page", "datetime")) }
            setOnFocusChangeListener { v, has ->
                topBg(v, dp(19).toFloat(), has)
                v.animate().scaleX(if (has) 1.1f else 1f).scaleY(if (has) 1.1f else 1f).setDuration(140).start()
            }
        }
        bigClock = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 96f; typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            setShadowLayer(12f, 0f, 3f, 0xAA000000.toInt())
        }
        bigAmPm = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 30f
            setShadowLayer(10f, 0f, 2f, 0xAA000000.toInt())
        }
        bigDate = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 28f
            setShadowLayer(10f, 0f, 2f, 0xAA000000.toInt())
        }
        val bigTime = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
            addView(bigClock)
            addView(bigAmPm, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(8); bottomMargin = dp(18) })
        }
        bigBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(bigTime)
            addView(bigDate)
        }
        val controlCenterButton = FrameLayout(this).apply {
            isFocusable = true
            isClickable = true
            contentDescription = "Control Center"
            hoverFocus(this)
            addView(StatusIcon(this@MainActivity, StatusIcon.CONTROL_CENTER), FrameLayout.LayoutParams(dp(21), dp(21), Gravity.CENTER))
            setOnClickListener { Tick.play(this@MainActivity, 1); showControlCenter() }
            setOnFocusChangeListener { v, has ->
                topBg(v, dp(19).toFloat(), has)
                v.animate().scaleX(if (has) 1.14f else 1f).scaleY(if (has) 1.14f else 1f).setDuration(140).start()
            }
        }
        val settingsButton = FrameLayout(this).apply {
            isFocusable = true
            isClickable = true
            contentDescription = "Settings"
            hoverFocus(this)
            addView(StatusIcon(this@MainActivity, StatusIcon.GEAR), FrameLayout.LayoutParams(dp(21), dp(21), Gravity.CENTER))
            setOnClickListener {
                Tick.play(this@MainActivity, 1)
                open(Intent(this@MainActivity, SettingsActivity::class.java))
            }
            setOnFocusChangeListener { v, has ->
                topBg(v, dp(19).toFloat(), has)
                v.animate().scaleX(if (has) 1.14f else 1f).scaleY(if (has) 1.14f else 1f).setDuration(140).start()
            }
        }
        // Profile picture at the top: shows who is using the TV and opens the profile switcher.
        val profileButton = FrameLayout(this).apply {
            isFocusable = true
            isClickable = true
            contentDescription = "Profile"
            hoverFocus(this)
            addView(AvatarView(this@MainActivity, Profiles.current(this@MainActivity)), FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER))
            setOnClickListener { Tick.play(this@MainActivity, 1); ProfileUi.showSwitcher(this@MainActivity) }
            setOnFocusChangeListener { v, has ->
                topBg(v, dp(19).toFloat(), has)
                v.animate().scaleX(if (has) 1.14f else 1f).scaleY(if (has) 1.14f else 1f).setDuration(140).start()
            }
        }
        // Notifications bell: only on screen while something is waiting (for now: a software update). Opens the list.
        val notifButton = FrameLayout(this).apply {
            isFocusable = true
            isClickable = true
            contentDescription = "Notifications"
            visibility = View.GONE
            hoverFocus(this)
            addView(BellView(this@MainActivity), FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER))
            setOnClickListener { Tick.play(this@MainActivity, 1); showNotifications() }
            setOnFocusChangeListener { v, has ->
                topBg(v, dp(19).toFloat(), has)
                v.animate().scaleX(if (has) 1.14f else 1f).scaleY(if (has) 1.14f else 1f).setDuration(140).start()
            }
        }
        notifBell = notifButton
        val recentsButton = FrameLayout(this).apply {
            isFocusable = true
            isClickable = true
            contentDescription = "Recent apps"
            hoverFocus(this)
            addView(StatusIcon(this@MainActivity, StatusIcon.RECENTS), FrameLayout.LayoutParams(dp(21), dp(21), Gravity.CENTER))
            setOnClickListener { Tick.play(this@MainActivity, 1); showRecents() }
            setOnFocusChangeListener { v, has ->
                topBg(v, dp(19).toFloat(), has)
                v.animate().scaleX(if (has) 1.14f else 1f).scaleY(if (has) 1.14f else 1f).setDuration(140).start()
            }
        }
        inputGroup = statusGroup(StatusIcon.INPUT, "Input", null, null).apply {
            visibility = View.VISIBLE
            setOnClickListener { openInputs() }
        }
        val gap = dp(10)
        val btnH = dp(38)
        registerTop(clock, dp(19).toFloat()); registerTop(controlCenterButton, dp(19).toFloat()); registerTop(settingsButton, dp(19).toFloat()); registerTop(recentsButton, dp(19).toFloat()); registerTop(profileButton, dp(19).toFloat()); registerTop(notifButton, dp(19).toFloat())
        topKeyed["profile"] = profileButton
        topKeyed["recents"] = recentsButton; topKeyed["clock"] = clock; topKeyed["cc"] = controlCenterButton
        pill.addView(inputGroup, LinearLayout.LayoutParams(-2, btnH))
        pill.addView(notifButton, LinearLayout.LayoutParams(btnH, btnH).apply { marginStart = gap })
        pill.addView(profileButton, LinearLayout.LayoutParams(btnH, btnH).apply { marginStart = gap })
        // Network icon: a cable symbol when the TV is on Ethernet, the Wi-Fi symbol when it is on Wi-Fi (icon only, round button).
        for (g in listOf(lanGroup, wifiGroup)) {
            (g as LinearLayout).apply { setPadding(0, 0, 0, 0); gravity = Gravity.CENTER; getChildAt(1).visibility = View.GONE }
            (g.getChildAt(0).layoutParams as LinearLayout.LayoutParams).apply { width = dp(22); height = dp(22) }
            pill.addView(g, LinearLayout.LayoutParams(btnH, btnH).apply { marginStart = gap })
        }
        pill.addView(recentsButton, LinearLayout.LayoutParams(btnH, btnH).apply { marginStart = gap })
        pill.addView(clock, LinearLayout.LayoutParams(-2, btnH).apply { marginStart = gap })
        pill.addView(controlCenterButton, LinearLayout.LayoutParams(btnH, btnH).apply { marginStart = gap })
        pill.addView(settingsButton, LinearLayout.LayoutParams(btnH, btnH).apply { marginStart = gap })

        val screenH = resources.displayMetrics.heightPixels
        spacerH = (screenH * 0.66f).toInt()
        rows = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            setPadding(dp(32), 0, dp(32), (screenH * 0.35f).toInt())
        }
        // The home scroll position is driven by setGridMode (one smooth animation). The stock ScrollView also jumps by itself
        // to reveal a newly focused tile, which made the row change jerk; returning 0 switches that jump off.
        scroll = object : ScrollView(this) {
            override fun computeScrollDeltaToGetChildRectOnScreen(rect: android.graphics.Rect?): Int = 0
        }.apply { isVerticalScrollBarEnabled = false; clipChildren = false; clipToPadding = false }
        scroll.addView(rows)
        root.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        bigBox.visibility = View.GONE   // The reference design has no big left-hand clock, only the small one top right
        root.addView(bigBox, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply { topMargin = dp(24); marginStart = dp(48) })
        root.addView(pill, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply { topMargin = dp(16); marginEnd = dp(24) })
        setContentView(root)
    }

    @Suppress("DEPRECATION")
    private fun updateStatus() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val wifiUp = cm.getNetworkInfo(ConnectivityManager.TYPE_WIFI)?.isConnected == true
        val lanUp = cm.getNetworkInfo(ConnectivityManager.TYPE_ETHERNET)?.isConnected == true
        lanGroup.visibility = if (lanUp && !topHidden("network")) View.VISIBLE else View.GONE
        if (wifiUp) {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val ssid = wm.connectionInfo?.ssid?.removeSurrounding("\"").orEmpty()
            wifiText.text = if (ssid.isBlank() || ssid == "<unknown ssid>") "Wi-Fi" else ssid
            wifiGroup.visibility = if (topHidden("network")) View.GONE else View.VISIBLE
        } else {
            wifiGroup.visibility = View.GONE
        }
        val bt = runCatching { BluetoothAdapter.getDefaultAdapter()?.isEnabled == true }.getOrDefault(false)
        btGroup.visibility = if (bt) View.VISIBLE else View.GONE
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) SystemBar.apply(this)  // keep the bottom system bar hidden (or shown) as chosen
    }

    // Result of Android's Google account picker (profiles).
    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) { super.onActivityResult(requestCode, resultCode, data); ProfileUi.onResult(requestCode, resultCode, data) }

    override fun onResume() {
        refreshNotifications()
        if (!Profiles.onboarded(this)) window.decorView.postDelayed({ if (!isFinishing) ProfileUi.onboardingIfNeeded(this) }, 3000)   // first-run profile set-up
        Resolution.apply(this)   // ask for the best (or chosen) screen mode

        super.onResume()
        wallpaperView.warmUp()
        // The built-in AirPlay receiver runs for as long as the launcher is alive, so phones always see the TV.
        com.mb.airplay.AirPlayHost.ensureStarted(this)
        G10Remote.start(this)   // connect the G10 remote by itself (one TV box model only)
        // Quiet update check (at most every 6 hours, only when switched on in Settings > Software update).
        handler.postDelayed({ if (!isFinishing) UpdateChecker.autoCheck(this) { refreshNotifications() } }, 4000)
        // Recreate the lightweight launcher screen when the Appearance page changed its saved palette.
        val currentDarkTheme = LauncherAppearance.isDark(this)
        if (currentDarkTheme != appliedDarkTheme) {
            appliedDarkTheme = currentDarkTheme
            recreate()
            return
        }
        Tick.quiet(900) // the first icon is focused by itself when Home appears: no tick for that
        SystemBar.apply(this)
        pill.visibility = if (prefs.getBoolean("hide_bar", false)) View.GONE else View.VISIBLE
        // The Input button is only shown on a TV that actually has inputs (HDMI, AV, antenna...).
        inputGroup.visibility = if (hasInputs() && !topHidden("input")) View.VISIBLE else View.GONE
        applyTopPrefs()
        updateStatus()
        if (movingPkg == null) populate()
        handler.post(tick)
        // The remote's Source button (via SourceKeyService) asks for the Input list.
        if (intent?.getBooleanExtra("showInputs", false) == true) {
            intent.removeExtra("showInputs")
            handler.postDelayed({ openInputs() }, 400)
        }
    }

    override fun onPause() {
        G10Remote.stopSearch()
        SystemBar.stop()
        handler.removeCallbacks(tick)
        super.onPause()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        movingPkg = null
        firstTile()?.requestFocus()
        setGridMode(false)
    }

    // Calm backdrop colour for an app: its own colour, darkened. Whites and greys (YouTube) go near-black,
    // like the real shelf in the reference design, so the screen never turns into a bright block.
    private fun shelfTint(art: android.graphics.Bitmap): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(edgeColor(art), hsv)
        if (hsv[1] < 0.18f) return 0xFF1C1C1E.toInt()
        hsv[1] = minOf(1f, hsv[1] * 0.95f)
        hsv[2] = minOf(hsv[2], 0.62f) * 0.8f
        return Color.HSVToColor(hsv)
    }

    // Called when a dock tile gets focus: show its art on the shelf. Any other row hides the shelf.
    private fun showShelf(art: android.graphics.Bitmap?, name: String, rowIndex: Int, youtube: Boolean = false, plain: Boolean = false) {
        if (art == null || rowIndex != 0) {
            shelfBox.animate().cancel()
            shelfBox.alpha = 0f
            return
        }
        // Directional focus changes can happen several times per second on a TV remote. Update the
        // lightweight backdrop directly so they do not stack drawable crossfades on the UI thread.
        val tint = shelfTint(art)
        // Use the app color as a faint wash instead of an opaque sheet that hides the TV wallpaper.
        val tintWithAlpha = (0x55 shl 24) or (tint and 0x00FFFFFF)
        val fresh: android.graphics.drawable.Drawable = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(tintWithAlpha, 0x22050505, 0x00050505)
        )
        shelfBack.setImageDrawable(fresh)
        shelfLogo.animate().cancel(); shelfName.animate().cancel(); shelfBox.animate().cancel()
        // YouTube is shown like the reference design: the big red logo with the word beside it, and no separate name below.
        val lp = shelfLogo.layoutParams as FrameLayout.LayoutParams
        val wantW = if (youtube) dp(330) else dp(120)
        val wantH = if (youtube) dp(90) else dp(120)
        val wantTop = if (youtube) dp(170) else dp(150)
        // Only touch the layout when the size really changes: setting it every time forced a relayout on every key press.
        if (lp.width != wantW || lp.height != wantH || lp.topMargin != wantTop) { lp.width = wantW; lp.height = wantH; lp.topMargin = wantTop; shelfLogo.layoutParams = lp }
        // YouTube and plain glyph icons (no full-bleed tile) are shown with no background plate, shadow or rounded frame.
        val bare = youtube || plain
        shelfLogo.scaleType = if (bare) ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            shelfLogo.elevation = if (bare) 0f else dp(14).toFloat()
            shelfLogo.clipToOutline = !bare
        }
        shelfLogo.setImageBitmap(if (youtube) youtubeShelfArt else art)
        shelfName.visibility = if (youtube) View.GONE else View.VISIBLE
        shelfName.text = name
        // Slightly soften only the enlarged focused app icon so its tile does not overpower the wallpaper.
        shelfLogo.alpha = if (bare) 1f else if (LauncherAppearance.isDark(this)) 0.72f else 0.80f
        shelfLogo.scaleX = 1f; shelfLogo.scaleY = 1f
        shelfName.alpha = 1f; shelfName.translationY = 0f
        shelfBox.alpha = 1f
    }

    private fun setGridMode(on: Boolean, focused: View? = null) {
        // The look only changes when the mode changes, but the scroll is always brought in line: after Home the
        // scroll is back at the top while the mode can still be "on", which left the lower rows off the screen.
        val changed = gridMode != on
        gridMode = on
        if (changed) setShade(on, true)
        if (changed) bigBox.animate().alpha(if (on) 0f else 1f).setDuration(110).start()
        // In the full app list the first row scrolls up under the status bar. Making the bar a solid
        // dark capsule there keeps the icons from showing through it; back on the home screen it
        // returns to the see-through glass.
        if (changed) topButtons.forEach { topBg(it.first, it.second) }
        var target = if (on) maxOf(0, spacerH - gridTop) else 0
        // Keep the focused tile and its name fully on the screen, also on the last rows.
        if (on && focused != null) {
            val loc = IntArray(2); focused.getLocationOnScreen(loc)
            // The reference design keeps the selected row around the middle of the screen; the rows above stay partly in view.
            val centerY = loc[1] + scroll.scrollY + focused.height / 2
            target = maxOf(0, centerY - (resources.displayMetrics.heightPixels * 0.52f).toInt())
        }
        if (target == scroll.scrollY && rowAnim?.isRunning != true) return
        // One animation at a time: a new key press takes over from the current position instead of fighting the old one.
        rowAnim?.cancel()
        val distance = kotlin.math.abs(target - scroll.scrollY)
        rowAnim = ObjectAnimator.ofInt(scroll, "scrollY", scroll.scrollY, target).apply {
            duration = (230 + distance * 0.16f).toLong().coerceIn(230L, 360L)
            // Starts quickly and settles softly, like the reference row change.
            interpolator = android.view.animation.PathInterpolator(0.22f, 0.8f, 0.2f, 1f)
            start()
        }
    }
    private var rowAnim: ObjectAnimator? = null

    @Deprecated("Stay on the home screen")
    override fun onBackPressed() { }

    // Mouse wheel on the home screen: each notch acts like pressing Down / Up on the remote.
    override fun dispatchGenericMotionEvent(ev: android.view.MotionEvent): Boolean {
        if (ev.action == android.view.MotionEvent.ACTION_SCROLL && movingPkg == null) {
            wheelAt = android.os.SystemClock.uptimeMillis()  // tiles move under the pointer now: ignore hover for a moment
            val key = if (ev.getAxisValue(android.view.MotionEvent.AXIS_VSCROLL) < 0) KeyEvent.KEYCODE_DPAD_DOWN else KeyEvent.KEYCODE_DPAD_UP
            dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
            dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
            return true
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (e.action == KeyEvent.ACTION_DOWN) wallpaperView.warmUp()   // keeps the GPU clock up while the remote is in use
        if (movingPkg != null) {
            if (e.action == KeyEvent.ACTION_DOWN) {
                when (e.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> moveBy(-1)
                    KeyEvent.KEYCODE_DPAD_RIGHT -> moveBy(1)
                    KeyEvent.KEYCODE_DPAD_UP -> moveBy(-perRow)
                    KeyEvent.KEYCODE_DPAD_DOWN -> moveBy(perRow)
                    // While moving, Menu puts the app down and shows its options (Hide, Uninstall).
                    KeyEvent.KEYCODE_MENU -> {
                        val p = movingPkg
                        endMove()
                        visibleApps.firstOrNull { it.pkg == p }?.let { showMenu(it) }
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BACK -> {
                        // Ignore the key-repeat of the long press that picked the app up.
                        val fresh = e.repeatCount == 0 && android.os.SystemClock.uptimeMillis() - moveStartedAt > 800
                        if (fresh) endMove()
                    }
                }
            }
            return true
        }
        if (e.keyCode == KeyEvent.KEYCODE_TV_INPUT) {
            if (e.action == KeyEvent.ACTION_UP) openInputs()
            return true
        }
        // A remote with a dedicated Settings key can open Control Center directly from the home screen.
        if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0 && e.keyCode == KeyEvent.KEYCODE_SETTINGS) {
            showControlCenter()
            return true
        }
        if (e.action == KeyEvent.ACTION_DOWN && e.keyCode == KeyEvent.KEYCODE_MENU) {
            val tag = currentFocus?.tag as? String
            visibleApps.firstOrNull { it.pkg == tag }?.let { showMenu(it); return true }
            // On non-app controls, Menu becomes the remote shortcut for Control Center.
            if (e.repeatCount == 0) { showControlCenter(); return true }
        }
        return super.dispatchKeyEvent(e)
    }

    private fun moveBy(delta: Int) {
        val pkg = movingPkg ?: return
        val from = visibleApps.indexOfFirst { it.pkg == pkg }
        if (from < 0) return
        val to = (from + delta).coerceIn(0, visibleApps.size - 1)
        if (to == from) return
        val item = visibleApps.removeAt(from)
        visibleApps.add(to, item)
        saveOrder(visibleApps.mapNotNull { it.pkg })
        populate(keep = true, focusPkg = pkg)
    }

    private fun dropOn(pkg: String?, x: Float, y: Float) {
        if (pkg == null) return
        val from = visibleApps.indexOfFirst { it.pkg == pkg }
        val loc = IntArray(2)
        var to = -1
        var best = Float.MAX_VALUE
        visibleApps.forEachIndexed { idx, other ->
            val t = other.pkg?.let { findTile(it) } ?: return@forEachIndexed
            t.getLocationOnScreen(loc)
            val cx = loc[0] + t.width / 2f
            val cy = loc[1] + t.height / 2f
            val d = (cx - x) * (cx - x) + (cy - y) * (cy - y)
            if (d < best) { best = d; to = idx }
            if (idx == visibleApps.size - 1) {
                val afterLast = y > loc[1] + t.height || (y >= loc[1] && x > cx)
                if (afterLast) { to = idx; best = 0f }
            }
        }
        if (from >= 0 && to >= 0 && to != from) {
            val item = visibleApps.removeAt(from)
            visibleApps.add(to, item)
            saveOrder(visibleApps.mapNotNull { it.pkg })
        }
        populate(keep = true, focusPkg = pkg)
    }

    private fun endMove() {
        movingPkg = null
        LToast.show(this, "Placed")
    }

    // Draw a neutral, translucent glass Control Center so the TV artwork remains visible behind it.
    // Items the user switched off in Settings > Control Center ("sound", "bluetooth", "sleep", "input", "datetime", "accessibility", "apps", "airplay").
    private fun ccHidden(key: String) = (prefs.getString("cc_hidden", "") ?: "").split(',').contains(key)

    /** Simple box blur on a small bitmap: `passes` times, each averaging `radius` pixels around (rows then columns). */
    private fun boxBlur(bmp: android.graphics.Bitmap, radius: Int, passes: Int) {
        val w = bmp.width; val h = bmp.height
        val px = IntArray(w * h); bmp.getPixels(px, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        fun pass(src: IntArray, dst: IntArray, len: Int, count: Int, stride: Int, step: Int) {
            for (line in 0 until count) {
                val base = line * stride
                for (i in 0 until len) {
                    var r = 0; var g = 0; var b = 0; var n = 0
                    for (k in -radius..radius) {
                        val j = (i + k).coerceIn(0, len - 1)
                        val p = src[base + j * step]
                        r += (p shr 16) and 255; g += (p shr 8) and 255; b += p and 255; n++
                    }
                    dst[base + i * step] = (0xFF shl 24) or ((r / n) shl 16) or ((g / n) shl 8) or (b / n)
                }
            }
        }
        repeat(passes) {
            pass(px, tmp, w, h, w, 1)   // along every row
            pass(tmp, px, h, w, 1, w)   // along every column
        }
        bmp.setPixels(px, 0, w, 0, 0, w, h)
    }

    private fun showControlCenter() {
        val dlg = android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar)
        beginControlPanelBackdrop()
        dlg.setOnDismissListener { endControlPanelBackdrop() }
        dlg.window?.apply {
            addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            attributes = attributes.apply { dimAmount = 0.22f }
            // Heavy blur of everything behind, like the reference Control Center: only soft colour is left.
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                attributes = attributes.apply { blurBehindRadius = dp(60) }
            }
        }
        dlg.setCanceledOnTouchOutside(true)
        val openedAt = System.currentTimeMillis()

        // Use the same smoke-glass neutrals and soft light focus used by the rest of the launcher UI.
        fun tileBackground(radius: Int, focused: Boolean = false, power: Boolean = false) =
            GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                when {
                    // Soft filled glass with no outline, like the reference design; the selected tile is a solid pale fill.
                    power && focused -> intArrayOf(0xF2F4F4F8.toInt(), 0xF0E6E6EB.toInt())
                    power -> intArrayOf(0x30FFFFFF, 0x1CFFFFFF)
                    focused -> intArrayOf(0xF2F4F4F8.toInt(), 0xF0E6E6EB.toInt())
                    else -> intArrayOf(0x30FFFFFF, 0x1CFFFFFF)
                }
            ).apply {
                cornerRadius = dp(radius).toFloat()
                // Thin bright rim around every glass tile (not on the selected, solid one).
                if (!focused) setStroke(dp(1), 0x80FFFFFF.toInt())
            }

        // Keep labels white while focus uses a pale blue lift instead of turning the tile white.
        fun focusable(
            view: View,
            texts: List<TextView>,
            grow: Float,
            glyphs: List<View>,
            normalBackground: android.graphics.drawable.Drawable,
            focusedBackground: android.graphics.drawable.Drawable,
            minClickDelayMs: Long = 450L,
            action: () -> Unit
        ) {
            view.isFocusable = true
            view.isFocusableInTouchMode = true
            view.isClickable = true
            view.background = normalBackground
            view.setOnFocusChangeListener { focusedView, hasFocus ->
                if (hasFocus) Tick.play(this@MainActivity, 0)
                focusedView.background = if (hasFocus) focusedBackground else normalBackground
                if (android.os.Build.VERSION.SDK_INT >= 21) {
                    focusedView.elevation = if (hasFocus) dp(12).toFloat() else 0f
                }
                val focusInk = if (hasFocus) 0xFF202124.toInt() else Color.WHITE
                glyphs.forEach { glyph ->
                    when (glyph) {
                        is GlyphView -> { glyph.ink = focusInk; glyph.invalidate() }
                        is StatusIcon -> glyph.setInk(focusInk)
                        is WifiToggleVisual -> glyph.isHighlighted = hasFocus
                    }
                }
                texts.forEachIndexed { index, label ->
                    label.setTextColor(when {
                        !hasFocus -> 0xFFF5F5F7.toInt()
                        index == 0 -> 0xFF202124.toInt()
                        else -> 0xFF55565B.toInt()
                    })
                }
                focusedView.animate().cancel()
                focusedView.animate()
                    .scaleX(if (hasFocus) grow else 1f)
                    .scaleY(if (hasFocus) grow else 1f)
                    .setInterpolator(DecelerateInterpolator(1.6f))
                    .setDuration(150)
                    .withLayer()
                    .start()
            }
            view.setOnHoverListener { hoveredView, event ->
                if (event.action == android.view.MotionEvent.ACTION_HOVER_ENTER && !hoveredView.hasFocus()) {
                    hoveredView.requestFocus()
                }
                false
            }
            view.setOnClickListener {
                if (System.currentTimeMillis() - openedAt < minClickDelayMs) return@setOnClickListener
                Tick.play(this@MainActivity, 1)
                dlg.dismiss()
                action()
            }
        }

        // Use one text helper so TV labels stay readable and ellipsize instead of wrapping.
        fun label(text: String, size: Float, color: Int) = TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }

        // Build a short two-line status tile with enough width for a TV remote's focus highlight.
        fun statusTile(icon: View, titleText: String, detailText: String, action: () -> Unit): View {
            // Medium-weight Roboto keeps short control names crisp and consistent with the launcher headings.
            // Clean text without a blur shadow (the shadow smudged the text on the pale selected tile).
            val title = label(titleText, 15f, Color.WHITE).apply {
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            val detail = label(detailText, 11.5f, 0xDDF5F8FF.toInt()).apply {
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            }
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8), dp(4), dp(6), dp(4))
                addView(icon, LinearLayout.LayoutParams(dp(18), dp(18)))
                val textColumn = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(title)
                    addView(detail)
                }
                addView(textColumn, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(6) })
            }
            focusable(card, listOf(title, detail), 1.025f, listOf(icon), tileBackground(30), tileBackground(30, focused = true), action = action)
            return card
        }

        // Format the network state from Android's active connection so the shortcuts show real status.
        val connectivity = getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val networkType = runCatching {
            connectivity.activeNetworkInfo?.takeIf { it.isConnected }?.type
        }.getOrNull()
        val wifiRaw = wifiText.text.toString()
        val wifiStatus = if (wifiRaw.isNotBlank() && wifiRaw != "Wi-Fi") {
            wifiRaw
        } else if (networkType == android.net.ConnectivityManager.TYPE_WIFI) {
            "Connected"
        } else {
            "Not connected"
        }
        val bluetoothOn = runCatching {
            android.bluetooth.BluetoothAdapter.getDefaultAdapter()?.isEnabled == true
        }.getOrDefault(false)
        val dndOn = android.os.Build.VERSION.SDK_INT >= 23 && runCatching {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            manager.currentInterruptionFilter != android.app.NotificationManager.INTERRUPTION_FILTER_ALL
        }.getOrDefault(false)
        val sleepEnd = prefs.getLong("control_center_sleep_end", 0L)
        val sleepRemaining = ((sleepEnd - System.currentTimeMillis() + 59_999L) / 60_000L).coerceAtLeast(0L)
        val sleepSummary = if (sleepRemaining > 0L) "$sleepRemaining min remaining" else "Off"

        // Create an Android TV sleep request that the firmware can launch when its chosen timer ends.
        fun sleepRequest() = Intent(this, SleepReceiver::class.java)
        fun sleepPendingIntent(): android.app.PendingIntent {
            val mutability = if (android.os.Build.VERSION.SDK_INT >= 23) android.app.PendingIntent.FLAG_IMMUTABLE else 0
            return android.app.PendingIntent.getBroadcast(
                this,
                4201,
                sleepRequest(),
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or mutability
            )
        }
        fun showSleepTimer() {
            val alarm = getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
            val currentEnd = prefs.getLong("control_center_sleep_end", 0L)
            val timerIsActive = currentEnd > System.currentTimeMillis()
            val currentMinutes = ((currentEnd - System.currentTimeMillis() + 59_999L) / 60_000L).coerceAtLeast(0L)
            val sleepDialog = android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar)
            beginControlPanelBackdrop()
            sleepDialog.setOnDismissListener { endControlPanelBackdrop() }
            sleepDialog.window?.apply {
                addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                attributes = attributes.apply { dimAmount = 0.14f }
                if (android.os.Build.VERSION.SDK_INT >= 31) {
                    addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    attributes = attributes.apply { blurBehindRadius = dp(18) }
                }
            }
            sleepDialog.setCanceledOnTouchOutside(true)

            // Reuse the neutral translucent glass and focus animation used by Control Center.
            val menu = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                clipChildren = false
                clipToPadding = false
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(0x704E4F54.toInt(), 0x68424449.toInt(), 0x6036383D.toInt())
                ).apply {
                    cornerRadius = dp(24).toFloat()
                    setStroke(dp(1), 0x66FFFFFF.toInt())
                }
            }
            val heading = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(8), dp(2), dp(8), dp(8))
                addView(label("Sleep Timer", 18f, Color.WHITE))
                addView(label(
                    if (timerIsActive) "$currentMinutes minutes remaining" else "Choose when the TV should sleep",
                    11f,
                    0xDDF5F8FF.toInt()
                ))
            }
            menu.addView(heading, LinearLayout.LayoutParams(-1, -2))

            // The first glass row cancels the timer; the other rows schedule a new system sleep request.
            val minuteOptions = intArrayOf(0, 15, 30, 60, 90)
            val optionViews = ArrayList<View>()
            minuteOptions.forEachIndexed { index, minutes ->
                val optionTitle = when {
                    index == 0 && timerIsActive -> "Cancel timer"
                    index == 0 -> "Off"
                    else -> "$minutes minutes"
                }
                val optionSubtitle = if (index == 0) {
                    if (timerIsActive) "Turn off the active timer" else "No timer"
                } else {
                    "Put the TV to sleep after $minutes minutes"
                }
                val titleView = label(optionTitle, 15f, Color.WHITE).apply {
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                }
                val subtitleView = label(optionSubtitle, 11.5f, 0xDDF5F8FF.toInt())
                val option = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(12), dp(4), dp(10), dp(4))
                    contentDescription = optionTitle
                    addView(titleView)
                    addView(subtitleView)
                }
                focusable(
                    option,
                    listOf(titleView, subtitleView),
                    1.015f,
                    emptyList(),
                    tileBackground(14),
                    tileBackground(14, focused = true)
                ) {
                    if (minutes == 0) {
                        alarm.cancel(sleepPendingIntent())
                        prefs.edit().remove("control_center_sleep_end").apply()
                    } else {
                        val triggerAt = System.currentTimeMillis() + minutes * 60_000L
                        runCatching {
                            val pending = sleepPendingIntent()
                            if (android.os.Build.VERSION.SDK_INT >= 21) {
                                // An alarm-clock alarm is exact and, unlike setExact, needs no "Alarms and reminders" permission on Android 12+.
                                val show = android.app.PendingIntent.getActivity(this, 4202, Intent(this, MainActivity::class.java), android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT)
                                try {
                                    alarm.setAlarmClock(android.app.AlarmManager.AlarmClockInfo(triggerAt, show), pending)
                                } catch (e: SecurityException) {
                                    // A TV that refuses exact alarms: an inexact one can come a few minutes late but still puts the TV to sleep.
                                    alarm.setAndAllowWhileIdle(android.app.AlarmManager.RTC, triggerAt, pending)
                                }
                            } else if (android.os.Build.VERSION.SDK_INT >= 19) {
                                alarm.setExact(android.app.AlarmManager.RTC, triggerAt, pending)
                            } else {
                                alarm.set(android.app.AlarmManager.RTC, triggerAt, pending)
                            }
                            prefs.edit().putLong("control_center_sleep_end", triggerAt).apply()
                        }.onFailure {
                            LToast.show(this, "Could not set the sleep timer")
                            android.util.Log.e("TVH", "sleep timer setup failed", it)
                        }
                    }
                    sleepDialog.dismiss()
                }
                optionViews.add(option)
                menu.addView(option, LinearLayout.LayoutParams(-1, dp(48)).apply {
                    if (index > 0) topMargin = dp(5)
                })
            }

            // Animate the pop-up into view, then focus the first option for D-pad use.
            menu.alpha = 0f
            menu.scaleX = 0.97f
            menu.scaleY = 0.97f
            menu.translationY = dp(6).toFloat()
            sleepDialog.setContentView(menu)
            sleepDialog.show()
            sleepDialog.window?.apply {
                setLayout(minOf(dp(350), resources.displayMetrics.widthPixels - dp(48)), ViewGroup.LayoutParams.WRAP_CONTENT)
                setGravity(Gravity.CENTER)
                decorView.systemUiVisibility = window.decorView.systemUiVisibility
            }
            menu.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                .setDuration(220).setInterpolator(DecelerateInterpolator(1.5f)).start()
            optionViews.firstOrNull()?.requestFocus()
        }

        // Make the power tile prominent but leave it unfocused when the panel opens.
        val powerIcon = GlyphView(this, GlyphView.POWER)
        val powerLabel = label("Power Off", 15f, Color.WHITE).apply { typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
        val powerTile = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(8))
            contentDescription = "Power off TV"
            addView(powerIcon, LinearLayout.LayoutParams(dp(46), dp(46)))
            addView(powerLabel, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) })
        }
        focusable(
            powerTile,
            listOf(powerLabel),
            1.035f,
            listOf(powerIcon),
            tileBackground(24, power = true),
            tileBackground(24, focused = true, power = true)
        ) {
            // This box has no shutdown screen; the closest thing is sleep, done through the small Sleep button service.
            if (PowerService.isOn()) {
                if (!PowerService.sleep()) LToast.show(this, "The TV did not go to sleep")
            } else {
                com.mb.airplay.TvDialog(this, "Turn on the Sleep button", "To put the TV to sleep from here, switch on \"Apple TV Home Sleep\" in Accessibility. It only presses the sleep action and reads nothing on the screen.")
                    .button("Open Accessibility", primary = true) { open(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                    .button("Cancel").show()
            }
        }

        // Use the right stack for Wi-Fi and Do Not Disturb, matching the reference's main controls.
        fun settingsPage(pageName: String) = {
            open(Intent(this, SettingsActivity::class.java).putExtra("page", pageName))
        }

        // Show connection details and direct connection or Settings actions in a compact glass pop-up.
        fun showConnectionPopup(isWifi: Boolean) {
            val wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as android.net.wifi.WifiManager
            val adapter = android.bluetooth.BluetoothAdapter.getDefaultAdapter()
            val wifiEnabledAtOpen = runCatching { wifiManager.isWifiEnabled }.getOrDefault(false)
            val wifiLine = when {
                !wifiEnabledAtOpen -> "Wi-Fi is off"
                networkType == android.net.ConnectivityManager.TYPE_WIFI -> wifiStatus
                else -> "Not connected"
            }
            val bluetoothPermissionMissing = android.os.Build.VERSION.SDK_INT >= 31 &&
                checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) != android.content.pm.PackageManager.PERMISSION_GRANTED
            val pairedCount = if (bluetoothPermissionMissing) -1 else {
                runCatching { adapter?.bondedDevices?.size ?: 0 }.getOrDefault(0)
            }
            val bluetoothLine = when {
                adapter == null -> "Not available on this TV"
                bluetoothPermissionMissing -> "Allow Bluetooth access in Settings"
                !runCatching { adapter.isEnabled }.getOrDefault(false) -> "Off"
                pairedCount == 1 -> "On · 1 paired device"
                else -> "On · $pairedCount paired devices"
            }

            val popup = android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar)
            beginControlPanelBackdrop()
            popup.setOnDismissListener { endControlPanelBackdrop() }
            popup.window?.apply {
                addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                attributes = attributes.apply { dimAmount = 0.14f }
                if (android.os.Build.VERSION.SDK_INT >= 31) {
                    addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    attributes = attributes.apply { blurBehindRadius = dp(18) }
                }
            }
            popup.setCanceledOnTouchOutside(true)

            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                clipChildren = false
                clipToPadding = false
                setPadding(dp(16), dp(14), dp(16), dp(14))
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(0x8052565C.toInt(), 0x78474B51.toInt(), 0x70393B40.toInt())
                ).apply {
                    cornerRadius = dp(22).toFloat()
                    setStroke(dp(1), 0x77FFFFFF.toInt())
                }
            }
            val buttons = ArrayList<View>()
            val titleLabel = label(if (isWifi) "Wi-Fi" else "Bluetooth", 18f, Color.WHITE).apply {
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            val stateLabel = label(if (isWifi) wifiLine else bluetoothLine, 12f, 0xE5F5F8FF.toInt()).apply {
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            }
            // Draw the switch inside a fixed viewport so platform-specific Switch insets cannot clip it.
            val wifiToggle = if (isWifi) WifiToggleVisual(this, wifiEnabledAtOpen) else null
            val titleRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                contentDescription = when {
                    !isWifi -> "Bluetooth"
                    wifiEnabledAtOpen -> "Wi-Fi On. Press OK to turn it off"
                    else -> "Wi-Fi Off. Press OK to turn it on"
                }
                addView(titleLabel, LinearLayout.LayoutParams(0, -2, 1f))
                wifiToggle?.let {
                    addView(it, LinearLayout.LayoutParams(dp(48), dp(28)).apply { marginEnd = dp(3) })
                }
            }
            val heading = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(4), 0, dp(4), dp(10))
                addView(titleRow, LinearLayout.LayoutParams(-1, if (isWifi) dp(44) else -2))
                addView(stateLabel)
            }
            card.addView(heading, LinearLayout.LayoutParams(-1, -2))

            // Poll the radio state so a successful toggle returns to a freshly updated Control Center.
            fun requestWifiToggle() {
                val currentlyEnabled = runCatching { wifiManager.isWifiEnabled }.getOrDefault(false)
                val requestedEnabled = !currentlyEnabled
                // Android permits this request for our older target; some TV firmware can still reject it.
                val accepted = runCatching { wifiManager.setWifiEnabled(requestedEnabled) }.getOrDefault(false)
                if (!accepted) {
                    wifiToggle?.isWifiEnabled = currentlyEnabled
                    stateLabel.text = if (currentlyEnabled) "Wi-Fi is on" else "Wi-Fi is off"
                    LToast.show(this, "Opening Wi-Fi settings")
                    popup.dismiss()
                    openWifiChooser()
                    return
                }

                wifiToggle?.isWifiEnabled = requestedEnabled
                titleRow.contentDescription = if (requestedEnabled) "Wi-Fi is turning on" else "Wi-Fi is turning off"
                stateLabel.text = if (requestedEnabled) "Turning Wi-Fi on…" else "Turning Wi-Fi off…"
                titleRow.isEnabled = false

                fun waitForRadioState(remainingChecks: Int) {
                    handler.postDelayed({
                        val stateMatches = runCatching { wifiManager.isWifiEnabled == requestedEnabled }.getOrDefault(false)
                        if (stateMatches) {
                            popup.dismiss()
                            handler.postDelayed({ showControlCenter() }, 300L)
                        } else if (remainingChecks > 0) {
                            waitForRadioState(remainingChecks - 1)
                        } else {
                            popup.dismiss()
                            LToast.show(this, "Wi-Fi did not change; opening settings")
                            openWifiChooser()
                        }
                    }, 500L)
                }
                waitForRadioState(10)
            }

            // The focused header row acts as a remote-friendly Wi-Fi switch; the switch graphic shows its state.
            if (isWifi) {
                focusable(
                    titleRow,
                    listOf(titleLabel),
                    1.015f,
                    listOfNotNull(wifiToggle),
                    tileBackground(15),
                    tileBackground(15, focused = true),
                    minClickDelayMs = 0L,
                    action = { requestWifiToggle() }
                )
                buttons.add(titleRow)
            }

            // Reuse the TV-friendly focus animation, with no opening delay on this second pop-up.
            fun popupAction(title: String, action: () -> Unit) {
                val titleView = label(title, 14f, Color.WHITE).apply {
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                }
                val button = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(12), 0, dp(10), 0)
                    addView(titleView, LinearLayout.LayoutParams(0, -2, 1f))
                }
                focusable(
                    button,
                    listOf(titleView),
                    1.015f,
                    emptyList(),
                    tileBackground(15),
                    tileBackground(15, focused = true),
                    action = {
                        popup.dismiss()
                        action()
                    },
                    minClickDelayMs = 0L
                )
                card.addView(button, LinearLayout.LayoutParams(-1, dp(44)).apply {
                    if (card.childCount > 1) topMargin = dp(7)
                })
                buttons.add(button)
            }

            if (isWifi) {
                popupAction("Connect to a network") { openWifiChooser() }
                popupAction("Wi-Fi Settings") { settingsPage("wifi")() }
            } else {
                if (adapter != null && !bluetoothPermissionMissing) {
                    popupAction(if (bluetoothLine == "Off") "Turn Bluetooth On" else "Turn Bluetooth Off") {
                        if (android.os.Build.VERSION.SDK_INT >= 31 &&
                            checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) != android.content.pm.PackageManager.PERMISSION_GRANTED
                        ) {
                            settingsPage("bt")()
                        } else {
                            val accepted = runCatching {
                                if (adapter.isEnabled) adapter.disable() else adapter.enable()
                            }.getOrDefault(false)
                            if (!accepted) LToast.show(this, "Open Bluetooth Settings to change this")
                        }
                    }
                }
                // Paired devices with their state, like the reference panel (needs the Bluetooth permission on Android 12+).
                if (adapter != null && !bluetoothPermissionMissing && runCatching { adapter.isEnabled }.getOrDefault(false)) {
                    runCatching { adapter.bondedDevices.toList().sortedBy { (it.name ?: it.address).lowercase() }.take(6) }.getOrNull()?.forEach { d ->
                        val connected = runCatching { android.bluetooth.BluetoothDevice::class.java.getMethod("isConnected").invoke(d) as Boolean }.getOrDefault(false)
                        popupAction((d.name ?: d.address) + "  ·  " + (if (connected) "Connected" else "Paired")) { settingsPage("bt")() }
                    }
                }
                popupAction("Bluetooth Settings · Pair devices") { settingsPage("bt")() }
            }

            popup.setContentView(card)
            popup.show()
            popup.window?.apply {
                setLayout(minOf(dp(330), resources.displayMetrics.widthPixels - dp(48)), ViewGroup.LayoutParams.WRAP_CONTENT)
                setGravity(Gravity.TOP or Gravity.END)
                attributes = attributes.apply {
                    x = dp(32)
                    y = dp(84)
                }
                decorView.systemUiVisibility = window.decorView.systemUiVisibility
            }
            card.alpha = 0f
            card.scaleX = 0.97f
            card.scaleY = 0.97f
            card.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(190).setInterpolator(DecelerateInterpolator(1.5f)).start()
            buttons.firstOrNull()?.requestFocus()
        }

        // On a cable connection the first tile says Ethernet and opens the TV network settings, like the reference design.
        val onEthernet = networkType == android.net.ConnectivityManager.TYPE_ETHERNET
        val wifiTile = if (onEthernet) statusTile(StatusIcon(this, StatusIcon.LAN), "Ethernet", "Connected") {
            val net = Intent().setClassName("com.android.tv.settings", "com.android.tv.settings.connectivity.NetworkActivity")
            if (packageManager.resolveActivity(net, 0) != null) open(net) else open(Intent(Settings.ACTION_WIRELESS_SETTINGS))
        } else statusTile(StatusIcon(this, StatusIcon.WIFI), "Wi-Fi", wifiStatus) {
            // On HP4105 firmware, open the native network sidebar directly when Wi-Fi needs a network.
            val wifiEnabled = runCatching {
                (applicationContext.getSystemService(Context.WIFI_SERVICE) as android.net.wifi.WifiManager).isWifiEnabled
            }.getOrDefault(false)
            val wifiConnected = runCatching {
                val manager = getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
                manager.getNetworkInfo(android.net.ConnectivityManager.TYPE_WIFI)?.isConnected == true
            }.getOrDefault(false)
            if (isHp4105Device() && wifiEnabled && !wifiConnected) openWifiChooser()
            else showConnectionPopup(true)
        }
        val dndTile = statusTile(
            StatusIcon(this, StatusIcon.DND),
            "Sound settings",
            if (dndOn) "Do Not Disturb on" else "Display and sound",
            {
                // This firmware exposes TV Sound settings through the Android TV Settings activity.
                open(Intent().setClassName(
                    "com.android.tv.settings",
                    "com.android.tv.settings.device.displaysound.DisplaySoundActivity"
                ))
            }
        )
        val bluetoothTile = statusTile(
            StatusIcon(this, StatusIcon.BLUETOOTH),
            "Bluetooth",
            if (bluetoothOn) "On" else "Off",
            { showConnectionPopup(false) }
        )
        val sleepTimerTile = statusTile(
            GlyphView(this, GlyphView.CLOCK),
            "Sleep Timer",
            sleepSummary,
            { showSleepTimer() }
        )

        // Put power beside the two connection tiles, matching the reference image's main control cluster.
        val mainRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
        }
        mainRow.addView(powerTile, LinearLayout.LayoutParams(dp(104), dp(104)))
        val connectionColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            addView(wifiTile, LinearLayout.LayoutParams(-1, dp(48)))
            if (!ccHidden("sound")) addView(dndTile, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(6) })
        }
        mainRow.addView(connectionColumn, LinearLayout.LayoutParams(0, dp(104), 1f).apply { marginStart = dp(8) })

        // Put a Bluetooth device shortcut beside the working sleep timer below the main controls.
        val deviceRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val showBluetooth = !ccHidden("bluetooth")
        val showSleep = !ccHidden("sleep")
        if (showBluetooth) deviceRow.addView(bluetoothTile, LinearLayout.LayoutParams(0, dp(42), 1f).apply { if (showSleep) marginEnd = dp(4) })
        if (showSleep) deviceRow.addView(sleepTimerTile, LinearLayout.LayoutParams(0, dp(42), 1f).apply { if (showBluetooth) marginStart = dp(4) })

        // Keep the reference's shortcuts; volume remains controlled with the TV remote.
        // Build the four small round shortcuts like the icon-only controls in the reference.
        fun quickAction(icon: View, title: String, action: () -> Unit): View {
            val circle = FrameLayout(this).apply {
                contentDescription = title
                addView(icon, FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
            }
            circle.layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { gravity = Gravity.CENTER }
            focusable(
                circle,
                emptyList(),
                1.04f,
                listOf(icon),
                tileBackground(30),
                tileBackground(30, focused = true),
                action = action
            )
            return circle
        }

        // Offer direct access to installed TV apps from the magnifier shortcut.
        // Spotlight search like Apple TV: a search field on top and the matching apps below, filtered while you type.
        fun showSpotlight() {
            val apps = visibleApps.filter { it.component != null }.sortedBy { it.label.lowercase() }
            val dialog = android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar)
            val root = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(40), dp(36), dp(40), dp(16))
                setBackgroundColor(0xCC0B0E13.toInt())
            }
            // The rounded search field with a magnifier, like the reference Search screen.
            val pill = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(18), 0, dp(18), 0)
                background = GradientDrawable().apply { cornerRadius = dp(26).toFloat(); setColor(0x33FFFFFF) }
            }
            pill.addView(StatusIcon(this, StatusIcon.SEARCH), LinearLayout.LayoutParams(dp(22), dp(22)))
            // The launcher's own keyboard instead of Android's: the typed text shows in this field.
            val query = StringBuilder()
            val field = TextView(this).apply {
                text = "Search"
                setTextColor(0x99FFFFFF.toInt()); textSize = 20f
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), 0, 0, 0)
            }
            fun showQuery() {
                field.text = if (query.isEmpty()) "Search" else query.toString() + "\u2502"
                field.setTextColor(if (query.isEmpty()) 0x99FFFFFF.toInt() else Color.WHITE)
            }
            pill.addView(field, LinearLayout.LayoutParams(0, -1, 1f))
            root.addView(pill, LinearLayout.LayoutParams(minOf(dp(560), resources.displayMetrics.widthPixels - dp(80)), dp(52)))
            var doRender: (String) -> Unit = {}
            val searchKeys = com.mb.airplay.LKeyboard(this, true, false, { query.append(it); showQuery(); doRender(query.toString()) },
                { if (query.isNotEmpty()) { query.deleteCharAt(query.length - 1); showQuery(); doRender(query.toString()) } }, { }, 34)
            root.addView(searchKeys, LinearLayout.LayoutParams(minOf(dp(560), resources.displayMetrics.widthPixels - dp(80)), -2).apply { topMargin = dp(10) })
            val heading = TextView(this).apply {
                setTextColor(0xCCFFFFFF.toInt()); textSize = 16f; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setPadding(dp(6), dp(26), 0, dp(10))
            }
            root.addView(heading, LinearLayout.LayoutParams(-1, -2))
            val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; clipChildren = false; clipToPadding = false; setPadding(dp(8), dp(12), dp(8), dp(40)) }
            val gridScroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false; clipChildren = false; clipToPadding = false; addView(grid) }
            root.addView(gridScroll, LinearLayout.LayoutParams(-1, 0, 1f))
            val columns = 7
            fun render(query: String) {
                grid.removeAllViews()
                val q = query.trim()
                val found = if (q.isEmpty()) apps else apps.filter { it.label.contains(q, ignoreCase = true) }
                heading.text = if (q.isEmpty()) "All apps" else if (found.isEmpty()) "No results for \u201C$q\u201D" else "Apps"
                found.chunked(columns).forEach { chunk ->
                    val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; clipChildren = false; clipToPadding = false }
                    chunk.forEach { app ->
                        val tile = LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL
                            gravity = Gravity.CENTER_HORIZONTAL
                            isFocusable = true; isClickable = true
                            setPadding(dp(6), dp(10), dp(6), dp(8))
                            background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(0x00FFFFFF) }
                        }
                        val img = ImageView(this).apply {
                            runCatching { setImageDrawable(app.info?.loadIcon(packageManager)) }
                            // Rounded corners like the reference design app icons.
                            outlineProvider = object : android.view.ViewOutlineProvider() {
                                override fun getOutline(v: View, o: android.graphics.Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(16).toFloat()) }
                            }
                            clipToOutline = true
                        }
                        tile.addView(img, LinearLayout.LayoutParams(dp(72), dp(72)))
                        val name = TextView(this).apply {
                            text = app.label; setTextColor(0xE6FFFFFF.toInt()); textSize = 13f; maxLines = 1
                            ellipsize = android.text.TextUtils.TruncateAt.END; gravity = Gravity.CENTER; setPadding(0, dp(8), 0, 0)
                        }
                        tile.addView(name, LinearLayout.LayoutParams(-1, -2))
                        tile.setOnFocusChangeListener { v, has ->
                            (v.background as GradientDrawable).setColor(if (has) 0x40FFFFFF else 0x00FFFFFF)
                            v.animate().scaleX(if (has) 1.1f else 1f).scaleY(if (has) 1.1f else 1f).setDuration(140).start()
                            if (has) Tick.play(this, 0)
                        }
                        tile.setOnClickListener {
                            Tick.play(this, 1)
                            dialog.dismiss()
                            app.component?.let { c -> open(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(c)) }
                        }
                        line.addView(tile, LinearLayout.LayoutParams(0, -2, 1f))
                    }
                    // Keep the last row the same tile width as the others.
                    repeat(columns - chunk.size) { line.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f)) }
                    grid.addView(line, LinearLayout.LayoutParams(-1, -2))
                }
            }
            render("")
            doRender = { render(it) }
            dialog.setContentView(root)
            dialog.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
            // See-through: the home screen stays visible behind, blurred where Android supports it (12+).
            dialog.window?.let { w ->
                w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                w.attributes = w.attributes.apply { dimAmount = 0.1f }
                if (android.os.Build.VERSION.SDK_INT >= 31) {
                    w.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    w.attributes = w.attributes.apply { blurBehindRadius = dp(28) }
                }
            }
            dialog.show()
            dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            searchKeys.firstKey()?.requestFocus()
        }
        fun showAppList() {
            val apps = visibleApps.filter { it.component != null }.sortedBy { it.label.lowercase() }
            com.mb.airplay.TvDialog(this, "Apps")
                .items(apps.map { it.label }) { index ->
                    apps[index].component?.let { component ->
                        open(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(component))
                    }
                }.button("Close").show()
        }
        // The round buttons, in order; the ones hidden in Settings > Control Center are left out.
        val allActions = listOf(
            "input" to quickAction(StatusIcon(this, StatusIcon.INPUT), "TV Input") { openInputs() },
            "datetime" to quickAction(GlyphView(this, GlyphView.CLOCK), "Date and time") {
                open(Intent(this, SettingsActivity::class.java).putExtra("page", "datetime"))
            },
            "accessibility" to quickAction(StatusIcon(this, StatusIcon.ACCESSIBILITY), "Accessibility") {
                open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            },
            "apps" to quickAction(StatusIcon(this, StatusIcon.SEARCH), "Search") { showSpotlight() },
            // AirPlay is built into the launcher: this opens its screen (name, how to connect, Settings).
            "airplay" to quickAction(StatusIcon(this, StatusIcon.AIRPLAY), "AirPlay") {
                // Give the AirPlay screen a blurred picture of this home screen to show through its glass.
                com.mb.airplay.Backdrop.shot = runCatching {
                    val src = window.decorView
                    val w = src.width.coerceAtLeast(1); val h = src.height.coerceAtLeast(1)
                    val small = android.graphics.Bitmap.createBitmap(w / 10 + 1, h / 10 + 1, android.graphics.Bitmap.Config.ARGB_8888)
                    val c = android.graphics.Canvas(small); c.scale(small.width.toFloat() / w, small.height.toFloat() / h); src.draw(c)
                    boxBlur(small, 4, 3); small
                }.onFailure { android.util.Log.w("AirPlayShot", "snapshot failed: $it") }.getOrNull()
                open(Intent(this, com.mb.airplay.MainActivity::class.java))
            },
            "recents" to quickAction(StatusIcon(this, StatusIcon.RECENTS), "Recent apps") { showRecents() }
        ) + customShortcuts().map { sc ->
            // Shortcuts the user added in Settings > Control Center: an Android setting or an app.
            val icon: View = if (sc.type == "A") android.widget.ImageView(this).apply {
                setImageDrawable(runCatching { packageManager.getApplicationIcon(sc.target) }.getOrNull())
            } else StatusIcon(this, StatusIcon.GEAR)
            ("c:" + sc.id) to quickAction(icon, sc.label) {
                if (sc.type == "A") packageManager.getLaunchIntentForPackage(sc.target)?.let { open(it) }
                else open(Intent(sc.target))
            }
        }
        val actions = allActions.filter { !ccHidden(it.first) }.map { it.second }
        // Give Down a predictable path from the connection tiles through devices and the round shortcuts.
        listOf(wifiTile, dndTile, bluetoothTile, sleepTimerTile).forEach { it.id = View.generateViewId() }
        actions.forEach { it.id = View.generateViewId() }
        val firstAction: View? = actions.firstOrNull()
        val deviceTiles = listOfNotNull(bluetoothTile.takeIf { showBluetooth }, sleepTimerTile.takeIf { showSleep })
        fun idOf(v: View?) = v?.id ?: View.NO_ID
        val afterSound: View? = deviceTiles.firstOrNull() ?: firstAction
        wifiTile.nextFocusDownId = idOf(if (ccHidden("sound")) afterSound else dndTile)
        dndTile.nextFocusDownId = idOf(afterSound)
        bluetoothTile.nextFocusDownId = idOf(firstAction)
        sleepTimerTile.nextFocusDownId = idOf(actions.getOrNull(3) ?: actions.lastOrNull())
        powerTile.nextFocusDownId = idOf(afterSound)

        // ---- Tile grid with "Edit Tiles": every tile can be a round button, a wide pill or a big square, and can be moved. ----
        // One description per tile; the views are rebuilt from these each time the size or order changes.
        class CcSpec(val key: String, val title: String, val sub: String?, val icon: () -> View, val click: () -> Unit)
        val ccSpecs = ArrayList<CcSpec>()
        ccSpecs += CcSpec("power", "Power Off", null, { GlyphView(this, GlyphView.POWER) }) { powerTile.performClick() }
        ccSpecs += CcSpec("wifi", if (onEthernet) "Ethernet" else "Wi-Fi", if (onEthernet) "Connected" else wifiStatus,
            { if (onEthernet) StatusIcon(this, StatusIcon.LAN) else StatusIcon(this, StatusIcon.WIFI) }) { wifiTile.performClick() }
        if (!ccHidden("sound")) ccSpecs += CcSpec("sound", "Sound", if (dndOn) "Do Not Disturb" else "Display, sound",
            { StatusIcon(this, StatusIcon.DND) }) { dndTile.performClick() }
        if (showBluetooth) ccSpecs += CcSpec("bluetooth", "Bluetooth", if (bluetoothOn) "On" else "Off",
            { StatusIcon(this, StatusIcon.BLUETOOTH) }) { bluetoothTile.performClick() }
        if (showSleep) ccSpecs += CcSpec("sleep", "Sleep Timer", sleepSummary, { GlyphView(this, GlyphView.CLOCK) }) { sleepTimerTile.performClick() }
        // StandBy: the big clock screen (also available as a round button).
        if (!ccHidden("standby")) ccSpecs += CcSpec("standby", "StandBy", null, { GlyphView(this, GlyphView.CLOCK) }) { dlg.dismiss(); open(Intent(this, StandByActivity::class.java)) }
        // Profile tile: shows who is using the TV and opens the switcher (only when there is more than one profile).
        if (Profiles.enabled(this) && !ccHidden("profile")) ccSpecs += CcSpec("profile", Profiles.current(this).name, "Switch user", { AvatarView(this, Profiles.current(this)) }) { dlg.dismiss(); ProfileUi.showSwitcher(this) }
        val actionIcons: Map<String, () -> View> = mapOf(
            "input" to { StatusIcon(this, StatusIcon.INPUT) },
            "datetime" to { GlyphView(this, GlyphView.CLOCK) },
            "accessibility" to { StatusIcon(this, StatusIcon.ACCESSIBILITY) },
            "apps" to { StatusIcon(this, StatusIcon.SEARCH) },
            "airplay" to { StatusIcon(this, StatusIcon.AIRPLAY) },
            "recents" to { StatusIcon(this, StatusIcon.RECENTS) }
        )
        val customById = customShortcuts().associateBy { "c:" + it.id }
        allActions.filter { !ccHidden(it.first) }.forEach { (key, old) ->
            val custom = customById[key]
            val icon: () -> View = actionIcons[key] ?: {
                if (custom != null && custom.type == "A") android.widget.ImageView(this).apply {
                    setImageDrawable(runCatching { packageManager.getApplicationIcon(custom.target) }.getOrNull())
                } else StatusIcon(this, StatusIcon.GEAR)
            }
            ccSpecs += CcSpec(key, old.contentDescription?.toString() ?: key, null, icon) { old.performClick() }
        }
        val specByKey = ccSpecs.associateBy { it.key }
        fun defaultSize(key: String) = when (key) { "power" -> 2; "wifi", "sound", "bluetooth", "sleep", "profile" -> 1; else -> 0 }
        // Saved layout: "key:size,key:size" in order (size 0 round, 1 pill, 2 big). New tiles go to the end.
        val order = ArrayList<String>()
        val sizes = HashMap<String, Int>()
        (prefs.getString("cc_layout", "") ?: "").split(",").forEach { part ->
            val p = part.split(":")
            if (p.size == 2 && specByKey.containsKey(p[0]) && !order.contains(p[0])) { order.add(p[0]); sizes[p[0]] = (p[1].toIntOrNull() ?: 0).coerceIn(0, 2) }
        }
        ccSpecs.forEach { if (!order.contains(it.key)) { order.add(it.key); sizes[it.key] = defaultSize(it.key) } }
        fun saveLayout() = prefs.edit().putString("cc_layout", order.joinToString(",") { it + ":" + sizes[it] }).apply()

        val ccCols = 6
        val ccWidth = minOf(dp(310), resources.displayMetrics.widthPixels - dp(40)) - dp(20)
        val ccCell = ccWidth / ccCols
        val ccRow = dp(46)
        val ccGap = dp(3)
        val gridHost = FrameLayout(this).apply { clipChildren = false; clipToPadding = false }
        val tileViews = HashMap<String, View>()
        var editMode = false
        var moving: String? = null
        val hint = TextView(this).apply {
            setTextColor(0xCCFFFFFF.toInt()); textSize = 11f; gravity = Gravity.CENTER; visibility = View.GONE
        }
        val editLabel = label("Edit Tiles", 13f, Color.WHITE).apply { typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
        lateinit var renderGrid: (String?) -> Unit
        val home_anim_cc = prefs.getBoolean("anim_cc", true)   // Settings > Animations > Panel animations
        var firstRender = true

        fun buildTile(sp: CcSpec, size: Int): View {
            val icon = sp.icon()
            val texts = ArrayList<TextView>()
            val tile: View
            if (size == 0) {
                tile = FrameLayout(this).apply {
                    contentDescription = sp.title
                    addView(icon, FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
                }
            } else if (size == 2) {
                val t = label(sp.title, 15f, Color.WHITE).apply { typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); gravity = Gravity.CENTER }
                texts.add(t)
                tile = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(8), dp(6), dp(8), dp(6))
                    addView(icon, LinearLayout.LayoutParams(dp(40), dp(40)))
                    addView(t, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(4) })
                    if (sp.sub != null) {
                        val d = label(sp.sub, 11.5f, 0xDDF5F8FF.toInt()); d.gravity = Gravity.CENTER; texts.add(d)
                        addView(d, LinearLayout.LayoutParams(-2, -2))
                    }
                }
            } else {
                val t = label(sp.title, 15f, Color.WHITE).apply { typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
                texts.add(t)
                val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; addView(t) }
                if (sp.sub != null) {
                    val d = label(sp.sub, 11.5f, 0xDDF5F8FF.toInt()); texts.add(d); col.addView(d)
                }
                tile = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(10), dp(2), dp(8), dp(2))
                    addView(icon, LinearLayout.LayoutParams(dp(18), dp(18)))
                    addView(col, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(8) })
                }
            }
            focusable(tile, texts, 1.03f, listOf(icon), tileBackground(30), tileBackground(30, focused = true)) { }
            // Own click: in edit mode OK changes the size and the panel stays open; otherwise it opens the tile like before.
            tile.setOnClickListener {
                if (editMode) {
                    if (moving == null) { sizes[sp.key] = ((sizes[sp.key] ?: 0) + 1) % 3; saveLayout(); renderGrid(sp.key) }
                } else sp.click()
            }
            tile.isLongClickable = true
            tile.setOnLongClickListener {
                if (editMode && moving == null) { moving = sp.key; renderGrid(sp.key); true } else false
            }
            tile.setOnKeyListener { _, code, ev ->
                if (moving != sp.key) return@setOnKeyListener false
                if (ev.action == android.view.KeyEvent.ACTION_DOWN) {
                    val i = order.indexOf(sp.key)
                    val j = when (code) {
                        android.view.KeyEvent.KEYCODE_DPAD_LEFT, android.view.KeyEvent.KEYCODE_DPAD_UP -> i - 1
                        android.view.KeyEvent.KEYCODE_DPAD_RIGHT, android.view.KeyEvent.KEYCODE_DPAD_DOWN -> i + 1
                        else -> i
                    }
                    if (code == android.view.KeyEvent.KEYCODE_DPAD_CENTER || code == android.view.KeyEvent.KEYCODE_ENTER || code == android.view.KeyEvent.KEYCODE_BACK) {
                        if (ev.repeatCount == 0) { moving = null; saveLayout(); renderGrid(sp.key) }   // OK puts the tile down
                    } else if (j != i && j >= 0 && j < order.size) {
                        order[i] = order[j]; order[j] = sp.key; renderGrid(sp.key)
                    }
                }
                true   // swallow every key while a tile is being moved
            }
            return tile
        }

        renderGrid = { focusKey ->
            gridHost.removeAllViews(); tileViews.clear()
            val taken = Array(40) { BooleanArray(ccCols) }
            order.forEach { key ->
                val sp = specByKey[key] ?: return@forEach
                val size = sizes[key] ?: 0
                val w = if (size == 0) 1 else 3
                val h = if (size == 2) 2 else 1
                var r = 0; var col = -1
                while (col < 0 && r < 38) {
                    for (c in 0..ccCols - w) {
                        var free = true
                        for (rr in r until r + h) for (cc in c until c + w) if (taken[rr][cc]) free = false
                        if (free) { col = c; break }
                    }
                    if (col < 0) r++
                }
                if (col < 0) return@forEach
                for (rr in r until r + h) for (cc in col until col + w) taken[rr][cc] = true
                val v = buildTile(sp, size)
                if (moving == key) v.alpha = 0.85f
                gridHost.addView(v, FrameLayout.LayoutParams(w * ccCell - 2 * ccGap, h * ccRow - 2 * ccGap).apply {
                    leftMargin = col * ccCell + ccGap; topMargin = r * ccRow + ccGap
                })
                tileViews[key] = v
                // Tiles fade and rise in one after another when the panel opens, and quickly when sizes or order change.
                if (home_anim_cc) {
                    v.alpha = 0f; v.translationY = dp(10).toFloat()
                    val delay = if (firstRender) 35L * tileViews.size else 0L
                    android.animation.ObjectAnimator.ofFloat(v, View.ALPHA, 0f, 1f).apply { startDelay = delay; duration = if (firstRender) 240L else 140L; start() }
                    android.animation.ObjectAnimator.ofFloat(v, View.TRANSLATION_Y, dp(10).toFloat(), 0f).apply { startDelay = delay; duration = if (firstRender) 240L else 140L; start() }
                }
            }
            hint.text = if (moving != null) "Arrows move the tile   OK puts it down" else "OK changes size   Hold OK to move"
            hint.visibility = if (editMode) View.VISIBLE else View.GONE
            editLabel.text = if (editMode) "Done" else "Edit Tiles"
            (focusKey?.let { tileViews[it] })?.requestFocus()
        }
        renderGrid(null)
        firstRender = false
        val editButton = LinearLayout(this).apply { gravity = Gravity.CENTER; setPadding(dp(16), 0, dp(16), 0); addView(editLabel) }
        focusable(editButton, listOf(editLabel), 1.04f, emptyList(), tileBackground(30), tileBackground(30, focused = true)) { }
        editButton.setOnClickListener { editMode = !editMode; moving = null; renderGrid(null); editButton.requestFocus() }   // the panel stays open
        // Hold OK on the button: put every tile back to the standard layout.
        editButton.isLongClickable = true
        editButton.setOnLongClickListener {
            if (!editMode) return@setOnLongClickListener false
            order.clear(); sizes.clear()
            ccSpecs.forEach { order.add(it.key); sizes[it.key] = defaultSize(it.key) }
            saveLayout(); renderGrid(null); editButton.requestFocus(); LToast.show(this, "Tiles reset"); true
        }

        // Assemble a lightly tinted glass card that keeps the TV background visible.
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            setPadding(dp(10), dp(10), dp(10), dp(10))
            // No dark card: the tiles float on the blurred screen, as in the reference design.
        }
        // Header like the reference design: the time at the top left of the panel.
        val clockFmt = if (prefs.getBoolean("clock24", false)) "HH:mm" else "h:mm a"
        panel.addView(TextView(this).apply {
            text = java.text.SimpleDateFormat(clockFmt, java.util.Locale.getDefault()).format(java.util.Date())
            setTextColor(0xCCFFFFFF.toInt()); textSize = 14f; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); setPadding(dp(6), 0, 0, dp(6))
        }, LinearLayout.LayoutParams(-1, -2))
        panel.addView(gridHost, LinearLayout.LayoutParams(-1, -2))
        panel.addView(hint, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        panel.addView(editButton, LinearLayout.LayoutParams(-2, dp(30)).apply { topMargin = dp(8); gravity = Gravity.CENTER_HORIZONTAL })
        val shortcutRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        // Let focus lift past panel edges so the TV's directional selection never gets clipped.
        fun unclip(view: View) {
            if (view is ViewGroup) {
                view.clipChildren = false
                view.clipToPadding = false
                for (index in 0 until view.childCount) unclip(view.getChildAt(index))
            }
        }
        unclip(panel)
        // Fade and lift the glass panel in gently instead of making it pop onto the screen.
        // Grows out of the top-right corner, where the Control Center icon is.
        panel.pivotX = minOf(dp(310), resources.displayMetrics.widthPixels - dp(40)).toFloat()   // grows from the top-right
        panel.pivotY = 0f
        panel.alpha = 0f
        panel.scaleX = 0.86f
        panel.scaleY = 0.86f
        panel.translationY = -dp(8).toFloat()
        // The window covers the whole screen so the blur does too; the tiles sit in the top-right corner.
        val ccRoot = FrameLayout(this)
        // This TV does not blur behind windows, so make the blur ourselves: take a picture of the home screen, shrink it a lot and stretch it back (soft, blurry), then tint it a little.
        runCatching {
            val src = window.decorView
            val w = src.width.coerceAtLeast(1); val h = src.height.coerceAtLeast(1)
            val small = android.graphics.Bitmap.createBitmap(w / 10 + 1, h / 10 + 1, android.graphics.Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(small)
            c.scale(small.width.toFloat() / w, small.height.toFloat() / h)
            src.draw(c)
            boxBlur(small, 5, 3)   // smooth the shrunk picture so stretching it back gives no blocks
            val soft = android.graphics.drawable.BitmapDrawable(resources, small).apply { setFilterBitmap(true) }
            ccRoot.background = android.graphics.drawable.LayerDrawable(arrayOf(soft, android.graphics.drawable.ColorDrawable(0x33101820)))
        }
        ccRoot.setOnClickListener { dlg.dismiss() }
        ccRoot.addView(panel, FrameLayout.LayoutParams(minOf(dp(310), resources.displayMetrics.widthPixels - dp(40)), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply {
            rightMargin = dp(32); topMargin = dp(84)
        })
        dlg.setContentView(ccRoot)
        dlg.show()
        dlg.window?.apply {
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            decorView.systemUiVisibility = window.decorView.systemUiVisibility
        }
        panel.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
            .setDuration(280).setInterpolator(DecelerateInterpolator(2f)).start()
        tileViews["wifi"]?.requestFocus()
    }

    /** Draws the blurred copy of the whole screen so that only the part behind the card shows (the card is a window onto it). */
    private class BackdropDrawable(val bmp: android.graphics.Bitmap, val sw: Int, val sh: Int, val ox: Int, val oy: Int) : android.graphics.drawable.Drawable() {
        private val p = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
        private val dst = android.graphics.Rect(0, 0, sw, sh)
        override fun draw(c: android.graphics.Canvas) { c.save(); c.translate(-ox.toFloat(), -oy.toFloat()); c.drawBitmap(bmp, null, dst, p); c.restore() }
        override fun setAlpha(a: Int) { p.alpha = a }
        override fun setColorFilter(f: android.graphics.ColorFilter?) { p.colorFilter = f }
        @Suppress("DEPRECATION") override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
    }

    // The press-and-hold menu of an app. Built to the same measurements as the reference launcher's menu:
    // card 220 wide, 20 corners, 8/12/8 padding, small grey title (11), rows 34 high (14 text, 12 corners),
    // placed 18 to the right of the tile (or to its left near the screen edge), centred on the tile, fading in over 180 ms.
    private fun showMenu(app: AppEntry) {
        val pkg = app.pkg ?: return
        val flags = runCatching { packageManager.getApplicationInfo(pkg, 0).flags }.getOrDefault(0)
        val pureSystem = (flags and ApplicationInfo.FLAG_SYSTEM) != 0 && (flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0

        // Picture of the screen, blurred, for the glass behind the card (taken before the menu appears).
        val decor = window.decorView
        val sw = decor.width.coerceAtLeast(1); val sh = decor.height.coerceAtLeast(1)
        val blurred = runCatching {
            val small = android.graphics.Bitmap.createBitmap(sw / 10 + 1, sh / 10 + 1, android.graphics.Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(small); c.scale(small.width.toFloat() / sw, small.height.toFloat() / sh); decor.draw(c)
            boxBlur(small, 3, 3); small
        }.getOrNull()
        val tile = decor.findViewWithTag<View>(pkg)

        val dlg = android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar)
        dlg.window?.apply {
            clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        dlg.setCanceledOnTouchOutside(true)
        val animate = prefs.getBoolean("anim_popup", true)
        val root = FrameLayout(this).apply { isClickable = true; setOnClickListener { dlg.dismiss() } }
        val dimView = View(this).apply { setBackgroundColor(0x59000000); alpha = if (animate) 0f else 1f }
        root.addView(dimView, FrameLayout.LayoutParams(-1, -1))

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(12), dp(8), dp(8))
            isClickable = true
            if (android.os.Build.VERSION.SDK_INT >= 21) {
                elevation = dp(24).toFloat()
                outlineProvider = object : android.view.ViewOutlineProvider() {
                    override fun getOutline(v: View, o: android.graphics.Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(20).toFloat()) }
                }
                clipToOutline = true
            }
        }
        // Small grey title: the app name.
        card.addView(TextView(this).apply {
            text = app.label; textSize = 11f; setTextColor(Color.WHITE); alpha = 0.55f; maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setPadding(dp(12), 0, dp(12), dp(8))
        })

        val items = ArrayList<Triple<String, Boolean, () -> Unit>>()   // label, destructive, action
        items.add(Triple("Open", false) { app.component?.let { c -> open(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(c)) } })
        items.add(Triple("Move tile", false) {
            movingPkg = pkg; moveStartedAt = android.os.SystemClock.uptimeMillis()
            LToast.show(this, "Use the arrows to move, press OK to place")
        })
        items.add(Triple("Hide from Home", false) {
            val h = hiddenSet(); h.add(pkg); saveHidden(h)
            val idx = visibleApps.indexOfFirst { it.pkg == pkg }
            val next = visibleApps.getOrNull(idx + 1)?.pkg ?: visibleApps.getOrNull(idx - 1)?.pkg
            populate(keep = true, focusPkg = next)
        })
        if (pureSystem) items.add(Triple("App Info", false) { open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$pkg"))) })
        else items.add(Triple("Uninstall", true) { open(Intent(Intent.ACTION_DELETE, android.net.Uri.parse("package:$pkg"))) })

        val rowViews = ArrayList<TextView>()
        items.forEach { (label, destructive, action) ->
            val textColor = if (destructive) 0xFFFF6B5E.toInt() else Color.WHITE
            val focusText = if (destructive) 0xFFD7372A.toInt() else 0xFF111114.toInt()
            val bg = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(0x00FFFFFF) }
            val row = TextView(this).apply {
                text = label; textSize = 14f; setTextColor(textColor); maxLines = 1
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), 0, dp(12), 0)
                isFocusable = true; isClickable = true; background = bg
                setOnFocusChangeListener { v, has ->
                    // White pill fades in (140 ms) and the row grows a little; reverse when focus leaves (110 ms).
                    android.animation.ValueAnimator.ofFloat(if (has) 0f else 1f, if (has) 1f else 0f).apply {
                        duration = if (has) 140L else 110L
                        addUpdateListener {
                            val f = it.animatedValue as Float
                            bg.setColor(android.animation.ArgbEvaluator().evaluate(f, 0x00FFFFFF, -1) as Int)
                            setTextColor(android.animation.ArgbEvaluator().evaluate(f, textColor, focusText) as Int)
                        }
                        start()
                    }
                    v.animate().cancel()
                    v.animate().scaleX(if (has) 1.04f else 1f).scaleY(if (has) 1.04f else 1f).setDuration(if (has) 140L else 110L).start()
                    if (has) Tick.play(this@MainActivity, 0)
                }
                setOnHoverListener { v, e -> if (e.action == android.view.MotionEvent.ACTION_HOVER_ENTER && !v.hasFocus()) v.requestFocus(); false }
                setOnClickListener { dlg.dismiss(); action() }
            }
            card.addView(row, LinearLayout.LayoutParams(-1, dp(34)).apply { topMargin = dp(2) })
            rowViews.add(row)
        }
        // Up and Down wrap around, Left and Right stay on the row.
        rowViews.forEach { it.id = View.generateViewId() }
        rowViews.forEachIndexed { i, v ->
            v.nextFocusUpId = rowViews[(i + rowViews.size - 1) % rowViews.size].id
            v.nextFocusDownId = rowViews[(i + 1) % rowViews.size].id
            v.nextFocusLeftId = v.id; v.nextFocusRightId = v.id
        }

        // Place the card beside the tile.
        val cw = dp(220)
        card.measure(View.MeasureSpec.makeMeasureSpec(cw, View.MeasureSpec.EXACTLY), 0)
        val ch = card.measuredHeight
        val loc = IntArray(2); tile?.getLocationInWindow(loc)
        val tw = ((tile?.scaleX ?: 1f) * (tile?.width ?: 0)); val th = ((tile?.scaleY ?: 1f) * (tile?.height ?: 0))
        val margin = dp(24)
        var left = (loc[0] + tw + dp(18)).toInt()
        if (left + cw > sw - margin) left = (loc[0] - cw - dp(18))
        left = maxOf(margin, left)
        val centreY = loc[1] + th / 2f
        val top = maxOf(margin, minOf((centreY - ch / 2f).toInt(), sh - ch - margin))
        // Glass: blurred screen behind (only the part under the card), a dark tint on top, and a thin bright edge.
        val layers = ArrayList<android.graphics.drawable.Drawable>()
        if (blurred != null) layers.add(BackdropDrawable(blurred, sw, sh, left, top))
        layers.add(GradientDrawable().apply { setColor(0x8C14141A.toInt()); cornerRadius = dp(20).toFloat() })
        layers.add(GradientDrawable().apply { setColor(Color.TRANSPARENT); cornerRadius = dp(20).toFloat(); setStroke(maxOf(1, dp(1)), 0x33FFFFFF) })
        card.background = android.graphics.drawable.LayerDrawable(layers.toTypedArray())
        root.addView(card, FrameLayout.LayoutParams(cw, -2).apply { leftMargin = left; topMargin = top })
        card.pivotX = if (left > loc[0]) 0f else cw.toFloat()
        card.pivotY = maxOf(0f, minOf(ch.toFloat(), centreY - top))

        dlg.setContentView(root)
        dlg.window?.decorView?.systemUiVisibility = window.decorView.systemUiVisibility  // keep the bottom system bar hidden while the menu is open
        dlg.show()
        val ease = android.view.animation.PathInterpolator(0.2f, 0f, 0f, 1f)
        if (animate) {
            dimView.animate().alpha(1f).setDuration(220).setInterpolator(ease).start()   // the screen dims over 220 ms
            card.alpha = 0f
            card.animate().alpha(1f).setDuration(180).setInterpolator(ease).start()        // the card fades in over 180 ms
        }
        rowViews.firstOrNull()?.requestFocus()
    }

    class Shortcut(val id: String, val label: String, val type: String, val target: String)

    // The extra Control Center buttons: one per line "id TAB label TAB S or A TAB action or package".
    private fun customShortcuts(): List<Shortcut> = (prefs.getString("cc_custom", "") ?: "").split("\n").mapNotNull { line ->
        val p = line.split("\t"); if (p.size >= 4) Shortcut(p[0], p[1], p[2], p[3]) else null
    }

    private fun hasUsageAccess(): Boolean = runCatching {
        val ao = getSystemService(Context.APP_OPS_SERVICE) as android.app.AppOpsManager
        @Suppress("DEPRECATION")
        ao.checkOpNoThrow("android:get_usage_stats", android.os.Process.myUid(), packageName) == android.app.AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    // Recent apps: the apps used lately, newest first. OK on one closes it; "Close all" closes every one in the list.
    private fun showRecents() {
        if (!hasUsageAccess()) {
            com.mb.airplay.TvDialog(this, "Allow usage access", "To list your recent apps, switch on \"Apple TV Home\" in Usage access. It only reads which apps were opened lately.")
                .button("Open Usage access", primary = true) { open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                .button("Cancel").show()
            return
        }
        val now = System.currentTimeMillis()
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager
        val stats = runCatching { usm.queryUsageStats(android.app.usage.UsageStatsManager.INTERVAL_DAILY, now - 12L * 3600_000, now) }.getOrNull().orEmpty()
        val launchable = visibleApps.filter { it.component != null }.associateBy { it.pkg }
        val recent = stats.filter { it.lastTimeUsed > 0 && it.packageName != packageName && launchable.containsKey(it.packageName) && it.lastTimeUsed > (recentClosedAt[it.packageName] ?: 0L) }
            .sortedByDescending { it.lastTimeUsed }.take(12)
        if (recent.isEmpty()) {
            com.mb.airplay.TvDialog(this, "Recent apps", "No recent apps to close.").button("Close").show()
            return
        }
        fun close(pkg: String) {
            runCatching { (getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager).killBackgroundProcesses(pkg) }
            recentClosedAt[pkg] = System.currentTimeMillis()
        }
        // A phone-style screen: the apps as cards side by side. Up swipes the focused card away (closes the app),
        // OK opens it, and "Close all" sweeps every card away.
        val dlg = android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar)
        val root = FrameLayout(this).apply { setBackgroundColor(0xE60B0E13.toInt()) }
        root.addView(TextView(this).apply {
            text = "Recent apps"; setTextColor(0xFFF1F3F7.toInt()); textSize = 22f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = dp(34) })
        val strip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            clipChildren = false; clipToPadding = false
            setPadding(dp(40), dp(30), dp(40), dp(30))
        }
        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false; isFillViewport = true; clipChildren = false; clipToPadding = false
            addView(strip, FrameLayout.LayoutParams(-2, -1))
        }
        root.addView(scroll, FrameLayout.LayoutParams(-1, dp(300), Gravity.CENTER_VERTICAL).apply { bottomMargin = dp(30) })
        val closeAll = TextView(this).apply {
            text = "Clear all"; textSize = 17f; gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(34), dp(11), dp(34), dp(11))
            isFocusable = true; isClickable = true
            fun paint(has: Boolean) {
                background = GradientDrawable().apply { cornerRadius = dp(24).toFloat(); setColor(if (has) 0xFFF2F2F5.toInt() else 0xE5262D38.toInt()) }
                setTextColor(if (has) 0xFF111111.toInt() else 0xFFF1F3F7.toInt())
                animate().scaleX(if (has) 1.06f else 1f).scaleY(if (has) 1.06f else 1f).setDuration(140).start()
            }
            paint(false)
            setOnFocusChangeListener { _, has -> if (has) Tick.play(this@MainActivity, 0); paint(has) }
        }
        root.addView(closeAll, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(70) })
        root.addView(TextView(this).apply {
            text = "\u25C0 \u25B6 browse     OK open     hold OK close     \u25BC clear all"
            setTextColor(0xFF8F98A8.toInt()); textSize = 13f
        }, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(30) })

        val pm = packageManager
        val cards = ArrayList<View>()
        fun finish() { if (dlg.isShowing) dlg.dismiss() }
        fun sweep(card: View, delay: Long = 0, after: () -> Unit = {}) {
            card.animate().translationY(-dp(360).toFloat()).alpha(0f).setStartDelay(delay).setDuration(230).withEndAction(after).start()
        }
        // Closes one card: its app is stopped, the card flies up and focus moves to its neighbour.
        fun closeCard(v: View) {
            Tick.play(this, 1)
            close(v.tag as String)
            val idx = cards.indexOf(v)
            if (idx < 0) return
            cards.remove(v)
            sweep(v) {
                strip.removeView(v)
                if (cards.isEmpty()) finish() else cards[minOf(idx, cards.size - 1)].requestFocus()
            }
            cards.getOrNull(minOf(idx, cards.size - 1))?.requestFocus()
        }
        recent.forEachIndexed { i, st ->
            val pkg = st.packageName
            val entry = launchable[pkg]
            val mins = ((now - st.lastTimeUsed) / 60000).toInt()
            val ago = if (mins < 1) "just now" else if (mins < 60) "$mins min ago" else "${mins / 60} h ago"
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(10), dp(20), dp(10), dp(14))
                isFocusable = true; isClickable = true; isLongClickable = true
                tag = pkg
            }
            val icon = android.widget.ImageView(this).apply {
                setImageDrawable(runCatching { entry?.info?.loadIcon(pm) ?: pm.getApplicationIcon(pkg) }.getOrNull())
                scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            }
            val name = TextView(this).apply {
                text = entry?.label ?: pkg; textSize = 15f; gravity = Gravity.CENTER; maxLines = 2
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setPadding(0, dp(12), 0, 0)
            }
            val sub = TextView(this).apply { text = ago; textSize = 12f; gravity = Gravity.CENTER; setPadding(0, dp(3), 0, 0) }
            card.addView(icon, LinearLayout.LayoutParams(dp(72), dp(72)))
            card.addView(name, LinearLayout.LayoutParams(-1, -2))
            card.addView(sub, LinearLayout.LayoutParams(-1, -2))
            fun paint(has: Boolean) {
                card.background = if (has) GradientDrawable().apply { cornerRadius = dp(24).toFloat(); setColor(0xFFF2F2F5.toInt()) } else glass(dp(24).toFloat(), 0x28)
                name.setTextColor(if (has) 0xFF111111.toInt() else 0xFFF1F3F7.toInt())
                sub.setTextColor(if (has) 0xFF5A606B.toInt() else 0xFFB4BCCA.toInt())
                card.animate().scaleX(if (has) 1.07f else 1f).scaleY(if (has) 1.07f else 1f).setDuration(150).start()
                card.elevation = if (has) dp(10).toFloat() else 0f
            }
            paint(false)
            card.setOnFocusChangeListener { _, has -> if (has) Tick.play(this, 0); paint(has) }
            card.setOnClickListener {
                Tick.play(this, 1); finish()
                entry?.component?.let { open(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(it)) }
            }
            // Holding OK on a card closes that app (like swiping it away on a phone).
            card.setOnLongClickListener { closeCard(it); true }
            card.setOnKeyListener { v, code, ev ->
                if (ev.action == android.view.KeyEvent.ACTION_DOWN && code == android.view.KeyEvent.KEYCODE_DPAD_UP) {
                    closeCard(v); true
                } else if (ev.action == android.view.KeyEvent.ACTION_DOWN && code == android.view.KeyEvent.KEYCODE_DPAD_DOWN) {
                    closeAll.requestFocus(); true
                } else false
            }
            cards.add(card)
            strip.addView(card, LinearLayout.LayoutParams(dp(150), dp(210)).apply { marginStart = if (i == 0) 0 else dp(18) })
        }
        closeAll.setOnClickListener {
            Tick.play(this, 1)
            val all = cards.toList()
            all.forEach { close(it.tag as String) }
            all.forEachIndexed { i, c -> sweep(c, i * 60L) { if (i == all.size - 1) finish() } }
            LToast.show(this, "Cleared " + all.size + " apps")
        }
        closeAll.setOnKeyListener { _, code, ev ->
            if (ev.action == android.view.KeyEvent.ACTION_DOWN && code == android.view.KeyEvent.KEYCODE_DPAD_UP) { cards.firstOrNull()?.requestFocus(); true } else false
        }
        dlg.setContentView(root)
        dlg.window?.setLayout(-1, -1)
        dlg.show()
        cards.firstOrNull()?.requestFocus()
    }

    private fun showHidden() {
        val pkgs = hiddenSet().toList()
        val pm = packageManager
        val labels = pkgs.map { p -> runCatching { pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString() }.getOrDefault(p) }
        val checked = BooleanArray(pkgs.size)
        com.mb.airplay.TvDialog(this, "Hidden apps", "Tick the apps you want to see on the home screen again.")
            .checks(labels, checked)
            .button("Show selected", primary = true) {
                val h = hiddenSet()
                pkgs.indices.filter { checked[it] }.forEach { h.remove(pkgs[it]) }
                saveHidden(h)
                populate(keep = true)
            }
            .button("Close").show()
    }

    private fun tileCard(row: View?): View? = ((row as? FrameLayout)?.getChildAt(0))

    private fun firstTile(): View? = tileCard((rows.getChildAt(1) as? LinearLayout)?.getChildAt(0))

    private fun findTile(pkg: String): View? {
        for (r in 1 until rows.childCount) {
            val dock = rows.getChildAt(r) as? LinearLayout ?: continue
            for (c in 0 until dock.childCount) {
                val card = tileCard(dock.getChildAt(c))
                if (card?.tag == pkg) return card
            }
        }
        return null
    }

    private fun loadApps(): MutableList<AppEntry> {
        val pm = packageManager
        val hidden = hiddenSet()
        val seen = HashSet<String>()
        val out = ArrayList<AppEntry>()
        fun collect(category: String) {
            val i = Intent(Intent.ACTION_MAIN).addCategory(category)
            for (ri in pm.queryIntentActivities(i, 0)) {
                val pkg = ri.activityInfo.packageName
                // Operator watchdog and the box's 'Advanced options' screen are not apps to show on the home screen.
                // Android's own Settings tile is not repeated: Settings > System > All system settings opens it.
                if (pkg == packageName || pkg in hidden || pkg.startsWith("com.irdeto") || pkg == "com.droidlogic.tv.settings" || pkg == "com.android.tv.settings" || pkg == "com.android.settings" || !seen.add(pkg)) continue
                out.add(AppEntry(ri.loadLabel(pm).toString(), ComponentName(pkg, ri.activityInfo.name), ri))
            }
        }
        if (android.os.Build.VERSION.SDK_INT >= 21) collect(Intent.CATEGORY_LEANBACK_LAUNCHER)
        collect(Intent.CATEGORY_LAUNCHER)
        // Pre-installed system apps that have a screen but no launcher icon (TV channel setup, keyboard, voice search…).
        // Never factory/test menus, setup wizards, system dialogs or Google's internal screens.
        val skip = listOf("factory", "setupwizard", "tvsetup", "provision", "vpndialogs", "iperf", "com.google.android.gms", "com.android.systemui", "cts", "com.irdeto", "com.droidlogic.tv.settings",
            // These two are rows in Settings > System (All system settings, Accessibility), so no second tile on the home screen.
            "com.android.tv.settings", "com.android.settings", "com.google.android.marvin.talkback")
        fun score(n: String) = when {
            n.contains("Main") -> 0
            n.contains("Settings") && !n.contains("SpellChecker") && !n.contains("Dictionary") -> 1
            n.contains("Wizard") || n.contains("Dialog") -> 9
            else -> 2
        }
        // Extras must not repeat an app that is already shown (several "Settings" tiles) and must have a real name.
        val usedLabels = out.map { it.label.trim().lowercase() }.toHashSet()
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN), 0)
            .filter { ri ->
                val ai = ri.activityInfo
                val pkg = ai.packageName
                (ai.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 && ai.exported && ai.enabled &&
                    ai.applicationInfo.enabled && ai.permission == null && pkg != packageName && pkg !in hidden && pkg !in seen &&
                    skip.none { pkg.contains(it) } && !ai.name.contains("Dialog")
            }
            .groupBy { it.activityInfo.packageName }
            .forEach { (pkg, list) ->
                val ri = list.minWithOrNull(compareBy({ score(it.activityInfo.name) }, { it.activityInfo.name.length })) ?: return@forEach
                // Only real app screens (Main / Settings). Pairing, permission and 'advanced options' pop-ups are not apps.
                if (score(ri.activityInfo.name) > 1) return@forEach
                val label = ri.loadLabel(pm).toString().trim()
                // Skip nameless or raw-package-name entries (e.g. "com.droidlogic.promptuse") and labels already in the grid.
                // "Accessibility" is a row in Settings > System, so it is not a second tile here.
                if (label.equals("accessibility", true) || label.isEmpty() || label.startsWith("com.") || label.startsWith("org.") || !usedLabels.add(label.lowercase())) return@forEach
                if (seen.add(pkg)) out.add(AppEntry(label, ComponentName(pkg, ri.activityInfo.name), ri))
            }
        val saved = savedOrder()
        val favs = listOf("youtube", "netflix")
        val favPkgs = (prefs.getString("favs", "") ?: "").split("|").filter { it.isNotEmpty() }
        out.sortWith(compareBy(
            { e -> favPkgs.indexOf(e.pkg).let { if (it < 0) Int.MAX_VALUE else it } },
            { e -> saved.indexOf(e.pkg).let { if (it < 0) Int.MAX_VALUE else it } },
            { e -> favs.indexOfFirst { e.label.lowercase().contains(it) }.let { if (it < 0) 99 else it } },
            { it.label.lowercase() }
        ))
        // Lets Settings > Favorite apps list every app the launcher shows.
        prefs.edit().putString("applist", out.joinToString("\n") { "${it.pkg}\t${it.label}" }).apply()
        return out
    }

    private fun populate(keep: Boolean = false, focusPkg: String? = null) {
        rows.removeAllViews()
        visibleApps = loadApps()
        val display = ArrayList<AppEntry>(visibleApps)
        display.add(AppEntry("Settings", null, null, 1))
        val hiddenCount = hiddenSet().size
        if (hiddenCount > 0) display.add(AppEntry("Hidden apps ($hiddenCount)", null, null, 2))
        val width = resources.displayMetrics.widthPixels
        val gap = dp(18)
        val tileW = (width - dp(64) - dp(40) - gap * (perRow - 1)) / perRow
        // Reference icons are near-square, not a 16:9 banner - every app, streaming services
        // included, uses the same uniform wide (about 3:2) tile (confirmed against an actual reference
        // home screen recording). The old 9:16 ratio was what made the grid look inconsistent.
        val tileH = tileW * 64 / 100
        rows.addView(View(this), LinearLayout.LayoutParams(-1, spacerH))
        display.chunked(perRow).forEachIndexed { rowIndex, chunk ->
            val dock = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                clipChildren = false
                clipToPadding = false
                if (rowIndex == 0) setPadding(dp(20), dp(24), dp(20), dp(24)) else setPadding(dp(20), dp(14), dp(20), dp(14))
                if (rowIndex == 0) { background = glass(dp(32).toFloat(), 0x28); dockFrame = this }
            }
            chunk.forEachIndexed { i, app ->
                val tv = tile(app, tileW, tileH, rowIndex)
                dock.addView(tv, LinearLayout.LayoutParams(tileW, tileH).apply { if (i < chunk.size - 1) marginEnd = gap })
                // Holding Left or Right must stop at the end of the row. Without this the focus search jumps from the last
                // tile up to the top bar (or into another row); Up and Down still move between rows and the top bar.
                val focusable = (tv as? ViewGroup)?.getChildAt(0)
                if (focusable != null) {
                    if (focusable.id == View.NO_ID) focusable.id = View.generateViewId()
                    if (i == 0) focusable.nextFocusLeftId = focusable.id
                    if (i == chunk.size - 1) focusable.nextFocusRightId = focusable.id
                }
            }
            rows.addView(dock, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = if (rowIndex == 0) dp(18) else dp(46) })
        }
        val rowCount = (display.size + perRow - 1) / perRow
        val rowH = tileH + dp(28) + dp(46)
        val gridH = rowCount * rowH + dp(40)
        gridTop = maxOf(dp(150),(resources.displayMetrics.heightPixels - gridH) / 2)
        if (!keep) {
            gridMode = false
            scroll.scrollTo(0, 0)
            setShade(false, false)
            bigBox.alpha = 1f
        }
        val target = focusPkg?.let { findTile(it) } ?: firstTile()
        target?.post { target.requestFocus() }
    }

    // The reference design app icons are flat, solid-color rounded squares with one simple white glyph and no
    // text baked into the icon itself (the name only appears below the icon, and only on focus).
    // A fixed, curated palette - not a random RGB hash - so the colors stay as clean as Apple's own.
    private val iconPalette = intArrayOf(
        0xFFFF3B30.toInt(), 0xFFFF2D55.toInt(), 0xFFFF9500.toInt(), 0xFFFFCC00.toInt(),
        0xFF34C759.toInt(), 0xFF00C7BE.toInt(), 0xFF32ADE6.toInt(), 0xFF007AFF.toInt(),
        0xFF5856D6.toInt(), 0xFFAF52DE.toInt()
    )
    // The Android TV YouTube icon ships with a white tile; the reference design uses a dark tile with the familiar red play mark.
    // Draws the YouTube logo like the reference design shows it: the red play icon with the white "YouTube" word beside it.
    // The whole lockup is scaled to the given width and centred in the box (left, top, width, height).
    private fun drawYouTubeLockup(c: android.graphics.Canvas, left: Float, top: Float, width: Float, height: Float) {
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        p.textSize = 100f
        val wordPerUnit = p.measureText("YouTube") / 100f           // width of the word per 1 unit of text size
        // icon height ih: icon is 1.42 ih wide, gap 0.28 ih, word 0.95 ih tall text
        val ih = width / (1.42f + 0.28f + 0.95f * wordPerUnit)
        val total = ih * (1.42f + 0.28f + 0.95f * wordPerUnit)
        val x0 = left + (width - total) / 2f
        val y0 = top + (height - ih) / 2f
        p.color = 0xFFFF0033.toInt()
        c.drawRoundRect(android.graphics.RectF(x0, y0, x0 + ih * 1.42f, y0 + ih), ih * 0.28f, ih * 0.28f, p)
        p.color = Color.WHITE
        val px = x0 + ih * 0.71f; val py = y0 + ih / 2f
        val play = android.graphics.Path().apply {
            moveTo(px - ih * 0.16f, py - ih * 0.25f); lineTo(px - ih * 0.16f, py + ih * 0.25f); lineTo(px + ih * 0.28f, py); close()
        }
        c.drawPath(play, p)
        p.textSize = ih * 0.95f
        c.drawText("YouTube", x0 + ih * 1.70f, y0 + ih / 2f + p.textSize * 0.34f, p)
    }
    // Dock tile: the logo lockup on a dark card, as wide as the tile.
    private val youtubeArtwork: android.graphics.Bitmap by lazy {
        android.graphics.Bitmap.createBitmap(600, 384, android.graphics.Bitmap.Config.ARGB_8888).also { b ->
            val c = android.graphics.Canvas(b)
            c.drawColor(0xFF111111.toInt())
            drawYouTubeLockup(c, 60f, 0f, 480f, 384f)
        }
    }
    // Top Shelf: the same lockup on a see-through background, shown large above the dock.
    private val youtubeShelfArt: android.graphics.Bitmap by lazy {
        android.graphics.Bitmap.createBitmap(1000, 260, android.graphics.Bitmap.Config.ARGB_8888).also { b ->
            drawYouTubeLockup(android.graphics.Canvas(b), 0f, 0f, 1000f, 260f)
        }
    }
    // The reference Settings gear: silver toothed ring, round opening, three spokes and a hub. Drawn at any size.
    private fun drawSettingsGear(c: android.graphics.Canvas, cx: Float, cy: Float, r: Float) {
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        p.shader = android.graphics.LinearGradient(cx, cy - r, cx, cy + r, 0xFFF2F2F5.toInt(), 0xFF8E8E96.toInt(), android.graphics.Shader.TileMode.CLAMP)
        val gear = android.graphics.Path().apply { fillType = android.graphics.Path.FillType.EVEN_ODD }
        val teeth = 14
        val pitch = Math.PI * 2 / teeth
        for (i in 0 until teeth) {
            val a = pitch * i
            val pts = arrayOf(doubleArrayOf(a - 0.30 * pitch, 0.86), doubleArrayOf(a - 0.20 * pitch, 1.0), doubleArrayOf(a + 0.20 * pitch, 1.0), doubleArrayOf(a + 0.30 * pitch, 0.86))
            for ((j, q) in pts.withIndex()) {
                val x = (cx + Math.cos(q[0]) * r * q[1]).toFloat(); val y = (cy + Math.sin(q[0]) * r * q[1]).toFloat()
                if (i == 0 && j == 0) gear.moveTo(x, y) else gear.lineTo(x, y)
            }
        }
        gear.close()
        gear.addCircle(cx, cy, r * 0.62f, android.graphics.Path.Direction.CW)
        c.drawPath(gear, p)
        p.style = android.graphics.Paint.Style.STROKE; p.strokeWidth = r * 0.13f
        for (deg in intArrayOf(90, 210, 330)) {
            val ang = Math.toRadians(deg.toDouble())
            c.drawLine(cx, cy, (cx + Math.cos(ang) * r * 0.62f).toFloat(), (cy + Math.sin(ang) * r * 0.62f).toFloat(), p)
        }
        p.style = android.graphics.Paint.Style.FILL
        c.drawCircle(cx, cy, r * 0.17f, p)
    }
    // Dock tile: the gear on a dark card.
    private val settingsGearTile: android.graphics.Bitmap by lazy {
        android.graphics.Bitmap.createBitmap(600, 384, android.graphics.Bitmap.Config.ARGB_8888).also { b ->
            val c = android.graphics.Canvas(b)
            val bg = android.graphics.Paint().apply { shader = android.graphics.LinearGradient(0f, 0f, 0f, 384f, 0xFF3B3C41.toInt(), 0xFF1B1C1F.toInt(), android.graphics.Shader.TileMode.CLAMP) }
            c.drawRect(0f, 0f, 600f, 384f, bg)
            drawSettingsGear(c, 300f, 192f, 128f)
        }
    }
    // Top Shelf: just the big gear, no plate behind it.
    private val settingsGearShelf: android.graphics.Bitmap by lazy {
        android.graphics.Bitmap.createBitmap(420, 420, android.graphics.Bitmap.Config.ARGB_8888).also { b -> drawSettingsGear(android.graphics.Canvas(b), 210f, 210f, 200f) }
    }
    // Only the launcher own Settings tile gets the reference gear; the Android system Settings keeps its Android icon.
    private fun isSettingsApp(app: AppEntry) = app.kind == 1

    // Play Store is shown with an App Store style icon: a blue tile with a white "A".
    // The A is drawn on its own layer (flat feet, a crossbar cut free from the legs) and lifted with one soft shadow.
    // It is drawn large and scaled down, so the edges stay smooth. w/h decide the shape of the tile.
    private fun drawAppStoreIcon(w: Int, h: Int): android.graphics.Bitmap {
        val bitmap = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        // Cyan at the top fading into a deeper blue at the bottom, like the real App Store tile.
        paint.shader = android.graphics.LinearGradient(0f, 0f, 0f, h.toFloat(), 0xFF1CCAFF.toInt(), 0xFF1469F0.toInt(), android.graphics.Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)

        val u = h / 100f
        val cx = w / 2f
        val apexY = 20f * u
        val footY = 80f * u
        val dx = 25f * u
        val sw = 10f * u
        val layer = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val lc = android.graphics.Canvas(layer)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; style = android.graphics.Paint.Style.STROKE
            strokeCap = android.graphics.Paint.Cap.ROUND; strokeJoin = android.graphics.Paint.Join.ROUND
        }
        // Two legs with flat feet: round strokes, cut off at the feet line.
        lc.save()
        lc.clipRect(0f, 0f, w.toFloat(), footY)
        p.strokeWidth = sw
        lc.drawLine(cx, apexY, cx - dx * 1.12f, footY + sw * 0.6f, p)
        lc.drawLine(cx, apexY, cx + dx * 1.12f, footY + sw * 0.6f, p)
        lc.restore()
        // Cut a clean gap around the crossbar, then draw the crossbar on top.
        val barY = 63f * u
        val t = (barY - apexY) / (footY - apexY)
        val half = dx * t + 1.5f * u
        p.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
        p.strokeWidth = sw + 3.6f * u
        lc.drawLine(cx - half, barY, cx + half, barY, p)
        p.xfermode = null
        p.strokeWidth = sw * 0.86f
        lc.drawLine(cx - half + sw * 0.3f, barY, cx + half - sw * 0.3f, barY, p)
        // One soft shadow under the whole glyph, then the glyph itself.
        val blur = android.graphics.Paint().apply { maskFilter = android.graphics.BlurMaskFilter(3.2f * u, android.graphics.BlurMaskFilter.Blur.NORMAL) }
        val off = IntArray(2)
        val shadow = layer.extractAlpha(blur, off)
        paint.shader = null
        paint.color = 0x60002D96
        canvas.drawBitmap(shadow, off[0].toFloat(), off[1] + 1.4f * u, paint)
        canvas.drawBitmap(layer, 0f, 0f, null)
        return bitmap
    }
    private val appStoreArtwork: android.graphics.Bitmap by lazy { drawAppStoreIcon(384, 384) }
    private val appStoreWide: android.graphics.Bitmap by lazy { drawAppStoreIcon(600, 384) }
    // The reference design shows the icon artwork edge to edge. Android launcher icons usually carry a transparent
    // margin, so shrinking them into a tile leaves a visible frame. This draws the icon large,
    // finds the box that holds its real pixels and, when that box is a solid square-ish tile
    // (YouTube, Prime, Files...), returns just that crop. Glyph-style icons (gear, Play Store,
    // robot) have see-through corners inside their box, so they return null and get a plate instead.
    // Plain bitmap of an icon, used on the Top Shelf when the icon has no full-bleed artwork.
    private fun shelfFallback(d0: android.graphics.drawable.Drawable?): android.graphics.Bitmap? {
        if (d0 == null) return null
        // Draw from a private copy: changing the bounds of the original would also change (and crop) the dock tile that shows it.
        val d = d0.constantState?.newDrawable()?.mutate() ?: d0
        return runCatching {
            val bmp = android.graphics.Bitmap.createBitmap(192, 192, android.graphics.Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bmp)
            val fg = if (android.os.Build.VERSION.SDK_INT >= 26 && d is android.graphics.drawable.AdaptiveIconDrawable) d.foreground else null
            if (fg != null) {
                // The visible part of an adaptive icon is the middle 72 of its 108 units; draw only the glyph layer, no coloured plate.
                fg.setBounds(-48, -48, 240, 240)
                fg.draw(c)
            } else {
                d.setBounds(0, 0, 192, 192)
                d.draw(c)
            }
            bmp
        }.getOrNull()
    }

    private fun iconArt(d: android.graphics.drawable.Drawable): android.graphics.Bitmap? {
        return try {
            val s = 192
            val bmp = android.graphics.Bitmap.createBitmap(s, s, android.graphics.Bitmap.Config.ARGB_8888)
            d.setBounds(0, 0, s, s)
            d.draw(android.graphics.Canvas(bmp))
            // Bulk-read pixels once; one JNI call is much cheaper than getPixel for every icon pixel.
            val pixels = IntArray(s * s)
            bmp.getPixels(pixels, 0, s, 0, 0, s, s)
            var x0 = s; var y0 = s; var x1 = -1; var y1 = -1
            for (y in 0 until s) for (x in 0 until s) {
                if ((pixels[y * s + x] ushr 24) > 200) {
                    if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y
                }
            }
            val bw = x1 - x0 + 1; val bh = y1 - y0 + 1
            if (bw < s * 0.5 || bh < s * 0.5) { bmp.recycle(); return null }
            val ix = (bw * 0.14f).toInt(); val iy = (bh * 0.14f).toInt()
            val solid = listOf(
                pixels[(y0 + iy) * s + x0 + ix], pixels[(y0 + iy) * s + x1 - ix],
                pixels[(y1 - iy) * s + x0 + ix], pixels[(y1 - iy) * s + x1 - ix]
            ).all { (it ushr 24) > 230 }
            if (!solid) { bmp.recycle(); return null }
            android.graphics.Bitmap.createBitmap(bmp, x0, y0, bw, bh).also { bmp.recycle() }
        } catch (e: Exception) { null }
    }

    // Colour of the artwork at its left edge, used to fill the sides of a wide tile.
    private fun edgeColor(b: android.graphics.Bitmap): Int {
        val c = b.getPixel(2.coerceAtMost(b.width - 1), b.height / 2)
        return (0xFF shl 24) or (c and 0xFFFFFF)
    }

    private fun paletteColor(key: String): Int {
        var h = 0
        for (c in key) h = h * 31 + c.code
        return iconPalette[(h and 0x7fffffff) % iconPalette.size]
    }

    private fun tile(app: AppEntry, w: Int, h: Int, rowIndex: Int): View {
        val radius = dp(18).toFloat()
        val pm = packageManager
        // Checked against an actual reference recording: every app - streaming services included -
        // uses the SAME uniform squarish icon tile with its own real app icon, never a big 16:9
        // banner. The oversized banner crop was never correct here and is why the grid looked
        // inconsistent; a reference "Top Shelf" preview is one shared strip, not per-icon artwork.
        val icon = app.info?.loadIcon(pm)
        // Override YouTube's white Android adaptive-icon plate; keep other apps' own artwork intact.
        val isYouTube = app.pkg == "com.google.android.youtube.tv"
        // Settings > Appearance > App icon style: glossy (reference launcher look: the real app icon on a glossy tile) or flat (old look).
        val gloss = prefs.getBoolean("icon_gloss", true)
        val ytArt = isYouTube && !gloss
        val art = when {
            isSettingsApp(app) -> settingsGearTile
            ytArt -> youtubeArtwork
            app.pkg == "com.android.vending" -> appStoreArtwork
            icon != null -> iconArt(icon)
            else -> null
        }
        val card = RoundFrame(this, radius).apply {
            background = GradientDrawable().apply {
                cornerRadius = radius
                setColor(if (art != null) edgeColor(art) else 0xFF2C2C2E.toInt())
            }
            isFocusable = true
            isClickable = true
            tag = app.pkg
            hoverFocus(this)
            // Gloss: a soft white shine on the top half, a little shade at the bottom and a thin bright edge.
            foreground = if (gloss) android.graphics.drawable.LayerDrawable(arrayOf(
                GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0x40FFFFFF, 0x10FFFFFF, 0x00000000, 0x2E000000)).apply { cornerRadius = radius },
                GradientDrawable().apply { cornerRadius = radius; setColor(Color.TRANSPARENT); setStroke(dp(1), 0x55FFFFFF) }
            )) else ColorDrawable(Color.TRANSPARENT)
        }
        if (art != null) {
            // The reference design dock icons are wide cards. Android icons are square, so the square art is shown
            // at full tile height in the middle and the card is filled with the art own edge colour,
            // which makes it read as one wide icon.
            val img = ImageView(this).apply {
                // The App Store icon is drawn in the exact shape of the tile, so it fills it with no side bands.
                val isAppStore = app.pkg == "com.android.vending"
                scaleType = if (isAppStore || ytArt || isSettingsApp(app)) ImageView.ScaleType.FIT_XY else ImageView.ScaleType.FIT_CENTER
                setImageBitmap(if (isAppStore) appStoreWide else art)
                alpha = if (LauncherAppearance.isDark(this@MainActivity)) 0.88f else 1f
            }
            card.addView(img, FrameLayout.LayoutParams(-1, -1))
        } else {
            val img = ImageView(this).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                if (icon != null) setImageDrawable(icon) else setImageResource(android.R.drawable.ic_menu_preferences)
                alpha = if (LauncherAppearance.isDark(this@MainActivity)) 0.88f else 1f
            }
            val glyph: View = if (app.kind == 1) StatusIcon(this, StatusIcon.GEAR) else img
            card.addView(glyph, FrameLayout.LayoutParams(h * 56 / 100, h * 56 / 100, Gravity.CENTER))
        }
        val label = TextView(this).apply {
            text = app.label; setTextColor(Color.WHITE); textSize = 14f; gravity = Gravity.START; maxLines = 1
            // Like reference design: small plain text just under the tile; a soft shadow keeps it readable on bright wallpapers.
            setShadowLayer(dp(5).toFloat(), 0f, dp(1).toFloat(), 0xE6000000.toInt())
            setPadding(dp(6), 0, dp(6), 0)
            ellipsize = android.text.TextUtils.TruncateAt.END
            alpha = 0f
            // The focused tile is lifted (elevation), which would draw it over its own name; keep the name above it.
            if (android.os.Build.VERSION.SDK_INT >= 21) elevation = dp(24).toFloat()
            translationY = (h + dp(10)).toFloat()
        }
        val wrapper = FrameLayout(this).apply {
            clipChildren = false
            addView(card, FrameLayout.LayoutParams(-1, -1))
                        // Below the tile, as wide as the name needs (up to a limit), so it never covers the icon.
            label.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
            addView(label, FrameLayout.LayoutParams(minOf(label.measuredWidth, dp(300)), -2, Gravity.START or Gravity.TOP).apply { marginStart = -(w * 0.04f).toInt() })
        }
        // One permanent GPU layer per tile: scaling it is then just drawing a texture. (The old withLayer() built and
        // threw away a layer on every focus move, which caused the stutter in the first frames of a row change.)
        card.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        card.setOnFocusChangeListener { v, has ->
            // Icons that are not full-bleed have no cropped art; show the plain icon on the shelf instead of nothing.
            if (has) { Tick.play(this, 0); setGridMode(rowIndex >= 1, wrapper); showShelf(if (isSettingsApp(app)) settingsGearShelf else (art ?: shelfFallback(icon)), app.label, rowIndex, isYouTube, plain = art == null || isSettingsApp(app)) }
            label.animate().alpha(if (has && rowIndex >= 1) 1f else 0f).setDuration(150).start()
            val s = if (has) 1.12f else 1f
            v.animate().cancel()
            // A eased hardware-layer scale feels like the Apple TV focus lift without drawing a white icon border.
            v.animate().scaleX(s).scaleY(s).translationY(if (has) -dp(3).toFloat() else 0f)
                .setInterpolator(DecelerateInterpolator(1.7f))
                .setDuration(if (has) 120 else 100)
                .start()
            // Depth and scale show focus cleanly; a white stroke made white-background icons look framed.
            if (android.os.Build.VERSION.SDK_INT >= 21) v.elevation = if (has) dp(10).toFloat() else 0f
        }
        card.setOnClickListener { v ->
            Tick.play(this, 1)
            when (app.kind) {
                2 -> showHidden()
                else -> {
                    val opts = ActivityOptions.makeScaleUpAnimation(v, 0, 0, v.width, v.height).toBundle()
                    open(
                        if (app.kind == 1) Intent(this@MainActivity, SettingsActivity::class.java)
                        else Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(app.component),
                        opts
                    )
                }
            }
        }
        if (app.kind == 0) {
            var touching = false
            var dragging = false
            var moved = false
            var startX = 0f
            var startY = 0f
            card.setOnLongClickListener {
                if (touching) {
                    dragging = true
                    moved = false
                    card.parent?.requestDisallowInterceptTouchEvent(true)
                    raise(wrapper, dp(12).toFloat())
                    (wrapper.parent as? View)?.let { raise(it, dp(12).toFloat()) }
                    LToast.show(this, "Drag to move, release to place")
                } else {
                    // Holding OK on a remote opens the options (Move, Hide, Uninstall); Move is the first one.
                    showMenu(app)
                }
                true
            }
            card.setOnTouchListener { touched, ev ->
                when (ev.actionMasked) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        if (ev.buttonState and android.view.MotionEvent.BUTTON_SECONDARY != 0) { showMenu(app); true }  // right click
                        else { touching = true; startX = ev.rawX; startY = ev.rawY; false }
                    }
                    android.view.MotionEvent.ACTION_MOVE -> if (dragging) {
                        wrapper.translationX = ev.rawX - startX
                        wrapper.translationY = ev.rawY - startY
                        if (Math.abs(ev.rawX - startX) > dp(14) || Math.abs(ev.rawY - startY) > dp(14)) moved = true
                        true
                    } else false
                    android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                        touching = false
                        if (dragging) {
                            dragging = false
                            wrapper.translationX = 0f
                            wrapper.translationY = 0f
                            raise(wrapper, 0f)
                            (wrapper.parent as? View)?.let { raise(it, 0f) }
                            if (moved) dropOn(app.pkg, ev.rawX, ev.rawY) else showMenu(app)
                            true
                        } else if (ev.actionMasked == android.view.MotionEvent.ACTION_UP) touched.performClick() else false
                    }
                    else -> false
                }
            }
        }
        return wrapper
    }

    // Lifts a view above its neighbours while it is dragged. Elevation only exists on Android 5.0+; older Android skips it.
    private fun raise(v: View, z: Float) {
        if (android.os.Build.VERSION.SDK_INT >= 21) v.translationZ = z
    }

    private fun hasInputs(): Boolean {
        // A TV with its own input menu, or any TV input registered with Android (HDMI, AV, antenna...).
        if (packageManager.resolveActivity(Intent("com.toptech.tv.action.INPUT_ACTIVITY"), 0) != null) return true
        if (android.os.Build.VERSION.SDK_INT < 21) return false  // TV inputs need Android 5.0+
        return runCatching {
            (getSystemService(Context.TV_INPUT_SERVICE) as android.media.tv.TvInputManager).tvInputList.isNotEmpty()
        }.getOrDefault(false)
    }

    // TV source picker (HDMI, AV, VGA, antenna). Uses the TV maker's own picker when the firmware has one.
    // Dropdown under the Input button: pick HDMI 1-3, AV, VGA or antenna and it plays full screen.
    private fun openInputs() {
        // The TV's own input menu switches sources exactly like the stock launcher did.
        val tvMenu = Intent("com.toptech.tv.action.INPUT_ACTIVITY")
        if (packageManager.resolveActivity(tvMenu, 0) != null) { open(tvMenu); return }
        if (android.os.Build.VERSION.SDK_INT < 21) { LToast.show(this, "This TV has no inputs"); return }
        val tim = getSystemService(Context.TV_INPUT_SERVICE) as android.media.tv.TvInputManager
        val inputs = runCatching { tim.tvInputList }.getOrDefault(emptyList()).mapNotNull { info ->
            val l = runCatching { info.loadLabel(this)?.toString() }.getOrNull()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Triple(info.id, l, info.type)
        }
        // Passthrough inputs (HDMI, AV, VGA) first, then antenna / digital TV tuners.
        val sorted = inputs.sortedWith(compareBy({ if (it.third == android.media.tv.TvInputInfo.TYPE_TUNER) 1 else 0 }, { it.second.lowercase() }))
        val labels = ArrayList(sorted.map { it.second })
        val vendor: Intent? = null
        if (labels.isEmpty()) { LToast.show(this, "This TV has no inputs"); return }
        val popup = android.widget.ListPopupWindow(this)
        popup.anchorView = inputGroup
        popup.width = dp(160)
        popup.isModal = true
        popup.setBackgroundDrawable(GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(0xF0202024.toInt()); setStroke(1, 0x66FFFFFF) })
        popup.setAdapter(object : android.widget.ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, labels) {
            override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup): View {
                val name = labels[position]
                val u = name.uppercase()
                val kind = when { u.contains("HDMI") -> StatusIcon.HDMI; u.startsWith("AV") -> StatusIcon.AV; u.contains("VGA") -> StatusIcon.VGA; else -> StatusIcon.ANTENNA }
                return LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(14), dp(5), dp(14), dp(5))
                    addView(StatusIcon(context, kind), LinearLayout.LayoutParams(dp(22), dp(22)))
                    addView(TextView(context).apply { text = name; setTextColor(Color.WHITE); textSize = 14f; maxLines = 1; setPadding(dp(10), 0, 0, 0) })
                }
            }
        })
        popup.setOnItemClickListener { _, _, pos, _ ->
            popup.dismiss()
            if (pos < sorted.size) runCatching { startActivity(Intent(this, InputActivity::class.java).putExtra("inputId", sorted[pos].first).putExtra("label", sorted[pos].second)) }
                .onFailure { android.util.Log.e("TVH", "input open failed", it) }
            else vendor?.let { open(it) }
        }
        popup.show()
        popup.listView?.requestFocus()
    }

    // Identify this firmware family without changing the Wi-Fi action on other Android TV models.
    private fun isHp4105Device(): Boolean =
        android.os.Build.DEVICE.equals("HP40A", ignoreCase = true) ||
            android.os.Build.PRODUCT.contains("HP4105", ignoreCase = true)

    // Prefer this TV's native network sidebar so users can see and select nearby access points.
    private fun openWifiChooser() {
        val wifiPanel = Intent("android.settings.panel.action.WIFI")
        val wifiSettings = Intent(Settings.ACTION_WIFI_SETTINGS)
        val target = when {
            wifiPanel.resolveActivity(packageManager) != null -> wifiPanel
            wifiSettings.resolveActivity(packageManager) != null -> wifiSettings
            else -> Intent(this, SettingsActivity::class.java).putExtra("page", "wifi")
        }
        open(target)
    }

    private fun open(i: Intent, opts: Bundle? = null) {
        if (i.component?.className?.endsWith("SettingsActivity") != true) {
            // Keep the requested settings destination; this TV's task-reset flag can reopen an older Settings page.
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(i, opts) }.onFailure { android.util.Log.e("TVH", "open failed", it) }
    }
}


// A compact custom toggle keeps the full track and thumb visible inside the TV popup row.
@SuppressLint("ViewConstructor")
private class WifiToggleVisual(context: Context, initiallyEnabled: Boolean) : View(context) {
    private val density = resources.displayMetrics.density
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)

    // Keep this visual state synchronized with the real Wi-Fi radio state requested by the popup.
    var isWifiEnabled = initiallyEnabled
        set(value) {
            field = value
            invalidate()
        }

    // Darken the track when the parent row receives the pale D-pad focus highlight.
    var isHighlighted = false
        set(value) {
            field = value
            invalidate()
        }

    // Measure to a stable compact size instead of inheriting platform switch insets.
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val requestedWidth = (48f * density).toInt()
        val requestedHeight = (28f * density).toInt()
        setMeasuredDimension(
            resolveSize(requestedWidth, widthMeasureSpec),
            resolveSize(requestedHeight, heightMeasureSpec)
        )
    }

    // Draw the pill and thumb wholly inside their measured bounds to avoid clipping at the row edge.
    override fun onDraw(canvas: android.graphics.Canvas) {
        super.onDraw(canvas)
        val inset = 2f * density
        val track = android.graphics.RectF(inset, inset, width - inset, height - inset)
        val trackRadius = track.height() / 2f
        paint.style = android.graphics.Paint.Style.FILL
        paint.color = when {
            isHighlighted -> if (isWifiEnabled) 0xFF74777F.toInt() else 0xFF5E6168.toInt()
            isWifiEnabled -> 0xFFBEC3CB.toInt()
            else -> 0xFF5B5E65.toInt()
        }
        canvas.drawRoundRect(track, trackRadius, trackRadius, paint)

        val thumbRadius = trackRadius - 3f * density
        val thumbX = if (isWifiEnabled) track.right - trackRadius else track.left + trackRadius
        paint.color = when {
            isHighlighted -> Color.WHITE
            isWifiEnabled -> 0xFF34363C.toInt()
            else -> 0xFFF0F1F4.toInt()
        }
        canvas.drawCircle(thumbX, height / 2f, thumbRadius, paint)
    }
}

// Small drawn icons for the Control Center (the TV font has no power symbol, so it is drawn here).
@SuppressLint("ViewConstructor") // Instantiated directly by the programmatic launcher UI.
class GlyphView(c: android.content.Context, private val kind: Int) : android.view.View(c) {
    // Dark mode tones drawn launcher symbols down slightly without reducing their size.
    var ink: Int = if (LauncherAppearance.isDark(c)) 0xD9FFFFFF.toInt() else android.graphics.Color.WHITE
    private val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
        strokeCap = android.graphics.Paint.Cap.ROUND
    }
    private val rect = android.graphics.RectF()
    private val pathReusable = android.graphics.Path()
    override fun onDraw(cv: android.graphics.Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w / 2; val cy = h / 2; val r = minOf(w, h) * 0.36f
        p.color = ink; p.strokeWidth = minOf(w, h) * 0.09f
        val R = rect
        p.strokeJoin = android.graphics.Paint.Join.ROUND
        val s = r * 1.25f
        if (kind == POWER) {
            R.set(cx - r, cy - r, cx + r, cy + r)
            cv.drawArc(R, -60f, 300f, false, p)
            cv.drawLine(cx, cy - r * 1.05f, cx, cy - r * 0.05f, p)
        } else if (kind == HOME) {
            val path = pathReusable
            path.reset()
            path.moveTo(cx - s, cy); path.lineTo(cx, cy - s * 0.85f); path.lineTo(cx + s, cy)
            cv.drawPath(path, p)
            R.set(cx - s * 0.72f, cy - s * 0.05f, cx + s * 0.72f, cy + s * 0.85f)
            cv.drawRoundRect(R, s * 0.12f, s * 0.12f, p)
            cv.drawLine(cx, cy + s * 0.85f, cx, cy + s * 0.3f, p)
        } else if (kind == GRID) {
            val g = s * 0.8f
            for (i in 0..1) for (j in 0..1) {
                val x0 = cx + (if (i == 0) -g else s * 0.08f); val y0 = cy + (if (j == 0) -g else s * 0.08f)
                R.set(x0, y0, x0 + g * 0.92f, y0 + g * 0.92f)
                cv.drawRoundRect(R, s * 0.14f, s * 0.14f, p)
            }
        } else if (kind == STAR) {
            val path = pathReusable
            path.reset()
            for (i in 0 until 10) {
                val rad = if (i % 2 == 0) s else s * 0.45f
                val a = Math.toRadians((-90 + i * 36).toDouble())
                val x = cx + (rad * Math.cos(a)).toFloat(); val y = cy + (rad * Math.sin(a)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close(); cv.drawPath(path, p)
        } else if (kind == IMAGE) {
            R.set(cx - s, cy - s * 0.78f, cx + s, cy + s * 0.78f)
            cv.drawRoundRect(R, s * 0.18f, s * 0.18f, p)
            cv.drawCircle(cx - s * 0.45f, cy - s * 0.22f, s * 0.16f, p)
            val path = pathReusable
            path.reset()
            path.moveTo(cx - s, cy + s * 0.5f); path.lineTo(cx - s * 0.2f, cy - s * 0.05f); path.lineTo(cx + s * 0.3f, cy + s * 0.35f)
            path.lineTo(cx + s * 0.55f, cy + s * 0.12f); path.lineTo(cx + s, cy + s * 0.5f)
            cv.drawPath(path, p)
        } else if (kind == STORAGE) {
            R.set(cx - s, cy - s * 0.5f, cx + s, cy + s * 0.5f)
            cv.drawRoundRect(R, s * 0.2f, s * 0.2f, p)
            cv.drawLine(cx - s, cy + s * 0.12f, cx + s, cy + s * 0.12f, p)
            cv.drawPoint(cx + s * 0.6f, cy + s * 0.32f, p)
            cv.drawLine(cx - s * 0.6f, cy + s * 0.32f, cx - s * 0.1f, cy + s * 0.32f, p)
        } else if (kind == BOLT) {
            val path = pathReusable
            path.reset()
            path.moveTo(cx + s * 0.25f, cy - s); path.lineTo(cx - s * 0.55f, cy + s * 0.1f); path.lineTo(cx - s * 0.02f, cy + s * 0.1f)
            path.lineTo(cx - s * 0.25f, cy + s); path.lineTo(cx + s * 0.55f, cy - s * 0.1f); path.lineTo(cx + s * 0.02f, cy - s * 0.1f)
            path.close(); cv.drawPath(path, p)
        } else if (kind == CLOCK) {
            cv.drawCircle(cx, cy, r, p)
            cv.drawLine(cx, cy, cx, cy - r * 0.62f, p)
            cv.drawLine(cx, cy, cx + r * 0.46f, cy, p)
        } else {
            cv.drawCircle(cx, cy, r, p)
            cv.drawLine(cx, cy, cx, cy - r * 0.62f, p)
            cv.drawLine(cx, cy, cx + r * 0.46f, cy, p)
        }
    }
    override fun performClick(): Boolean { super.performClick(); return true }
    companion object { const val POWER = 0; const val CLOCK = 1; const val HOME = 2; const val GRID = 3; const val STAR = 4; const val IMAGE = 5; const val STORAGE = 6; const val BOLT = 7 }
}
