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
    private lateinit var btGroup: View
    private lateinit var lanGroup: View
    private lateinit var wifiGroup: View
    private lateinit var wifiText: TextView
    private lateinit var airplayGroup: View
    private lateinit var dim: View
    private lateinit var shelfBox: FrameLayout
    private lateinit var shelfBack: ImageView
    private lateinit var shelfLogo: ImageView
    private lateinit var shelfName: TextView
    private var gridMode = false
    private var spacerH = 0
    private var gridTop = 0
    private var movingPkg: String? = null
    // When the app was picked up; the same long press would otherwise drop it again straight away.
    private var moveStartedAt = 0L
    private var visibleApps: MutableList<AppEntry> = ArrayList()
    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("home", Context.MODE_PRIVATE) }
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
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(Color.TRANSPARENT) }
            isFocusable = true
            isClickable = true
            hoverFocus(this)
            setOnFocusChangeListener { v, has ->
                if (has) Tick.play(this@MainActivity, 0)
                (v.background as GradientDrawable).setColor(if (has) 0x55FFFFFF else Color.TRANSPARENT)
                v.animate().scaleX(if (has) 1.1f else 1f).scaleY(if (has) 1.1f else 1f).setDuration(140).start()
            }
            setOnClickListener {
                Tick.play(this@MainActivity, 1)
                open(Intent(this@MainActivity, SettingsActivity::class.java).putExtra("page", target ?: "main"))
            }
        }
        g.addView(StatusIcon(this, kind), LinearLayout.LayoutParams(dp(22), dp(22)))
        val t = labelView ?: TextView(this)
        t.text = label
        t.setTextColor(Color.WHITE)
        t.textSize = 16f
        t.maxLines = 1
        t.setPadding(dp(6), 0, 0, 0)
        g.addView(t)
        return g
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SystemBar.apply(this)  // hide or show the bottom system bar (Settings > System bar)

        val root = FrameLayout(this)
        root.addView(WallpaperView(this), FrameLayout.LayoutParams(-1, -1))
        // "Top shelf": on tvOS the big picture above the dock follows the icon you are on. Android apps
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
            addView(shelfBack, FrameLayout.LayoutParams(-1, -1))
            // Keep the wallpaper visible through the selected-app artwork layer.
            addView(View(this@MainActivity).apply { setBackgroundColor(0x14000000) }, FrameLayout.LayoutParams(-1, -1))
            addView(shelfLogo, FrameLayout.LayoutParams(dp(120), dp(120), Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply { topMargin = dp(150) })
            addView(shelfName, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply { topMargin = dp(290) })
        }
        root.addView(shelfBox, FrameLayout.LayoutParams(-1, -1))
        root.addView(View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x22000000, 0x00000000, 0x00000000, 0x22000000)
            )
        }, FrameLayout.LayoutParams(-1, -1))
        dim = View(this).apply { setBackgroundColor(Color.BLACK); alpha = 0f }
        root.addView(dim, FrameLayout.LayoutParams(-1, -1))

        pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
            setPadding(dp(16), dp(6), dp(8), dp(6))
            background = glass(dp(26).toFloat(), 0x3A)
        }
        btGroup = statusGroup(StatusIcon.BLUETOOTH, "Bluetooth", null, "bt")
        lanGroup = statusGroup(StatusIcon.LAN, "LAN", null, "main")
        wifiText = TextView(this)
        wifiGroup = statusGroup(StatusIcon.WIFI, "Wi-Fi", wifiText, "wifi")
        clock = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 20f
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(Color.TRANSPARENT) }
            isFocusable = true
            isClickable = true
            hoverFocus(this)
            setOnClickListener { open(Intent(Settings.ACTION_DATE_SETTINGS)) }
            setOnFocusChangeListener { v, has ->
                (v.background as GradientDrawable).setColor(if (has) 0x55FFFFFF else Color.TRANSPARENT)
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
        // Give Control Center and Settings separate, clearly identifiable buttons in the top bar.
        val controlCenterButton = FrameLayout(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x44FFFFFF) }
            isFocusable = true
            isClickable = true
            contentDescription = "Control Center"
            hoverFocus(this)
            addView(StatusIcon(this@MainActivity, StatusIcon.CONTROL_CENTER), FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER))
            setOnClickListener { Tick.play(this@MainActivity, 1); showControlCenter() }
            setOnFocusChangeListener { v, has ->
                (v.background as GradientDrawable).setColor(if (has) 0xAAFFFFFF.toInt() else 0x44FFFFFF)
                v.animate().scaleX(if (has) 1.2f else 1f).scaleY(if (has) 1.2f else 1f).setDuration(140).start()
            }
        }
        val settingsButton = FrameLayout(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x44FFFFFF) }
            isFocusable = true
            isClickable = true
            contentDescription = "Settings"
            hoverFocus(this)
            addView(StatusIcon(this@MainActivity, StatusIcon.GEAR), FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER))
            setOnClickListener {
                Tick.play(this@MainActivity, 1)
                open(Intent(this@MainActivity, SettingsActivity::class.java))
            }
            setOnFocusChangeListener { v, has ->
                (v.background as GradientDrawable).setColor(if (has) 0xAAFFFFFF.toInt() else 0x44FFFFFF)
                v.animate().scaleX(if (has) 1.2f else 1f).scaleY(if (has) 1.2f else 1f).setDuration(140).start()
            }
        }
        // Show a labeled, one-press shortcut only when the optional receiver app is installed.
        airplayGroup = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(Color.TRANSPARENT) }
            isFocusable = true
            isClickable = true
            contentDescription = "Open AirPlay Receiver"
            hoverFocus(this)
            addView(StatusIcon(this@MainActivity, StatusIcon.AIRPLAY), LinearLayout.LayoutParams(dp(22), dp(22)))
            addView(TextView(this@MainActivity).apply {
                text = "AirPlay"
                setTextColor(Color.WHITE)
                textSize = 16f
                setPadding(dp(6), 0, 0, 0)
            })
            setOnClickListener { Tick.play(this@MainActivity, 1); openAirPlayReceiver() }
            setOnFocusChangeListener { v, has ->
                if (has) Tick.play(this@MainActivity, 0)
                (v.background as GradientDrawable).setColor(if (has) 0x55FFFFFF else Color.TRANSPARENT)
                v.animate().scaleX(if (has) 1.08f else 1f).scaleY(if (has) 1.08f else 1f).setDuration(140).start()
            }
        }
        inputGroup = statusGroup(StatusIcon.INPUT, "Input", null, null).apply {
            visibility = View.VISIBLE
            setOnClickListener { openInputs() }
        }
        val gap = dp(6)
        pill.addView(inputGroup, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = gap })
        pill.addView(clock, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(8) })
        pill.addView(settingsButton, LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginStart = dp(8) })
        pill.addView(airplayGroup, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(6) })
        pill.addView(controlCenterButton, LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginStart = dp(6) })

        val screenH = resources.displayMetrics.heightPixels
        spacerH = (screenH * 0.66f).toInt()
        rows = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            setPadding(dp(32), 0, dp(32), (screenH * 0.35f).toInt())
        }
        scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false; clipChildren = false; clipToPadding = false }
        scroll.addView(rows)
        root.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        bigBox.visibility = View.GONE   // tvOS has no big left-hand clock, only the small one top right
        root.addView(bigBox, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply { topMargin = dp(24); marginStart = dp(48) })
        root.addView(pill, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply { topMargin = dp(28); marginEnd = dp(40) })
        setContentView(root)
    }

    @Suppress("DEPRECATION")
    private fun updateStatus() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val wifiUp = cm.getNetworkInfo(ConnectivityManager.TYPE_WIFI)?.isConnected == true
        val lanUp = cm.getNetworkInfo(ConnectivityManager.TYPE_ETHERNET)?.isConnected == true
        lanGroup.visibility = if (lanUp) View.VISIBLE else View.GONE
        if (wifiUp) {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val ssid = wm.connectionInfo?.ssid?.removeSurrounding("\"").orEmpty()
            wifiText.text = if (ssid.isBlank() || ssid == "<unknown ssid>") "Wi-Fi" else ssid
            wifiGroup.visibility = View.VISIBLE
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

    override fun onResume() {
        super.onResume()
        Tick.quiet(900) // the first icon is focused by itself when Home appears: no tick for that
        SystemBar.apply(this)
        pill.visibility = if (prefs.getBoolean("hide_bar", false)) View.GONE else View.VISIBLE
        airplayGroup.visibility = if (airPlayLaunchIntent() != null) View.VISIBLE else View.GONE
        // The Input button is only shown on a TV that actually has inputs (HDMI, AV, antenna...).
        inputGroup.visibility = if (hasInputs()) View.VISIBLE else View.GONE
        if (movingPkg == null) populate()
        handler.post(tick)
        // The remote's Source button (via SourceKeyService) asks for the Input list.
        if (intent?.getBooleanExtra("showInputs", false) == true) {
            intent.removeExtra("showInputs")
            handler.postDelayed({ openInputs() }, 400)
        }
    }

    override fun onPause() {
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
    // like the real tvOS shelf, so the screen never turns into a bright block.
    private fun shelfTint(art: android.graphics.Bitmap): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(edgeColor(art), hsv)
        if (hsv[1] < 0.18f) return 0xFF1C1C1E.toInt()
        hsv[1] = minOf(1f, hsv[1] * 0.95f)
        hsv[2] = minOf(hsv[2], 0.62f) * 0.8f
        return Color.HSVToColor(hsv)
    }

    // Called when a dock tile gets focus: show its art on the shelf. Any other row hides the shelf.
    private fun showShelf(art: android.graphics.Bitmap?, name: String, rowIndex: Int) {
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
        shelfLogo.setImageBitmap(art)
        shelfName.text = name
        // Slightly soften only the enlarged focused app icon so its tile does not overpower the wallpaper.
        shelfLogo.alpha = 0.80f; shelfLogo.scaleX = 1f; shelfLogo.scaleY = 1f
        shelfName.alpha = 1f; shelfName.translationY = 0f
        shelfBox.alpha = 1f
    }

    private fun setGridMode(on: Boolean) {
        if (gridMode == on) return
        gridMode = on
        dim.animate().alpha(if (on) 0.22f else 0f).setDuration(110).start()
        bigBox.animate().alpha(if (on) 0f else 1f).setDuration(110).start()
        // In the full app list the first row scrolls up under the status bar. Making the bar a solid
        // dark capsule there keeps the icons from showing through it; back on the home screen it
        // returns to the see-through glass.
        pill.background = if (on)
            GradientDrawable().apply { cornerRadius = dp(26).toFloat(); setColor(0xF2121418.toInt()); setStroke(1, 0x44FFFFFF) }
        else glass(dp(26).toFloat(), 0x3A)
        val target = if (on) maxOf(0, spacerH - gridTop) else 0
        ObjectAnimator.ofInt(scroll, "scrollY", scroll.scrollY, target).setDuration(140).apply {
            interpolator = DecelerateInterpolator(1.6f)
        }.start()
    }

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
        if (movingPkg != null) {
            if (e.action == KeyEvent.ACTION_DOWN) {
                when (e.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> moveBy(-1)
                    KeyEvent.KEYCODE_DPAD_RIGHT -> moveBy(1)
                    KeyEvent.KEYCODE_DPAD_UP -> moveBy(-perRow)
                    KeyEvent.KEYCODE_DPAD_DOWN -> moveBy(perRow)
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
        if (e.action == KeyEvent.ACTION_DOWN && e.keyCode == KeyEvent.KEYCODE_MENU) {
            val tag = currentFocus?.tag as? String
            visibleApps.firstOrNull { it.pkg == tag }?.let { showMenu(it); return true }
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
        Toast.makeText(this, "Placed", Toast.LENGTH_SHORT).show()
    }

    // Draw a neutral, translucent glass Control Center so the TV artwork remains visible behind it.
    private fun showControlCenter() {
        val dlg = android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar)
        beginControlPanelBackdrop()
        dlg.setOnDismissListener { endControlPanelBackdrop() }
        dlg.window?.apply {
            addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            attributes = attributes.apply { dimAmount = 0.14f }
            // Use a stronger blur on supported Android versions while keeping the wallpaper recognizable.
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                attributes = attributes.apply { blurBehindRadius = dp(20) }
            }
        }
        dlg.setCanceledOnTouchOutside(true)
        val openedAt = System.currentTimeMillis()

        // Use the same smoke-glass neutrals and soft light focus used by the rest of the launcher UI.
        fun tileBackground(radius: Int, focused: Boolean = false, power: Boolean = false) =
            GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                when {
                    power && focused -> intArrayOf(0x99F2F2F7.toInt(), 0x88D9D9DE.toInt())
                    power -> intArrayOf(0x66585A60.toInt(), 0x6045484E.toInt())
                    focused -> intArrayOf(0x99F2F2F7.toInt(), 0x88D9D9DE.toInt())
                    else -> intArrayOf(0x4954565D.toInt(), 0x4044474D.toInt())
                }
            ).apply {
                cornerRadius = dp(radius).toFloat()
                setStroke(dp(if (focused) 2 else 1), if (focused) 0xF2FFFFFF.toInt() else 0x70FFFFFF.toInt())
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
            val title = label(titleText, 13f, Color.WHITE).apply {
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setShadowLayer(4f, 0f, 1f, 0xAA000000.toInt())
            }
            val detail = label(detailText, 10f, 0xDDF5F8FF.toInt()).apply {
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
            focusable(card, listOf(title, detail), 1.025f, listOf(icon), tileBackground(18), tileBackground(18, focused = true), action = action)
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
        fun sleepRequest() = Intent("com.google.android.pano.action.SLEEP").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        fun sleepPendingIntent(): android.app.PendingIntent {
            val mutability = if (android.os.Build.VERSION.SDK_INT >= 23) android.app.PendingIntent.FLAG_IMMUTABLE else 0
            return android.app.PendingIntent.getActivity(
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
                val titleView = label(optionTitle, 13f, Color.WHITE).apply {
                    setShadowLayer(4f, 0f, 1f, 0xAA000000.toInt())
                }
                val subtitleView = label(optionSubtitle, 10.5f, 0xDDF5F8FF.toInt())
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
                            if (android.os.Build.VERSION.SDK_INT >= 23) {
                                alarm.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC, triggerAt, pending)
                            } else if (android.os.Build.VERSION.SDK_INT >= 19) {
                                alarm.setExact(android.app.AlarmManager.RTC, triggerAt, pending)
                            } else {
                                alarm.set(android.app.AlarmManager.RTC, triggerAt, pending)
                            }
                            prefs.edit().putLong("control_center_sleep_end", triggerAt).apply()
                        }.onFailure {
                            Toast.makeText(this, "Could not set the sleep timer", Toast.LENGTH_LONG).show()
                            android.util.Log.e("TVH", "sleep timer setup failed", it)
                        }
                    }
                    sleepDialog.dismiss()
                }
                optionViews.add(option)
                menu.addView(option, LinearLayout.LayoutParams(-1, dp(40)).apply {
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
        val powerLabel = label("Power Off", 13f, Color.WHITE)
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
            val requested = runCatching {
                startActivity(Intent("com.android.internal.intent.action.REQUEST_SHUTDOWN").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isSuccess
            if (!requested) {
                Toast.makeText(this, "Hold the power button on your remote to turn the TV off", Toast.LENGTH_LONG).show()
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
                    Toast.makeText(this, "Opening Wi-Fi settings", Toast.LENGTH_SHORT).show()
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
                            Toast.makeText(this, "Wi-Fi did not change; opening settings", Toast.LENGTH_LONG).show()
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
                            if (!accepted) Toast.makeText(this, "Open Bluetooth Settings to change this", Toast.LENGTH_LONG).show()
                        }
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

        val wifiTile = statusTile(StatusIcon(this, StatusIcon.WIFI), "Wi-Fi", wifiStatus) {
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
            "Do Not Disturb",
            if (dndOn) "On" else "Off",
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
            addView(dndTile, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(6) })
        }
        mainRow.addView(connectionColumn, LinearLayout.LayoutParams(0, dp(104), 1f).apply { marginStart = dp(8) })

        // Put a Bluetooth device shortcut beside the working sleep timer below the main controls.
        val deviceRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        deviceRow.addView(bluetoothTile, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(4) })
        deviceRow.addView(sleepTimerTile, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginStart = dp(4) })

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
                tileBackground(22),
                tileBackground(22, focused = true),
                action = action
            )
            return circle
        }

        // Offer direct access to installed TV apps from the magnifier shortcut.
        fun showAppList() {
            val apps = visibleApps.filter { it.component != null }.sortedBy { it.label.lowercase() }
            val labels = apps.map { it.label }.toTypedArray()
            android.app.AlertDialog.Builder(this)
                .setTitle("Apps")
                .setItems(labels) { _, index ->
                    apps[index].component?.let { component ->
                        open(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(component))
                    }
                }
                .show()
        }
        val actions = mutableListOf(
            quickAction(StatusIcon(this, StatusIcon.GAMEPAD), "TV Input") { openInputs() },
            quickAction(GlyphView(this, GlyphView.CLOCK), "Date and time") {
                open(Intent(Settings.ACTION_DATE_SETTINGS))
            },
            quickAction(StatusIcon(this, StatusIcon.ACCESSIBILITY), "Accessibility") {
                open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            },
            quickAction(StatusIcon(this, StatusIcon.SEARCH), "Apps") { showAppList() }
        )
        // AirPlay is optional; its Control Center shortcut opens the matching Settings row, not the receiver home screen.
        if (airPlayLaunchIntent() != null) {
            actions.add(quickAction(StatusIcon(this, StatusIcon.AIRPLAY), "AirPlay settings") {
                open(Intent(this, SettingsActivity::class.java).putExtra("page", "airplay"))
            })
        }
        // Give Down a predictable path from the connection tiles through devices and the round shortcuts.
        listOf(wifiTile, dndTile, bluetoothTile, sleepTimerTile).forEach { it.id = View.generateViewId() }
        actions.forEach { it.id = View.generateViewId() }
        wifiTile.nextFocusDownId = dndTile.id
        dndTile.nextFocusDownId = bluetoothTile.id
        bluetoothTile.nextFocusDownId = actions[0].id
        sleepTimerTile.nextFocusDownId = actions[3].id
        powerTile.nextFocusDownId = bluetoothTile.id

        // Assemble a lightly tinted glass card that keeps the TV background visible.
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0x483F4045.toInt(), 0x4436373D.toInt(), 0x402C2D32.toInt())
            ).apply {
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), 0x66FFFFFF.toInt())
            }
        }
        panel.addView(mainRow, LinearLayout.LayoutParams(-1, dp(104)))
        panel.addView(deviceRow, LinearLayout.LayoutParams(-1, dp(42)).apply { topMargin = dp(6) })
        val shortcutRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        actions.forEach { action ->
            shortcutRow.addView(action, LinearLayout.LayoutParams(0, dp(34), 1f))
        }
        panel.addView(shortcutRow, LinearLayout.LayoutParams(-1, dp(34)).apply { topMargin = dp(6) })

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
        panel.alpha = 0f
        panel.scaleX = 0.97f
        panel.scaleY = 0.97f
        panel.translationY = -dp(5).toFloat()
        dlg.setContentView(panel)
        dlg.show()
        dlg.window?.apply {
            setLayout(minOf(dp(310), resources.displayMetrics.widthPixels - dp(40)), ViewGroup.LayoutParams.WRAP_CONTENT)
            setGravity(Gravity.TOP or Gravity.END)
            attributes = attributes.apply {
                x = dp(32)
                y = dp(84)
            }
            decorView.systemUiVisibility = window.decorView.systemUiVisibility
        }
        panel.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
            .setDuration(230).setInterpolator(DecelerateInterpolator(1.5f)).start()
        wifiTile.requestFocus()
    }

    private fun showMenu(app: AppEntry) {
        val pkg = app.pkg ?: return
        val flags = runCatching { packageManager.getApplicationInfo(pkg, 0).flags }.getOrDefault(0)
        val pureSystem = (flags and ApplicationInfo.FLAG_SYSTEM) != 0 && (flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0

        val dlg = android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar)
        dlg.window?.apply {
            addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            attributes = attributes.apply { dimAmount = 0.55f }
        }
        dlg.setCanceledOnTouchOutside(true)

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = GradientDrawable().apply { cornerRadius = dp(28).toFloat(); setColor(0xF01C1F2B.toInt()); setStroke(1, 0x44FFFFFF) }
        }
        // Header: the app's icon and name.
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(10), dp(6), dp(10), dp(14)) }
        val icon = ImageView(this).apply { runCatching { setImageDrawable(app.info?.loadIcon(packageManager)) } }
        header.addView(icon, LinearLayout.LayoutParams(dp(48), dp(48)))
        header.addView(TextView(this).apply {
            text = app.label; setTextColor(Color.WHITE); textSize = 22f; maxLines = 1; setPadding(dp(14), 0, 0, 0)
        }, LinearLayout.LayoutParams(-2, -2))
        panel.addView(header, LinearLayout.LayoutParams(-1, -2))

        // One big rounded row; the focused row turns white (Apple TV style). Hovering with the mouse focuses it.
        fun row(title: String, sub: String?, color: Int, action: () -> Unit): View {
            val t = TextView(this).apply { text = title; textSize = 20f; setTextColor(color) }
            val st = TextView(this).apply { text = sub ?: ""; textSize = 14f; setTextColor(0xAAFFFFFF.toInt()); visibility = if (sub == null) View.GONE else View.VISIBLE }
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(14), dp(20), dp(14))
                isFocusable = true; isFocusableInTouchMode = true; isClickable = true
                addView(t); addView(st)
                setOnFocusChangeListener { v, has ->
                    v.background = if (has) GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(0xFFF2F2F7.toInt()) } else null
                    t.setTextColor(if (has) (if (color == Color.WHITE) 0xFF111111.toInt() else color) else color)
                    st.setTextColor(if (has) 0xFF555555.toInt() else 0xAAFFFFFF.toInt())
                }
                setOnHoverListener { v, e -> if (e.action == android.view.MotionEvent.ACTION_HOVER_ENTER && !v.hasFocus()) v.requestFocus(); false }
                setOnClickListener { dlg.dismiss(); action() }
            }
        }
        val rows = ArrayList<View>()
        rows.add(row("Move", "Pick it up, then use the arrows", Color.WHITE) {
            movingPkg = pkg; moveStartedAt = android.os.SystemClock.uptimeMillis()
            Toast.makeText(this, "Use the arrows to move, press OK to place", Toast.LENGTH_LONG).show()
        })
        rows.add(row("Hide", "Take it off the home screen", Color.WHITE) {
            val h = hiddenSet(); h.add(pkg); saveHidden(h)
            val idx = visibleApps.indexOfFirst { it.pkg == pkg }
            val next = visibleApps.getOrNull(idx + 1)?.pkg ?: visibleApps.getOrNull(idx - 1)?.pkg
            populate(keep = true, focusPkg = next)
        })
        if (pureSystem) rows.add(row("App info", "System app: it can only be disabled", Color.WHITE) {
            open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$pkg")))
        }) else rows.add(row("Uninstall", null, 0xFFFF6B6B.toInt()) {
            open(Intent(Intent.ACTION_DELETE, android.net.Uri.parse("package:$pkg")))
        })
        rows.forEachIndexed { i, r -> panel.addView(r, LinearLayout.LayoutParams(-1, -2).apply { if (i > 0) topMargin = dp(4) }) }

        dlg.setContentView(panel)
        dlg.window?.apply {
            setLayout(minOf(dp(420), resources.displayMetrics.widthPixels - dp(48)), ViewGroup.LayoutParams.WRAP_CONTENT)
            setGravity(Gravity.CENTER)
            decorView.systemUiVisibility = window.decorView.systemUiVisibility  // keep the bottom system bar hidden while the menu is open
        }
        dlg.show()
        rows.firstOrNull()?.requestFocus()
    }

    private fun showHidden() {
        val pkgs = hiddenSet().toList()
        val pm = packageManager
        val labels = pkgs.map { p -> runCatching { pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString() }.getOrDefault(p) }.toTypedArray()
        val checked = BooleanArray(pkgs.size)
        AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setTitle("Hidden apps: tick to show again")
            .setMultiChoiceItems(labels, checked) { _, i, c -> checked[i] = c }
            .setPositiveButton("Show selected") { _, _ ->
                val h = hiddenSet()
                pkgs.indices.filter { checked[it] }.forEach { h.remove(pkgs[it]) }
                saveHidden(h)
                populate(keep = true)
            }
            .setNegativeButton("Close", null)
            .show()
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
                if (pkg == packageName || pkg in hidden || pkg.startsWith("com.irdeto") || pkg == "com.droidlogic.tv.settings" || !seen.add(pkg)) continue
                out.add(AppEntry(ri.loadLabel(pm).toString(), ComponentName(pkg, ri.activityInfo.name), ri))
            }
        }
        if (android.os.Build.VERSION.SDK_INT >= 21) collect(Intent.CATEGORY_LEANBACK_LAUNCHER)
        collect(Intent.CATEGORY_LAUNCHER)
        // Pre-installed system apps that have a screen but no launcher icon (TV channel setup, keyboard, voice search…).
        // Never factory/test menus, setup wizards, system dialogs or Google's internal screens.
        val skip = listOf("factory", "setupwizard", "tvsetup", "provision", "vpndialogs", "iperf", "com.google.android.gms", "com.android.systemui", "cts", "com.irdeto", "com.droidlogic.tv.settings")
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
                if (label.isEmpty() || label.startsWith("com.") || label.startsWith("org.") || !usedLabels.add(label.lowercase())) return@forEach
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
        // Real tvOS icons are near-square, not a 16:9 banner - every app, streaming services
        // included, uses the same uniform wide (about 3:2) tile (confirmed against an actual tvOS 27
        // home screen recording). The old 9:16 ratio was what made the grid look inconsistent.
        val tileH = tileW * 64 / 100
        rows.addView(View(this), LinearLayout.LayoutParams(-1, spacerH))
        display.chunked(perRow).forEachIndexed { rowIndex, chunk ->
            val dock = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                clipChildren = false
                clipToPadding = false
                setPadding(dp(20), dp(24), dp(20), dp(24))
                if (rowIndex == 0) background = glass(dp(32).toFloat(), 0x28)
            }
            chunk.forEachIndexed { i, app ->
                dock.addView(tile(app, tileW, tileH, rowIndex), LinearLayout.LayoutParams(tileW, tileH).apply { if (i < chunk.size - 1) marginEnd = gap })
            }
            rows.addView(dock, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = if (rowIndex == 0) dp(18) else dp(30) })
        }
        val rowCount = (display.size + perRow - 1) / perRow
        val rowH = tileH + dp(48) + dp(30)
        val gridH = rowCount * rowH + dp(40)
        gridTop = maxOf(dp(150),(resources.displayMetrics.heightPixels - gridH) / 2)
        if (!keep) {
            gridMode = false
            scroll.scrollTo(0, 0)
            dim.alpha = 0f
            bigBox.alpha = 1f
        }
        val target = focusPkg?.let { findTile(it) } ?: firstTile()
        target?.post { target.requestFocus() }
    }

    // tvOS app icons are flat, solid-color rounded squares with one simple white glyph and no
    // text baked into the icon itself (the name only appears below the icon, and only on focus).
    // A fixed, curated palette - not a random RGB hash - so the colors stay as clean as Apple's own.
    private val iconPalette = intArrayOf(
        0xFFFF3B30.toInt(), 0xFFFF2D55.toInt(), 0xFFFF9500.toInt(), 0xFFFFCC00.toInt(),
        0xFF34C759.toInt(), 0xFF00C7BE.toInt(), 0xFF32ADE6.toInt(), 0xFF007AFF.toInt(),
        0xFF5856D6.toInt(), 0xFFAF52DE.toInt()
    )
    // The Android TV YouTube icon ships with a white tile; tvOS uses a dark tile with the familiar red play mark.
    private val youtubeArtwork: android.graphics.Bitmap by lazy {
        val size = 192
        android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888).also { bitmap ->
            val canvas = android.graphics.Canvas(bitmap)
            canvas.drawColor(0xFF111111.toInt())
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            paint.color = 0xFFFF0033.toInt()
            canvas.drawRoundRect(android.graphics.RectF(24f, 53f, 168f, 139f), 22f, 22f, paint)
            paint.color = Color.WHITE
            val play = android.graphics.Path().apply {
                moveTo(83f, 75f)
                lineTo(83f, 117f)
                lineTo(119f, 96f)
                close()
            }
            canvas.drawPath(play, paint)
        }
    }
    // tvOS shows the icon artwork edge to edge. Android launcher icons usually carry a transparent
    // margin, so shrinking them into a tile leaves a visible frame. This draws the icon large,
    // finds the box that holds its real pixels and, when that box is a solid square-ish tile
    // (YouTube, Prime, Files...), returns just that crop. Glyph-style icons (gear, Play Store,
    // robot) have see-through corners inside their box, so they return null and get a plate instead.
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
        // Checked against an actual tvOS 27 recording: every app - streaming services included -
        // uses the SAME uniform squarish icon tile with its own real app icon, never a big 16:9
        // banner. The oversized banner crop was never correct here and is why the grid looked
        // inconsistent; a tvOS "Top Shelf" preview is one shared strip, not per-icon artwork.
        val icon = app.info?.loadIcon(pm)
        // Override YouTube's white Android adaptive-icon plate; keep other apps' own artwork intact.
        val isYouTube = app.pkg == "com.google.android.youtube.tv"
        val art = when {
            app.kind == 1 -> null
            isYouTube -> youtubeArtwork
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
            foreground = ColorDrawable(Color.TRANSPARENT)
        }
        if (art != null) {
            // tvOS dock icons are wide cards. Android icons are square, so the square art is shown
            // at full tile height in the middle and the card is filled with the art own edge colour,
            // which makes it read as one wide icon.
            val img = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER; setImageBitmap(art) }
            card.addView(img, FrameLayout.LayoutParams(-1, -1))
        } else {
            val img = ImageView(this).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                if (icon != null) setImageDrawable(icon) else setImageResource(android.R.drawable.ic_menu_preferences)
            }
            val glyph: View = if (app.kind == 1) StatusIcon(this, StatusIcon.GEAR) else img
            card.addView(glyph, FrameLayout.LayoutParams(h * 56 / 100, h * 56 / 100, Gravity.CENTER))
        }
        val label = TextView(this).apply {
            text = app.label; setTextColor(Color.WHITE); textSize = 20f; gravity = Gravity.CENTER; maxLines = 1
            alpha = 0f
            translationY = (h + dp(16)).toFloat()
        }
        val wrapper = FrameLayout(this).apply {
            clipChildren = false
            addView(card, FrameLayout.LayoutParams(-1, -1))
            addView(label, FrameLayout.LayoutParams(-1, -2))
        }
        card.setOnFocusChangeListener { v, has ->
            if (has) { Tick.play(this, 0); setGridMode(rowIndex >= 1); showShelf(art, app.label, rowIndex) }
            label.animate().alpha(if (has && rowIndex >= 1) 1f else 0f).setDuration(150).start()
            val s = if (has) 1.08f else 1f
            v.animate().cancel()
            // A eased hardware-layer scale feels like the Apple TV focus lift without drawing a white icon border.
            v.animate().scaleX(s).scaleY(s).translationY(if (has) -dp(3).toFloat() else 0f)
                .setInterpolator(DecelerateInterpolator(1.7f))
                .setDuration(if (has) 165 else 135)
                .withLayer()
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
                    Toast.makeText(this, "Drag to move, release to place", Toast.LENGTH_SHORT).show()
                } else {
                    movingPkg = app.pkg; moveStartedAt = android.os.SystemClock.uptimeMillis()
                    Toast.makeText(this, "Use the arrows to move, press OK to place", Toast.LENGTH_LONG).show()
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
        if (android.os.Build.VERSION.SDK_INT < 21) { Toast.makeText(this, "This TV has no inputs", Toast.LENGTH_SHORT).show(); return }
        val tim = getSystemService(Context.TV_INPUT_SERVICE) as android.media.tv.TvInputManager
        val inputs = runCatching { tim.tvInputList }.getOrDefault(emptyList()).mapNotNull { info ->
            val l = runCatching { info.loadLabel(this)?.toString() }.getOrNull()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Triple(info.id, l, info.type)
        }
        // Passthrough inputs (HDMI, AV, VGA) first, then antenna / digital TV tuners.
        val sorted = inputs.sortedWith(compareBy({ if (it.third == android.media.tv.TvInputInfo.TYPE_TUNER) 1 else 0 }, { it.second.lowercase() }))
        val labels = ArrayList(sorted.map { it.second })
        val vendor: Intent? = null
        if (labels.isEmpty()) { Toast.makeText(this, "This TV has no inputs", Toast.LENGTH_SHORT).show(); return }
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

    // Detect the installed AirPlay app each time Home resumes, so the shortcut follows installs and removals.
    private fun airPlayLaunchIntent(): Intent? =
        runCatching { packageManager.getLaunchIntentForPackage("com.mb.airplayreceiver") }.getOrNull()

    // Open the receiver; its own Settings screen contains the name, password, and access controls.
    private fun openAirPlayReceiver() {
        val target = airPlayLaunchIntent()
        if (target == null) {
            Toast.makeText(this, "AirPlay Receiver is not installed", Toast.LENGTH_SHORT).show()
            return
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
    var ink: Int = android.graphics.Color.WHITE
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
