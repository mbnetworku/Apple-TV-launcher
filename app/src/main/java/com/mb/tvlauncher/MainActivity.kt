package com.mb.tvlauncher

import android.animation.ObjectAnimator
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
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    private lateinit var volGroup: View
    private lateinit var volText: TextView
    private lateinit var volBar: View
    private lateinit var volPanel: LinearLayout
    private lateinit var volPanelText: TextView
    private val audio by lazy { getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager }
    private val hideVolume = Runnable { closeVolume() }
    // Closing the volume panel brings the big shelf logo and name back.
    private fun closeVolume() {
        volPanel.visibility = View.GONE
        shelfLogo.visibility = View.VISIBLE
        shelfName.visibility = View.VISIBLE
    }

    private fun volPercent(): Int {
        val max = audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) * 100 / max
    }

    private fun refreshVolume() {
        val p = volPercent()
        volText.text = "$p%"
        volPanelText.text = "Volume  $p%"
        (volBar.layoutParams as FrameLayout.LayoutParams).width = volW() * p / 100
        volBar.requestLayout()
    }

    private fun showVolume() {
        refreshVolume()
        // Lift the panel above the shelf logo, which has its own elevation and would draw on top of it.
        volPanel.elevation = dp(60).toFloat()
        // The shelf logo would draw over the panel, so hide it while the panel is open.
        shelfLogo.visibility = View.INVISIBLE
        shelfName.visibility = View.INVISIBLE
        volPanel.visibility = View.VISIBLE
        volGroup.requestFocus()
        handler.removeCallbacks(hideVolume)
        handler.postDelayed(hideVolume, 8_000)
    }

    private fun stepVolume(dir: Int) {
        audio.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, if (dir > 0) android.media.AudioManager.ADJUST_RAISE else android.media.AudioManager.ADJUST_LOWER, 0)
        showVolume()
    }
    private lateinit var btGroup: View
    private lateinit var lanGroup: View
    private lateinit var wifiGroup: View
    private lateinit var wifiText: TextView
    private lateinit var dim: View
    private lateinit var shelfBox: FrameLayout
    private lateinit var shelfBack: ImageView
    private lateinit var shelfLogo: ImageView
    private lateinit var shelfName: TextView
    private var gridMode = false
    private var spacerH = 0
    private var gridTop = 0
    private var movingPkg: String? = null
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
            volText.text = "${volPercent()}%"
            bigDate.text = fmt("EEEE, d MMMM", Locale.getDefault()).format(now)
            updateStatus()
            handler.postDelayed(this, 5_000)
        }
    }

    // Icons per row: 8 = small, 6 = medium (default), 5 = large, 4 = extra large (set in Settings > Icon size).
    // True when the screen is taller than wide (device rotated to portrait).
    private val portrait: Boolean get() = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT
    // Tiles per row: the saved choice in landscape, at most 3 in portrait so tiles stay big enough.
    private val perRow: Int get() = prefs.getInt("cols", 8).coerceIn(3, 10).let { if (portrait) minOf(it, 3) else it }
    private lateinit var pill: LinearLayout

    private var wheelAt = 0L  // time of the last mouse-wheel step

    private fun hoverFocus(v: View) {
        v.isFocusableInTouchMode = true
        v.setOnHoverListener { x, e ->
            if (e.action == android.view.MotionEvent.ACTION_HOVER_ENTER && !x.hasFocus() &&
                android.os.SystemClock.uptimeMillis() - wheelAt > 500) x.requestFocus()
            false
        }
    }

    // Width of the volume slider: 520dp, or less on a narrow (portrait) screen.
    private fun volW() = minOf(dp(520), resources.displayMetrics.widthPixels - dp(80))

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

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
            addView(View(this@MainActivity).apply { setBackgroundColor(0x22000000) }, FrameLayout.LayoutParams(-1, -1))
            addView(shelfLogo, FrameLayout.LayoutParams(dp(120), dp(120), Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply { topMargin = dp(150) })
            addView(shelfName, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply { topMargin = dp(290) })
        }
        root.addView(shelfBox, FrameLayout.LayoutParams(-1, -1))
        root.addView(View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x33000000, 0x00000000, 0x00000000, 0x77000000)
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
        val gear = FrameLayout(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x44FFFFFF) }
            isFocusable = true
            isClickable = true
            hoverFocus(this)
            addView(StatusIcon(this@MainActivity, StatusIcon.GEAR), FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER))
            setOnClickListener { Tick.play(this@MainActivity, 1); showControlCenter() }
            setOnFocusChangeListener { v, has ->
                (v.background as GradientDrawable).setColor(if (has) 0xAAFFFFFF.toInt() else 0x44FFFFFF)
                v.animate().scaleX(if (has) 1.2f else 1f).scaleY(if (has) 1.2f else 1f).setDuration(140).start()
            }
        }
        volText = TextView(this)
        volGroup = statusGroup(StatusIcon.VOLUME, "", volText, null).apply {
            visibility = View.VISIBLE
            setOnClickListener { showVolume() }
        }
        volBar = View(this).apply { background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(0xFFFFFFFF.toInt()) } }
        val volTrack = FrameLayout(this).apply {
            background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(0x55FFFFFF) }
            addView(volBar, FrameLayout.LayoutParams(0, -1))
            setOnTouchListener { v, ev ->
                if (ev.action == android.view.MotionEvent.ACTION_DOWN || ev.action == android.view.MotionEvent.ACTION_MOVE) {
                    val max = audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
                    val frac = (ev.x / v.width).coerceIn(0f, 1f)
                    audio.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, Math.round(frac * max), 0)
                    showVolume()
                }
                true
            }
        }
        val wheel = View.OnGenericMotionListener { _, ev ->
            if (ev.action == android.view.MotionEvent.ACTION_SCROLL) {
                stepVolume(if (ev.getAxisValue(android.view.MotionEvent.AXIS_VSCROLL) > 0) 1 else -1)
                true
            } else false
        }
        volGroup.setOnGenericMotionListener(wheel)
        inputGroup = statusGroup(StatusIcon.INPUT, "Input", null, null).apply {
            visibility = View.VISIBLE
            setOnClickListener { openInputs() }
        }
        volPanelText = TextView(this).apply { setTextColor(Color.WHITE); textSize = 28f; gravity = Gravity.CENTER }
        volPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            visibility = View.GONE
            setPadding(dp(36), dp(20), dp(36), dp(24))
            background = glass(dp(26).toFloat(), 0x70)
            addView(volPanelText, LinearLayout.LayoutParams(-2, -2))
            addView(volTrack, LinearLayout.LayoutParams(volW(), dp(14)).apply { topMargin = dp(14) })
            addView(TextView(this@MainActivity).apply { setTextColor(0xAAFFFFFF.toInt()); textSize = 16f; gravity = Gravity.CENTER; text = "Left / Right to change, OK to close" }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(12) })
        }
        volPanel.setOnGenericMotionListener(wheel)
        val gap = dp(6)
        pill.addView(inputGroup, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = gap })
        pill.addView(clock, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(8) })
        pill.addView(gear, LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginStart = dp(14) })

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
        root.addView(volPanel, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply { topMargin = dp(110) })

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
            shelfBox.animate().alpha(0f).setDuration(180).start()
            return
        }
        // Backdrop: crossfade from the previous app art to this one instead of snapping.
        val tint = shelfTint(art)
        val fresh: android.graphics.drawable.Drawable = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(tint, 0xFF050505.toInt()))
        var prev = shelfBack.drawable
        if (prev is android.graphics.drawable.TransitionDrawable) prev = prev.getDrawable(1)
        if (prev != null && shelfBox.alpha > 0.1f) {
            val td = android.graphics.drawable.TransitionDrawable(arrayOf(prev, fresh))
            td.isCrossFadeEnabled = true
            shelfBack.setImageDrawable(td)
            td.startTransition(280)
        } else shelfBack.setImageDrawable(fresh)
        // Logo and name: fade out of the way, swap, then ease in slightly larger -> normal size.
        shelfLogo.animate().cancel(); shelfName.animate().cancel()
        shelfLogo.alpha = 0f; shelfLogo.scaleX = 0.88f; shelfLogo.scaleY = 0.88f
        shelfName.alpha = 0f; shelfName.translationY = dp(14).toFloat()
        shelfLogo.setImageBitmap(art)
        shelfName.text = name
        shelfLogo.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(60).setDuration(260)
            .setInterpolator(DecelerateInterpolator(1.6f)).start()
        shelfName.animate().alpha(1f).translationY(0f).setStartDelay(90).setDuration(260)
            .setInterpolator(DecelerateInterpolator(1.6f)).start()
        shelfBox.animate().alpha(1f).setDuration(220).start()
    }

    private fun setGridMode(on: Boolean) {
        if (gridMode == on) return
        gridMode = on
        dim.animate().alpha(if (on) 0.6f else 0f).setDuration(110).start()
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

    // Mouse wheel on the home screen: each notch acts like pressing Down / Up on the remote, so focus moves one row
    // and the app grid opens or closes by itself. (The volume panel keeps its own wheel handling.)
    override fun dispatchGenericMotionEvent(ev: android.view.MotionEvent): Boolean {
        if (ev.action == android.view.MotionEvent.ACTION_SCROLL && volPanel.visibility != View.VISIBLE && movingPkg == null) {
            wheelAt = android.os.SystemClock.uptimeMillis()  // tiles move under the pointer now: ignore hover for a moment
            val key = if (ev.getAxisValue(android.view.MotionEvent.AXIS_VSCROLL) < 0) KeyEvent.KEYCODE_DPAD_DOWN else KeyEvent.KEYCODE_DPAD_UP
            dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
            dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
            return true
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (volPanel.visibility == View.VISIBLE) {
            if (e.action == KeyEvent.ACTION_DOWN) {
                when (e.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> { stepVolume(-1); return true }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> { stepVolume(1); return true }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BACK -> { handler.removeCallbacks(hideVolume); closeVolume(); return true }
                }
            } else return true
        }
        if (movingPkg != null) {
            if (e.action == KeyEvent.ACTION_DOWN) {
                when (e.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> moveBy(-1)
                    KeyEvent.KEYCODE_DPAD_RIGHT -> moveBy(1)
                    KeyEvent.KEYCODE_DPAD_UP -> moveBy(-perRow)
                    KeyEvent.KEYCODE_DPAD_DOWN -> moveBy(perRow)
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BACK -> endMove()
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

    // App menu (right click, or press and release on a tile): a rounded dark panel with the app's icon and big rows.
    // tvOS Control Center, rebuilt from the tvOS 27 video: no big dark box, just a cluster of separate
    // frosted tiles in the top-right corner - a large Power tile (selected, so it starts white), pills
    // for Wi-Fi / Bluetooth / Volume / Network and a row of small round buttons. The tile you are on
    // turns white and grows a little.
    private fun showControlCenter() {
        val dlg = android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar)
        dlg.window?.apply {
            addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            attributes = attributes.apply { dimAmount = 0.92f }
        }
        dlg.setCanceledOnTouchOutside(true)
        val openedAt = System.currentTimeMillis()

        fun focusable(v: View, radius: Int, texts: List<TextView>, grow: Float, glyphs: List<View> = emptyList(), action: () -> Unit) {
            v.isFocusable = true; v.isFocusableInTouchMode = true; v.isClickable = true
            v.background = glass(dp(radius).toFloat(), 0x55)
            v.setOnFocusChangeListener { x, has ->
                Tick.play(this@MainActivity, 0)
                x.background = if (has) GradientDrawable().apply { cornerRadius = dp(radius).toFloat(); setColor(0xFFF5F5F7.toInt()) } else glass(dp(radius).toFloat(), 0x55)
                if (android.os.Build.VERSION.SDK_INT >= 21) x.elevation = if (has) dp(12).toFloat() else 0f
                glyphs.forEach { g -> val c = if (has) 0xFF111111.toInt() else Color.WHITE; if (g is GlyphView) { g.ink = c; g.invalidate() } else if (g is StatusIcon) g.setInk(c) }
                texts.forEachIndexed { i, t -> t.setTextColor(if (has) (if (i == 0) 0xFF111111.toInt() else 0xFF555555.toInt()) else (if (i == 0) Color.WHITE else 0xCCFFFFFF.toInt())) }
                x.animate().scaleX(if (has) grow else 1f).scaleY(if (has) grow else 1f).setDuration(130).start()
            }
            v.setOnHoverListener { x, e -> if (e.action == android.view.MotionEvent.ACTION_HOVER_ENTER && !x.hasFocus()) x.requestFocus(); false }
            v.setOnClickListener { if (System.currentTimeMillis() - openedAt < 500) return@setOnClickListener; Tick.play(this@MainActivity, 1); dlg.dismiss(); action() }
        }
        fun txt(text: String, size: Float, c: Int) = TextView(this).apply { this.text = text; textSize = size; setTextColor(c); maxLines = 1 }

        // Large Power tile
        val pTitle = txt("Power", 17f, Color.WHITE).apply { gravity = Gravity.CENTER }
        val pGlyph = GlyphView(this, GlyphView.POWER)
        val power = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            addView(pGlyph, LinearLayout.LayoutParams(dp(56), dp(56)))
            addView(pTitle, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(6) })
        }
        focusable(power, 30, listOf(pTitle), 1.06f, listOf(pGlyph)) {
            val ok = runCatching { startActivity(Intent("com.android.internal.intent.action.REQUEST_SHUTDOWN").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
            if (!ok) Toast.makeText(this, "Hold the power button on your remote to turn the TV off", Toast.LENGTH_LONG).show()
        }

        fun pill(icon: View, title: String, sub: String, action: () -> Unit): View {
            val t = txt(title, 17f, Color.WHITE); val st = txt(sub, 12f, 0xCCFFFFFF.toInt())
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(8), dp(14), dp(8))
                addView(icon, LinearLayout.LayoutParams(dp(26), dp(26)))
                val col = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL; addView(t); addView(st) }
                addView(col, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(12) })
            }
            focusable(box, 22, listOf(t, st), 1.04f, listOf(icon), action)
            return box
        }
        fun page(p: String) = { open(Intent(this, SettingsActivity::class.java).putExtra("page", p)) }
        val vol = runCatching { audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) * 100 / audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC) }.getOrDefault(0)
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val netType = runCatching { cm.activeNetworkInfo?.takeIf { it.isConnected }?.type }.getOrNull()
        val wifiRaw = wifiText.text.toString()
        val wifi = if (wifiRaw.isNotBlank() && wifiRaw != "Wi-Fi") wifiRaw else if (netType == android.net.ConnectivityManager.TYPE_WIFI) "Connected" else "Not connected"
        val btOn = runCatching { android.bluetooth.BluetoothAdapter.getDefaultAdapter()?.isEnabled == true }.getOrDefault(false)
        val netName = when (netType) { android.net.ConnectivityManager.TYPE_ETHERNET -> "Ethernet"; android.net.ConnectivityManager.TYPE_WIFI -> "Wi-Fi"; null -> "Offline"; else -> "Connected" }
        val wifiPill = pill(StatusIcon(this, StatusIcon.WIFI), "Wi-Fi", wifi, page("wifi"))
        val btPill = pill(StatusIcon(this, StatusIcon.BLUETOOTH), "Bluetooth", if (btOn) "On" else "Off", page("bt"))
        val volPill = pill(StatusIcon(this, StatusIcon.VOLUME), "Volume", "$vol%") { showVolume() }
        val netPill = pill(StatusIcon(this, StatusIcon.LAN), "Network", netName, page("network"))

        fun round(icon: View, caption: String, action: () -> Unit): View {
            val cap = txt(caption, 12f, 0xCCFFFFFF.toInt())
            val circle = FrameLayout(this).apply { addView(icon, FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER)) }
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                addView(circle, LinearLayout.LayoutParams(dp(56), dp(56)))
                addView(cap, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(4) })
            }
            focusable(circle, 28, emptyList(), 1.1f, listOf(icon), action)
            return col
        }
        val rounds = ArrayList<View>()
        rounds.add(round(StatusIcon(this, StatusIcon.GEAR), "Settings") { open(Intent(this, SettingsActivity::class.java)) })
        rounds.add(round(GlyphView(this, GlyphView.CLOCK), "Date and time") { open(Intent(Settings.ACTION_DATE_SETTINGS)) })
        if (hasInputs()) rounds.add(round(StatusIcon(this, StatusIcon.INPUT), "Input") { inputGroup.performClick() })

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(10), dp(14), dp(14)) }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        top.addView(power, LinearLayout.LayoutParams(dp(112), dp(112)))
        val side = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        side.addView(wifiPill, LinearLayout.LayoutParams(-1, 0, 1f))
        side.addView(btPill, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(8) })
        top.addView(side, LinearLayout.LayoutParams(0, dp(112), 1f).apply { marginStart = dp(8) })
        root.addView(top, LinearLayout.LayoutParams(-1, -2))
        val mid = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        mid.addView(volPill, LinearLayout.LayoutParams(0, dp(56), 1f).apply { marginEnd = dp(4) })
        mid.addView(netPill, LinearLayout.LayoutParams(0, dp(56), 1f).apply { marginStart = dp(4) })
        root.addView(mid, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        val bottom = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_HORIZONTAL }
        rounds.forEachIndexed { i, r -> bottom.addView(r, LinearLayout.LayoutParams(0, -2, 1f)) }
        root.addView(bottom, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

        // A selected tile grows a little; no parent may clip it or its top and corners get cut off.
        fun unclip(v: View) { if (v is ViewGroup) { v.clipChildren = false; v.clipToPadding = false; for (i in 0 until v.childCount) unclip(v.getChildAt(i)) } }
        unclip(root)
        root.setPadding(dp(24), dp(20), dp(24), dp(20))
        dlg.setContentView(root)
        dlg.window?.apply {
            setLayout(minOf(dp(470), resources.displayMetrics.widthPixels - dp(40)), ViewGroup.LayoutParams.WRAP_CONTENT)
            setGravity(Gravity.TOP or Gravity.END)
            attributes = attributes.apply { x = dp(28); y = dp(78) }
            decorView.systemUiVisibility = window.decorView.systemUiVisibility
        }
        dlg.show()
        power.requestFocus()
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
            movingPkg = pkg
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
                if (pkg == packageName || pkg in hidden || !seen.add(pkg)) continue
                out.add(AppEntry(ri.loadLabel(pm).toString(), ComponentName(pkg, ri.activityInfo.name), ri))
            }
        }
        collect(Intent.CATEGORY_LEANBACK_LAUNCHER)
        collect(Intent.CATEGORY_LAUNCHER)
        // Pre-installed system apps that have a screen but no launcher icon (TV channel setup, keyboard, voice search…).
        // Never factory/test menus, setup wizards, system dialogs or Google's internal screens.
        val skip = listOf("factory", "setupwizard", "tvsetup", "provision", "vpndialogs", "iperf", "com.google.android.gms", "com.android.systemui", "cts")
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
            var x0 = s; var y0 = s; var x1 = -1; var y1 = -1
            for (y in 0 until s) for (x in 0 until s) {
                if ((bmp.getPixel(x, y) ushr 24) > 200) {
                    if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y
                }
            }
            val bw = x1 - x0 + 1; val bh = y1 - y0 + 1
            if (bw < s * 0.5 || bh < s * 0.5) return null
            val ix = (bw * 0.14f).toInt(); val iy = (bh * 0.14f).toInt()
            val solid = listOf(
                bmp.getPixel(x0 + ix, y0 + iy), bmp.getPixel(x1 - ix, y0 + iy),
                bmp.getPixel(x0 + ix, y1 - iy), bmp.getPixel(x1 - ix, y1 - iy)
            ).all { (it ushr 24) > 230 }
            if (!solid) return null
            android.graphics.Bitmap.createBitmap(bmp, x0, y0, bw, bh)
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
        // On tvOS the icon artwork IS the tile, edge to edge inside the rounded corners.
        val art = if (icon != null && app.kind != 1) iconArt(icon) else null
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
            label.animate().alpha(if (has && rowIndex >= 1) 1f else 0f).setDuration(110).start()
            val s = if (has) 1.12f else 1f
            v.animate().cancel()
            // Explicit type: Android 5.0 (API 21) does not know BaseInterpolator as a TimeInterpolator.
            val ip: android.animation.TimeInterpolator = if (has) OvershootInterpolator(2.2f) else DecelerateInterpolator()
            v.animate().scaleX(s).scaleY(s).translationY(if (has) -dp(8).toFloat() else 0f)
                .setInterpolator(ip)
                .setDuration(if (has) 90 else 70).start()
            // Real tvOS tiles cast a soft shadow onto the wallpaper when they lift off the screen -
            // elevation (API 21+) gives Android's own drop shadow for free, no custom drawable needed.
            if (android.os.Build.VERSION.SDK_INT >= 21) {
                android.animation.ValueAnimator.ofFloat(v.elevation, if (has) dp(14).toFloat() else 0f).apply {
                    duration = if (has) 90 else 70
                    addUpdateListener { v.elevation = it.animatedValue as Float }
                    start()
                }
            }
            (v as FrameLayout).foreground = if (has)
                GradientDrawable().apply { cornerRadius = radius; setStroke(dp(3), Color.WHITE); setColor(Color.TRANSPARENT) }
            else ColorDrawable(Color.TRANSPARENT)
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
                    movingPkg = app.pkg
                    Toast.makeText(this, "Use the arrows to move, press OK to place", Toast.LENGTH_LONG).show()
                }
                true
            }
            card.setOnTouchListener { _, ev ->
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
                        } else false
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
        popup.setBackgroundDrawable(GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(0xF0202433.toInt()); setStroke(1, 0x66FFFFFF) })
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

    private fun open(i: Intent, opts: Bundle? = null) {
        if (i.component?.className?.endsWith("SettingsActivity") != true) {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        runCatching { startActivity(i, opts) }.onFailure { android.util.Log.e("TVH", "open failed", it) }
    }
}


// Small drawn icons for the Control Center (the TV font has no power symbol, so it is drawn here).
class GlyphView(c: android.content.Context, private val kind: Int) : android.view.View(c) {
    var ink: Int = android.graphics.Color.WHITE
    private val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
        strokeCap = android.graphics.Paint.Cap.ROUND
    }
    override fun onDraw(cv: android.graphics.Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w / 2; val cy = h / 2; val r = minOf(w, h) * 0.36f
        p.color = ink; p.strokeWidth = minOf(w, h) * 0.09f
        if (kind == POWER) {
            cv.drawArc(android.graphics.RectF(cx - r, cy - r, cx + r, cy + r), -60f, 300f, false, p)
            cv.drawLine(cx, cy - r * 1.05f, cx, cy - r * 0.05f, p)
        } else {
            cv.drawCircle(cx, cy, r, p)
            cv.drawLine(cx, cy, cx, cy - r * 0.62f, p)
            cv.drawLine(cx, cy, cx + r * 0.46f, cy, p)
        }
    }
    companion object { const val POWER = 0; const val CLOCK = 1 }
}
