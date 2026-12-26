package com.mb.tvlauncher

import android.Manifest
import android.annotation.SuppressLint
import android.annotation.TargetApi
import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.wifi.ScanResult
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

@SuppressLint("MissingPermission", "SetTextI18n") // Bluetooth operations have a guarded permission flow; UI strings are currently English-only.
class SettingsActivity : Activity() {
    // Same look on 1080p and 4K screens (see DisplayScale).
    override fun attachBaseContext(newBase: android.content.Context) { super.attachBaseContext(Profiles.wrap(DisplayScale.wrap(newBase))) }


    private lateinit var iconBox: FrameLayout
    private var iconPx = 0   // normal size of the big icon on the left; the Control Center page makes it wider for its preview
    private lateinit var leftTitle: TextView
    private lateinit var leftSub: TextView
    private lateinit var list: LinearLayout
    private lateinit var listScroll: ScrollView
    private lateinit var themeOverlay: View
    private lateinit var settingsHeader: TextView
    private var resumedBefore = false
    private lateinit var wallpaper: WallpaperView
    private var page = "main"
    private var lastMainIndex = 0
    private var direct = false
    private val handler = Handler(Looper.getMainLooper())
    private val wm by lazy { applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager }
    private val bt: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
    private val found = LinkedHashMap<String, BluetoothDevice>()

    // Keep every settings page on the same palette as the selected launcher appearance.
    private val darkMode get() = LauncherAppearance.isDark(this)
    private val rowColor get() = if (darkMode) 0xE5262D38.toInt() else 0x99FFFFFF.toInt()
    private val rowTitleColor get() = if (darkMode) 0xFFF1F3F7.toInt() else 0xFF1D2430.toInt()
    private val rowSubtitleColor get() = if (darkMode) 0xFFABB4C2.toInt() else 0xFF6B7585.toInt()
    private val rowArrowColor get() = if (darkMode) 0xFF929CAA.toInt() else 0xFF8A93A6.toInt()

    // Use Android's matching dialog palette so pickers follow the same Light/Dark selection as rows.
    private fun themedAlertDialog() = AlertDialog.Builder(
        this,
        if (darkMode) AlertDialog.THEME_DEVICE_DEFAULT_DARK else AlertDialog.THEME_DEVICE_DEFAULT_LIGHT
    )

    // Build a quiet tinted glass layer that keeps the wallpaper visible in both appearances.
    private fun settingsGlass() = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        if (darkMode) intArrayOf(0xDB171D28.toInt(), 0xD90B1018.toInt())
        else intArrayOf(0xDBEAF1FA.toInt(), 0xDDF7F9FC.toInt())
    )

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (i.action == BluetoothDevice.ACTION_FOUND) {
                val d = i.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                if (d != null && !runCatching { d.name }.getOrNull().isNullOrBlank()) found[d.address] = d
            }
            handler.removeCallbacks(refresh)
            handler.postDelayed(refresh, 600)
        }
    }
    private val refresh = Runnable {
        val keep = currentFocus?.let { list.indexOfChild(it) } ?: 0
        when (page) {
            "wifi" -> showWifi(keep)
            "bt" -> showBluetooth(keep)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SystemBar.apply(this)

        val root = FrameLayout(this)
        wallpaper = WallpaperView(this)
        root.addView(wallpaper, FrameLayout.LayoutParams(-1, -1))
        themeOverlay = View(this).apply { background = settingsGlass() }
        root.addView(themeOverlay, FrameLayout.LayoutParams(-1, -1))

        // Portrait: the title block sits on top and the list fills the rest. Landscape: title block left, list right.
        val portrait = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT
        val content = LinearLayout(this).apply {
            orientation = if (portrait) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            if (portrait) setPadding(dp(24), dp(24), dp(24), dp(16)) else setPadding(dp(64), dp(48), dp(64), dp(32))
        }
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        iconBox = FrameLayout(this)
        leftTitle = TextView(this).apply { setTextColor(rowTitleColor); textSize = 30f; gravity = Gravity.CENTER; setPadding(0, dp(24), 0, 0) }
        leftSub = TextView(this).apply { setTextColor(rowSubtitleColor); textSize = 18f; gravity = Gravity.CENTER; setPadding(dp(16), dp(8), dp(16), 0) }
        val iconSize = if (portrait) dp(90) else dp(180)
        iconPx = iconSize
        left.addView(iconBox, LinearLayout.LayoutParams(iconSize, iconSize).apply { topMargin = if (portrait) dp(0) else dp(70) })
        left.addView(leftTitle, LinearLayout.LayoutParams(-1, -2))
        left.addView(leftSub, LinearLayout.LayoutParams(-1, -2))
        content.addView(left, if (portrait) LinearLayout.LayoutParams(-1, -2) else LinearLayout.LayoutParams(0, -1, 4f))

        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; clipChildren = false; clipToPadding = false; setPadding(dp(8), dp(40), dp(8), dp(80)) }
        listScroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false; clipChildren = false; clipToPadding = false; isVerticalFadingEdgeEnabled = true; setFadingEdgeLength(dp(48)) }
        listScroll.addView(list)
        content.addView(listScroll, if (portrait) LinearLayout.LayoutParams(-1, 0, 1f) else LinearLayout.LayoutParams(0, -1, 6f))
        root.addView(content, FrameLayout.LayoutParams(-1, -1))
        // The reference design puts a small grey Settings title in the middle at the top.
        settingsHeader = TextView(this).apply {
            text = "Settings"
            setTextColor(if (darkMode) 0xFFBCC5D4.toInt() else 0xFF7C8699.toInt())
            textSize = 22f
            gravity = Gravity.CENTER
        }
        root.addView(settingsHeader, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply { topMargin = dp(22) })
        setContentView(root)

        val runtimePermissions = buildList {
            if (android.os.Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (android.os.Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
                add(Manifest.permission.BLUETOOTH_SCAN)
            }
        }
        if (runtimePermissions.isNotEmpty()) requestAppPermissions(runtimePermissions.toTypedArray(), 1)
        when (intent.getStringExtra("page")) {
            "wifi" -> { direct = true; showWifi(0) }
            "bt" -> { direct = true; showBluetooth(0) }
            "network" -> { direct = true; showNetwork(0) }
            "update" -> { direct = true; showUpdate(0) }
            "datetime" -> { direct = true; showDateTime(0) }
            // AirPlay is built in: open its own screen (kept so old shortcuts still work).
            "airplay" -> { startActivity(Intent(this, com.mb.airplay.MainActivity::class.java)); finish() }
            "appearance" -> showAppearance(0)
            "animations" -> { direct = true; showAnimations(0) }
            "resolution" -> { direct = true; showResolution(0) }
            "moreapps" -> { direct = true; openMoreApps() }
            else -> showMain(0)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) SystemBar.apply(this)  // keep the bottom system bar hidden (or shown) as chosen
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1 || requestCode == 2) {
            when (page) {
                "bt" -> showBluetooth(0)
                "wifi" -> showWifi(0)
                "main" -> showMain(lastMainIndex)
            }
        }
    }

    @TargetApi(23)
    private fun requestAppPermissions(permissions: Array<String>, requestCode: Int) {
        requestPermissions(permissions, requestCode)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) { super.onActivityResult(requestCode, resultCode, data); ProfileUi.onResult(requestCode, resultCode, data) }

    override fun onResume() {
        // Back from the permission screen: finish what the user chose in Sound effects.
        if (Tick.canChangeSystem(this)) Tick.applySystem(this, Tick.mode(this))
        Resolution.apply(this)   // ask for the best (or chosen) screen mode

        super.onResume()
        val f = IntentFilter().apply {
            addAction(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
            addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
        }
        // System broadcasts only; Android 13+ wants the export flag spelled out.
        if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, f, Context.RECEIVER_EXPORTED) else registerReceiver(receiver, f)
        // Numbers on the main list (free storage) and the Storage page must never be out of date.
        PowerService.lastResult?.let { LToast.show(this, it); PowerService.lastResult = null }
        if (page == "appsizes" && resumedBefore) showAppSizes(currentFocus?.let { focusIndexOf(it) }?.takeIf { it >= 0 } ?: 0)
        if (page == "moreapps" && resumedBefore) showMoreApps(currentFocus?.let { focusIndexOf(it) }?.takeIf { it >= 0 } ?: 0)
        if (page == "main" && resumedBefore) showMain(currentFocus?.let { focusIndexOf(it) }?.takeIf { it >= 0 } ?: lastMainIndex)
        resumedBefore = true
        handler.removeCallbacks(storageLive)
        handler.postDelayed(storageLive, 4000)
    }

    override fun onPause() {
        SystemBar.stop()
        handler.removeCallbacks(storageLive)
        runCatching { unregisterReceiver(receiver) }
        runCatching { bt?.cancelDiscovery() }
        super.onPause()
    }

    @Deprecated("Back goes up one level")
    override fun onBackPressed() {
        if (direct) { finish(); return }
        when (page) {
            "main" -> finish()
            "wallpaper", "favs" -> showHomeScreen(0)
            "storage", "boost" -> showGeneral(0)
            "appsizes" -> showStorage(3)
            "network" -> showWifi(0)
            else -> showMain(lastMainIndex)
        }
    }

    private fun blend(a: Int, b: Int, t: Float): Int {
        fun ch(s: Int) = (((a shr s) and 255) * (1 - t) + ((b shr s) and 255) * t).toInt()
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
    private fun accentFor(title: String): Int? {
        val t = title.lowercase()
        return when {
            t.contains("network") || t.contains("wi-fi") || t.contains("bluetooth") || t.contains("airplay") -> 0xFF2F7DE1.toInt()
            t.contains("home screen") || t.contains("icon size") || t.contains("favorite") || t.contains("start-up") -> 0xFF5B5FC7.toInt()
            t.contains("wallpaper") || t.contains("slideshow") || t.contains("change every") || t.contains("motion") -> 0xFF1F9BB5.toInt()
            t.contains("appearance") -> 0xFF8A5BD0.toInt()
            t.contains("control center") || t.contains("top bar") -> 0xFF5C7AA8.toInt()
            t.contains("sound") -> 0xFFD0587A.toInt()
            t.contains("date") || t.contains("time") || t.contains("clock") -> 0xFFE0903A.toInt()
            t.contains("storage") || t.contains("speed") || t.contains("animation") -> 0xFF3FA66B.toInt()
            t.contains("software") || t.contains("update") -> 0xFF2FA89A.toInt()
            t.contains("system") -> 0xFF7C8594.toInt()
            else -> null
        }
    }

    private fun setLeft(title: String, sub: String, kind: Int = -1, color: Int = 0xFF3A6FF7.toInt()) {
        // Back to the normal square icon (the Control Center page uses a wider preview).
        (iconBox.layoutParams as? LinearLayout.LayoutParams)?.let { if (it.width != iconPx || it.height != iconPx) { it.width = iconPx; it.height = iconPx; iconBox.layoutParams = it } }
        leftTitle.text = title
        leftSub.text = sub
        leftTitle.setTextColor(rowTitleColor)
        leftSub.setTextColor(rowSubtitleColor)
        iconBox.removeAllViews()
        // One calm colour for every Settings icon.
        val base = if (darkMode) 0xFF28313F.toInt() else 0xFF8B9BB5.toInt()
        iconBox.background = GradientDrawable().apply { cornerRadius = dp(44).toFloat(); setColor(base) }
        if (kind >= 0) {
            iconBox.addView(StatusIcon(this, kind), FrameLayout.LayoutParams(minOf(dp(100), iconBox.layoutParams?.width ?: dp(100)), minOf(dp(100), iconBox.layoutParams?.width ?: dp(100)), Gravity.CENTER))
        } else {
            // No icon was given: pick a drawn icon that matches the page (never just a letter).
            val t = title.lowercase()
            val g = when {
                t.contains("home screen") -> GlyphView.HOME
                t.contains("icon size") || t.contains("more apps") -> GlyphView.GRID
                t.contains("favorite") -> GlyphView.STAR
                t.contains("picture") || t.contains("wallpaper") || t.contains("change every") || t.contains("motion") -> GlyphView.IMAGE
                (t.contains("date") && !t.contains("update")) || t.contains("time") || t.contains("clock") -> GlyphView.CLOCK
                t.contains("storage") -> GlyphView.STORAGE
                t.contains("speed") || t.contains("animation") -> GlyphView.BOLT
                else -> -1
            }
            val k2 = when {
                t.contains("sound") || t.contains("audio") -> StatusIcon.VOLUME
                t.contains("start-up") -> StatusIcon.INPUT
                else -> StatusIcon.GEAR
            }
            val sz = dp(110)
            if (g >= 0) iconBox.addView(GlyphView(this, g), FrameLayout.LayoutParams(sz, sz, Gravity.CENTER))
            else iconBox.addView(StatusIcon(this, k2), FrameLayout.LayoutParams(dp(100), dp(100), Gravity.CENTER))
        }
    }

    // value: a short grey text on the right of a one-line row (like the reference design). sub: a second line under the title.
    private fun row(title: String, sub: String? = null, onFocus: (() -> Unit)? = null, compact: Boolean = false, value: String? = null, badge: Boolean = false, onClick: () -> Unit): View {
        // Every page gets the same compact one-line row, whatever way the page was written:
        //  - "Name: value" in the title is split into the name (left) and the value (right, grey);
        //  - a short second line becomes the value on the right;
        //  - a long second line moves to the description in the left panel (shown while the row is selected).
        var title = title; var value = value; var sub = sub
        if (!compact) {
            if (value == null) {
                val i = title.indexOf(": ")
                if (i in 1..32 && title.indexOf(": ", i + 2) < 0 && i + 2 < title.length) { value = title.substring(i + 2); title = title.substring(0, i) }
            }
            if (!sub.isNullOrBlank() && value == null && sub.length <= 28) { value = sub; sub = null }
        }
        val desc = if (!compact && !sub.isNullOrBlank()) sub else null
        if (!compact) sub = null
        val focusCb: (() -> Unit)? = if (desc == null) onFocus else ({
            onFocus?.invoke()
            if (onFocus == null) setLeft(title, desc)
            else if (!leftSub.text.toString().contains(desc)) leftSub.text = (leftSub.text.toString() + "\n" + desc).trim()
        })
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val verticalPadding = dp(if (compact) 4 else 7)
            setPadding(dp(18), verticalPadding, dp(14), verticalPadding)
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(rowColor) }
            isFocusable = true
            isClickable = true
            isFocusableInTouchMode = true
            setOnHoverListener { x, e ->
                if (e.action == android.view.MotionEvent.ACTION_HOVER_ENTER && !x.hasFocus()) x.requestFocus()
                false
            }
        }
        val t = TextView(this).apply { text = title; setTextColor(rowTitleColor); textSize = 17f; maxLines = 1; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(t)
        var s: TextView? = null
        if (!sub.isNullOrBlank()) {
            s = TextView(this).apply { text = sub; setTextColor(rowSubtitleColor); textSize = 12f; maxLines = 1 }
            col.addView(s)
        }
        box.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        var valueView: TextView? = null
        if (!value.isNullOrBlank()) {
            valueView = TextView(this).apply {
                text = value; setTextColor(rowSubtitleColor); textSize = 14f; maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END; maxWidth = dp(330); gravity = Gravity.END
            }
            box.addView(valueView, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(10) })
        }
        // A red dot before the arrow: something here needs the user's attention (for example a software update).
        if (badge) box.addView(View(this).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFFFF3B30.toInt()) } }, LinearLayout.LayoutParams(dp(11), dp(11)).apply { marginEnd = dp(10) })
        val arrow = TextView(this).apply { text = "\u203A"; setTextColor(rowArrowColor); textSize = 22f }
        box.addView(arrow)
        box.setOnFocusChangeListener { v, has ->
            // Like reference design: the selected row is a bright white card with dark text, in dark and light mode, and it lifts with a shadow.
            (v.background as GradientDrawable).setColor(if (has) 0xFFF2F2F5.toInt() else rowColor)
            t.setTextColor(if (has) 0xFF111111.toInt() else rowTitleColor)
            s?.setTextColor(if (has) 0xFF4A4F5A.toInt() else rowSubtitleColor)
            valueView?.setTextColor(if (has) 0xFF4A4F5A.toInt() else rowSubtitleColor)
            arrow.setTextColor(if (has) 0xFF4A4F5A.toInt() else rowArrowColor)
            v.animate().scaleX(if (has) 1.03f else 1f).scaleY(if (has) 1.03f else 1f).translationZ(if (has) dp(10).toFloat() else 0f).setDuration(160).start()
            if (has) { Tick.play(this, 0); focusCb?.invoke() }
        }
        box.setOnClickListener { Tick.play(this, 1); onClick() }
        list.addView(box, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(if (compact) 3 else 4) })
        return box
    }

    // A small grey group title in the main list ("CONNECTIONS", "TV"...). It cannot be focused.
    private fun header(text: String) {
        list.addView(TextView(this).apply {
            this.text = text.uppercase(); textSize = 12f; setTextColor(rowSubtitleColor); letterSpacing = 0.1f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(20), dp(12), 0, dp(3))
        }, LinearLayout.LayoutParams(-1, -2))
    }
    // Position of a view among the focusable rows (headers do not count).
    private fun focusIndexOf(v: View): Int {
        var n = 0
        for (i in 0 until list.childCount) { val c = list.getChildAt(i); if (c === v) return n; if (c.isFocusable) n++ }
        return -1
    }

    private fun startPage(name: String) {
        page = name
        // Reclaim most of the screen height on the wallpaper page so all photo choices fit together.
        val compact = name == "wallpaper"
        list.setPadding(dp(8), dp(if (compact) 8 else 40), dp(8), dp(if (compact) 12 else 80))
        list.removeAllViews()
    }

    // Focus the index-th selectable row (group titles do not count). The first row also scrolls the page back to the top.
    private fun focusAt(index: Int) {
        val rows = (0 until list.childCount).map { list.getChildAt(it) }.filter { it.isFocusable }
        val target = rows.getOrNull(index.coerceIn(0, maxOf(0, rows.size - 1))) ?: return
        target.post {
            target.requestFocus()
            if (index <= 0) { var p = list.parent; while (p != null && p !is android.widget.ScrollView) p = p.parent; (p as? android.widget.ScrollView)?.scrollTo(0, 0) }
        }
    }

    private fun openSystem(action: String) {
        // Several settings apps can answer one action, which shows a "Complete action using" chooser. Pick the first one ourselves.
        val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching {
            val all = packageManager.queryIntentActivities(Intent(action), 0)
            if (all.size > 1) all.first().activityInfo.let { intent.setClassName(it.packageName, it.name) }
        }
        runCatching { startActivity(intent) }
            .onFailure { runCatching { startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    }

    // AirPlay is part of the launcher: open its own settings (name, password, connection approval).
    private fun openAirPlaySettings() {
        runCatching { startActivity(Intent(this, com.mb.airplay.SettingsActivity::class.java)) }
            .onFailure { LToast.show(this, "Could not open AirPlay settings") }
    }

    private fun currentSsid(): String {
        if (!wm.isWifiEnabled) return "Wi-Fi is off"
        val s = realSsid()
        if (s.isNotBlank()) return "Connected to $s"
        // Android hides the network name while Location is off, but the TV can still be online.
        val onWifi = runCatching { (getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager).activeNetworkInfo?.let { it.isConnected && it.type == android.net.ConnectivityManager.TYPE_WIFI } == true }.getOrDefault(false)
        return if (onWifi) "Connected" else "Not connected"
    }

    // Some firmware answers "0x" or "<unknown ssid>" when Wi-Fi is on but not connected.
    private fun realSsid(): String {
        val info = runCatching { wm.connectionInfo }.getOrNull() ?: return ""
        val s = info.ssid?.removeSurrounding("\"").orEmpty()
        if (s.isBlank() || s == "<unknown ssid>" || s == "0x" || info.networkId == -1) return ""
        return s
    }

    // Main list in four groups, one compact line per item (the value on the right, the longer description in the left pane).
    private fun showMain(focusIndex: Int) {
        startPage("main")
        val home = getSharedPreferences("home", Context.MODE_PRIVATE)
        val canReadBt = android.os.Build.VERSION.SDK_INT < 31 || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        val btState = if (bt == null) "Not available" else if (!canReadBt) "Permission needed" else if (bt.isEnabled) "On" else "Off"
        lastFree = dataSpace().free
        val net = networks()
        val netSummary = if (net.isEmpty()) "Not connected" else net.joinToString("  \u00B7  ") { "${it.kind} ${it.ip ?: ""}".trim() }
        val h24 = home.getBoolean("clock24", false)
        val tickOn = Tick.enabled(this)
        val storage = storageSummary()
        val ver = UpdateChecker.currentVersion(this)
        val autoOn = UpdateChecker.autoOn(this)

        header("Connections")
        row("Network", onFocus = { setLeft("Network", netSummary, StatusIcon.WIFI) }, value = netSummary) { lastMainIndex = 0; showWifi(0) }
        row("Bluetooth", onFocus = { setLeft("Bluetooth", "Remotes, headphones and game controllers", StatusIcon.BLUETOOTH) }, value = btState) { lastMainIndex = 1; showBluetooth(0) }
        row("AirPlay", onFocus = { setLeft("AirPlay", "Switch it on or off, TV name, password and connection approval for iPhone and Mac", StatusIcon.AIRPLAY) }, value = if (com.mb.airplay.Prefs.enabled(this)) "On" else "Off") { openAirPlaySettings() }

        header("Personalise")
        row("Profiles", onFocus = { setLeft("Profiles", "Give each person on this TV their own home screen. Switch from the Control Center, and link a Google account to each profile.", StatusIcon.GEAR) }, value = Profiles.current(this).name) { lastMainIndex = 3; ProfileUi.showSwitcher(this) }
        row("Home screen", onFocus = { setLeft("Home screen", "Icon size, favorite apps, start-up input and wallpaper") }) { lastMainIndex = 4; showHomeScreen(0) }
        row("Appearance", onFocus = { setLeft("Appearance", "Light or dark look for the launcher", StatusIcon.GEAR) }, value = if (darkMode) "Dark" else "Light") { lastMainIndex = 5; showAppearance(0) }
        row("Control Center", onFocus = { setLeft("Control Center", "Choose the tiles and buttons in the panel", StatusIcon.CONTROL_CENTER) }) { lastMainIndex = 6; showControlCenterSettings(0) }
        row("Top bar", onFocus = { setLeft("Top bar", "Show or hide the buttons at the top of the home screen", StatusIcon.CONTROL_CENTER) }) { lastMainIndex = 7; showTopBar(0) }

        row("Animations", onFocus = { setLeft("Animations", "Moving wallpaper, StandBy screen and panel animations. Turn them off, slow them down or choose your own.", StatusIcon.GEAR) }, value = LiveScene.label(getSharedPreferences("home", Context.MODE_PRIVATE).getString("anim_scene", "") ?: "")) { lastMainIndex = 8; showAnimations(0) }

        header("TV")
        row("Sound", onFocus = { setLeft("Sound", "Sound effects: " + Tick.modeName(Tick.mode(this))) }, value = if (tickOn) Tick.modeName(Tick.mode(this)) else "Off") { lastMainIndex = 9; showSound(0) }
        row("Date and time", onFocus = { setLeft("Date and time", if (h24) "24-hour clock" else "12-hour clock") }, value = if (h24) "24-hour" else "12-hour") { lastMainIndex = 10; showDateTime(0) }
        row("Storage and speed", onFocus = { setLeft("Storage and speed", storage) }, value = storage) { lastMainIndex = 11; showGeneral(0) }
        row("System", onFocus = { setLeft("System", "Display, apps, language, accessibility and more") }) { lastMainIndex = 12; showSystem(0) }

        header("Apps")
        val more = com.mb.airplay.MoreApps.summary(this)
        row("More apps", onFocus = { setLeft("More apps", "Free apps by the same maker: " + com.mb.airplay.MoreApps.others(this).joinToString(", ") { it.name } + ". Download, open, update or uninstall them here.") }, value = more) { lastMainIndex = 13; openMoreApps() }

        header("About")
        row("About this TV", onFocus = { setLeft("About this TV", "Launcher version, Android version, storage and how long the TV has been on", StatusIcon.GEAR) }, value = "Android " + android.os.Build.VERSION.RELEASE) { lastMainIndex = 14; showAbout(0) }
        row("Software update", onFocus = { setLeft("Software update", "Version $ver \u00B7 automatic check " + if (autoOn) "on" else "off") }, value = if (UpdateChecker.pending(this) != null) "Update available" else "Version $ver", badge = UpdateChecker.pending(this) != null) { lastMainIndex = 15; showUpdate(0) }
        focusAt(focusIndex)
    }

    // Control Center: choose which tiles and round buttons the panel shows (Power Off and the network tile always stay).
    // Every option is an on/off switch; the left side shows a small live copy of the panel.
    private val ccItems = listOf(
        Triple("sound", "Sound settings", "Tile with sound and display shortcuts"),
        Triple("bluetooth", "Bluetooth", "Tile that shows Bluetooth and opens it"),
        Triple("sleep", "Sleep Timer", "Tile to set the TV to sleep later"),
        Triple("input", "TV Input", "Round button for HDMI and TV inputs"),
        Triple("datetime", "Date and time", "Round button for the clock settings"),
        Triple("accessibility", "Accessibility", "Round button for accessibility"),
        Triple("apps", "Search", "Round button that opens Spotlight search"),
        Triple("airplay", "AirPlay", "Round button for the AirPlay screen"),
        Triple("recents", "Recent apps", "Round button to see and close recent apps"),
        Triple("standby", "StandBy", "Round button for the big clock screen"),
        Triple("profile", "Profile", "Tile to switch between the people who use this TV")
    )

    // Shortcuts the user added (line: id TAB label TAB S|A TAB action or package).
    private fun customLines(home: android.content.SharedPreferences) = (home.getString("cc_custom", "") ?: "").split("\n").filter { it.split("\t").size >= 4 }

    // An on/off row with a switch, like the Control Center page.
    private fun switchRow(label: String, desc: String, on: Boolean, kind: Int = -1, onChange: (Boolean) -> Unit): View {
        val box = row(label, null, { setLeft(label, desc, kind) }) { }
        var state = on
        val pill = SwitchPill(this, on)
        (box as LinearLayout).removeViewAt(box.childCount - 1)
        box.addView(pill, LinearLayout.LayoutParams(-2, -2))
        val prev = box.onFocusChangeListener
        box.setOnFocusChangeListener { v, has -> prev?.onFocusChange(v, has); pill.focused = has }
        box.setOnClickListener { Tick.play(this, 1); state = !state; pill.on = state; onChange(state) }
        return box
    }

    // Settings > Top bar: show or hide each button at the top of the home screen (the Settings gear always stays).
    private fun showTopBar(focusIndex: Int) {
        startPage("topbar")
        val home = getSharedPreferences("home", Context.MODE_PRIVATE)
        val hidden = (home.getString("top_hidden", "") ?: "").split(',').filter { it.isNotEmpty() }.toMutableSet()
        fun item(key: String, label: String, desc: String, kind: Int) =
            switchRow(label, desc, key !in hidden, kind) { on ->
                if (on) hidden.remove(key) else hidden.add(key)
                home.edit().putString("top_hidden", hidden.joinToString(",")).apply()
            }
        item("input", "TV Input", "The Input button (shown only on a TV that has inputs)", StatusIcon.INPUT)
        item("network", "Network", "An icon showing Wi-Fi or the Ethernet cable", StatusIcon.WIFI)
        item("profile", "Profile", "Your picture: opens the profile switcher", -1)
        item("recents", "Recent apps", "See the apps you used lately and close them", StatusIcon.RECENTS)
        item("clock", "Clock", "The time (opens Date and time)", -1)
        item("cc", "Control Center", "The button that opens the Control Center", StatusIcon.CONTROL_CENTER)
        row("Show everything again", null, { setLeft("Top bar", "Brings back every button.", StatusIcon.CONTROL_CENTER) }) {
            home.edit().remove("top_hidden").apply(); showTopBar(0)
        }
        focusAt(focusIndex)
    }

    // Choices for "Add a shortcut": Android settings screens and installed apps.
    private val settingChoices = listOf(
        "Display" to Settings.ACTION_DISPLAY_SETTINGS, "Apps" to Settings.ACTION_APPLICATION_SETTINGS,
        "Language" to Settings.ACTION_LOCALE_SETTINGS, "Wi-Fi (TV screen)" to Settings.ACTION_WIFI_SETTINGS,
        "Bluetooth (TV screen)" to Settings.ACTION_BLUETOOTH_SETTINGS, "Sound (TV screen)" to Settings.ACTION_SOUND_SETTINGS,
        "Storage" to Settings.ACTION_INTERNAL_STORAGE_SETTINGS, "Location" to Settings.ACTION_LOCATION_SOURCE_SETTINGS,
        "Network" to Settings.ACTION_WIRELESS_SETTINGS, "Developer options" to Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
        "Usage access" to Settings.ACTION_USAGE_ACCESS_SETTINGS, "Privacy" to Settings.ACTION_PRIVACY_SETTINGS,
        "All settings" to Settings.ACTION_SETTINGS
    )

    private fun addShortcut(home: android.content.SharedPreferences) {
        fun save(label: String, type: String, target: String) {
            val lines = customLines(home).toMutableList()
            lines.add(listOf(System.currentTimeMillis().toString(), label.replace('\t', ' ').replace('\n', ' '), type, target).joinToString("\t"))
            home.edit().putString("cc_custom", lines.joinToString("\n")).apply()
            showControlCenterSettings(ccItems.size + lines.size - 1)
        }
        com.mb.airplay.TvDialog(this, "Add a shortcut", "A new round button in the Control Center. What should it open?")
            .items(listOf("An Android setting", "An app")) { w ->
                if (w == 0) com.mb.airplay.TvDialog(this, "Android setting")
                    .items(settingChoices.map { it.first }) { i -> save(settingChoices[i].first, "S", settingChoices[i].second) }.button("Cancel").show()
                else {
                    val apps = (home.getString("applist", "") ?: "").split("\n").mapNotNull { l -> l.split("\t").takeIf { it.size >= 2 }?.let { it[0] to it[1] } }
                    if (apps.isEmpty()) LToast.show(this, "Open the home screen once, then try again")
                    else com.mb.airplay.TvDialog(this, "App")
                        .items(apps.map { it.second }) { i -> save(apps[i].second, "A", apps[i].first) }.button("Cancel").show()
                }
            }.button("Cancel").show()
    }

    private fun showControlCenterSettings(focusIndex: Int) {
        startPage("controlcenter")
        val home = getSharedPreferences("home", Context.MODE_PRIVATE)
        val hidden = (home.getString("cc_hidden", "") ?: "").split(',').filter { it.isNotEmpty() }.toMutableSet()
        fun save() = home.edit().putString("cc_hidden", hidden.joinToString(",")).apply()

        // Wide left area with the miniature panel.
        (iconBox.layoutParams as? LinearLayout.LayoutParams)?.let { it.width = dp(310); it.height = dp(158); iconBox.layoutParams = it }
        iconBox.removeAllViews()
        iconBox.background = null
        val preview = CcPreview(this, hidden)
        preview.extra = customLines(home).map { l -> l.split("\t").let { "c:" + it[0] to it[1] } }
        iconBox.addView(preview, FrameLayout.LayoutParams(-1, -1))
        fun setTexts(title: String, sub: String) {
            leftTitle.text = title; leftSub.text = sub
            leftTitle.setTextColor(rowTitleColor); leftSub.setTextColor(rowSubtitleColor)
        }
        setTexts("Control Center", "Choose what the panel shows. Power Off and the network tile are always there.")

        val pills = ArrayList<SwitchPill>()
        (ccItems + customLines(home).map { l -> l.split("\t").let { Triple("c:" + it[0], it[1], "A shortcut you added") } }).forEach { (key, label, what) ->
            val on = key !in hidden
            val box = row(label, null, { preview.focus = key; preview.invalidate(); setTexts(label, what) }) { }
            // Swap the arrow for a switch.
            val pill = SwitchPill(this, on)
            box.let { it as LinearLayout }.removeViewAt(box.let { it as LinearLayout }.childCount - 1)
            (box as LinearLayout).addView(pill, LinearLayout.LayoutParams(-2, -2))
            pills.add(pill)
            val prev = box.onFocusChangeListener
            box.setOnFocusChangeListener { v, has -> prev?.onFocusChange(v, has); pill.focused = has }
            box.setOnClickListener {
                Tick.play(this, 1)
                if (key in hidden) hidden.remove(key) else hidden.add(key)
                save()
                pill.on = key !in hidden
                preview.invalidate()
            }
        }
        row("Add a shortcut", null, { preview.focus = null; preview.invalidate(); setTexts("Add a shortcut", "Add your own round button: an Android setting or an app.") }) { addShortcut(home) }
        if (customLines(home).isNotEmpty()) row("Remove a shortcut", null, { preview.focus = null; preview.invalidate(); setTexts("Remove a shortcut", "Delete a button you added.") }) {
            val lines = customLines(home)
            com.mb.airplay.TvDialog(this, "Remove a shortcut")
                .items(lines.map { it.split("\t")[1] }) { i ->
                    home.edit().putString("cc_custom", lines.filterIndexed { j, _ -> j != i }.joinToString("\n")).apply()
                    showControlCenterSettings(0)
                }.button("Cancel").show()
        }
        row("Show everything again", null, { preview.focus = null; preview.invalidate(); setTexts("Show everything", "Brings back every tile and button.") }) {
            hidden.clear(); save()
            pills.forEach { it.on = true }
            preview.invalidate()
        }
        focusAt(focusIndex)
    }

    // About this TV: versions, storage, memory and how long the TV has been on. Refreshes itself when the minute changes.
    private var aboutSig = ""
    private fun runningText(): String {
        val mins = (android.os.SystemClock.elapsedRealtime() / 60000).toInt()
        val d = mins / 1440; val h = (mins % 1440) / 60; val m = mins % 60
        return if (d > 0) "${d} d ${h} h ${m} min" else if (h > 0) "${h} h ${m} min" else "${m} min"
    }
    private fun deviceName(): String =
        getSharedPreferences("home", Context.MODE_PRIVATE).getString("device_name_local", null)
            ?: runCatching { Settings.Global.getString(contentResolver, "device_name") }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: android.os.Build.MODEL

    // Renames the TV: tries Android\u2019s own device name (and the Bluetooth name); if Android does not allow that, the name is kept in the launcher.
    private fun renameDevice() {
        val d = com.mb.airplay.TvDialog(this, "Name of this TV", "How this Android TV box is called (for example in Bluetooth and on your network).").withInput(deviceName(), "For example Living Room TV")
        d.button("Save", primary = true) {
            val v = d.text().trim().take(40)
            if (v.isEmpty()) { LToast.show(this, "The name cannot be empty"); return@button }
            val sys = runCatching { Settings.Global.putString(contentResolver, "device_name", v) }.getOrDefault(false)
            runCatching { Settings.Secure.putString(contentResolver, "bluetooth_name", v) }
            runCatching { bt?.name = v }
            getSharedPreferences("home", Context.MODE_PRIVATE).edit().putString("device_name_local", v).apply()
            LToast.show(this, if (sys) "Renamed to $v" else "Saved as $v in the launcher. Android keeps its own name until it allows the change.")
            showAbout(0)
        }.button("Cancel").show()
    }

    private fun showAbout(focusIndex: Int) {
        startPage("about")
        val pi = runCatching { packageManager.getPackageInfo(packageName, 0) }.getOrNull()
        @Suppress("DEPRECATION")
        val build = pi?.let { if (android.os.Build.VERSION.SDK_INT >= 28) it.longVersionCode else it.versionCode.toLong() } ?: 0L
        val flavor = if (pi?.versionName?.contains("legacy", true) == true) "legacy" else "modern"
        val ver = (pi?.versionName ?: "").substringBefore("-")
        val mi = ActivityManager.MemoryInfo()
        (getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mi)
        val clock24 = getSharedPreferences("home", Context.MODE_PRIVATE).getBoolean("clock24", false)
        val started = java.text.SimpleDateFormat(if (clock24) "d MMM, HH:mm" else "d MMM, h:mm a", Locale.getDefault())
            .format(java.util.Date(System.currentTimeMillis() - android.os.SystemClock.elapsedRealtime()))
        val running = runningText()
        aboutSig = running
        fun info(title: String, value: String, desc: String) = row(title, null, { setLeft(title, desc, StatusIcon.GEAR) }, value = value) { }
        val dm = resources.displayMetrics
        val net = networks().joinToString("  \u00B7  ") { "${it.kind} ${it.ip ?: ""}".trim() }.ifEmpty { "Not connected" }
        header("This TV")
        row("Name", null, { setLeft("Name", "${deviceName()}\nPress OK to rename this TV", StatusIcon.GEAR) }, value = deviceName()) { renameDevice() }
        info("Model", (android.os.Build.MANUFACTURER.replaceFirstChar { it.uppercase() } + " " + android.os.Build.MODEL).trim(), "The TV box model")
        info("Product", android.os.Build.PRODUCT + "  \u00B7  " + android.os.Build.DEVICE, "Product and device code names")
        info("Hardware", android.os.Build.HARDWARE + if (android.os.Build.BOARD.isNotBlank()) "  \u00B7  " + android.os.Build.BOARD else "", "Chip platform and board")
        info("Processor", (if (android.os.Build.VERSION.SDK_INT >= 21) android.os.Build.SUPPORTED_ABIS.joinToString(", ") else android.os.Build.CPU_ABI) + "  \u00B7  ${Runtime.getRuntime().availableProcessors()} cores", "CPU type and number of cores")
        info("Screen", "${dm.widthPixels} x ${dm.heightPixels}  \u00B7  ${dm.densityDpi} dpi", "The screen size the launcher sees")
        header("Software")
        info("Android version", "Android ${android.os.Build.VERSION.RELEASE}  (API ${android.os.Build.VERSION.SDK_INT})", "The operating system of this TV box")
        if (android.os.Build.VERSION.SDK_INT >= 23) info("Security patch", android.os.Build.VERSION.SECURITY_PATCH, "Date of the last Android security update")
        info("Build number", android.os.Build.DISPLAY, "The firmware build of the TV box")
        info("Built on", java.text.SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(java.util.Date(android.os.Build.TIME)), "When this firmware was built")
        info("Kernel", (System.getProperty("os.version") ?: "unknown"), "The Linux kernel version")
        info("Launcher", "$ver  \u00B7  build $build  \u00B7  $flavor", "Apple TV Home version, build number and which edition is installed")
        row("System update (Android)", null, { setLeft("System update", "Open Android\u2019s own software update screen", StatusIcon.GEAR) }) { openSystem("android.settings.SYSTEM_UPDATE_SETTINGS") }
        row("Android\u2019s own About page", null, { setLeft("About (Android)", "Open the About screen of the Android box itself", StatusIcon.GEAR) }) { openSystem(Settings.ACTION_DEVICE_INFO_SETTINGS) }
        header("Storage and memory")
        val st = storageSummary()
        row("Storage", null, { setLeft("Storage", st, StatusIcon.GEAR) }, value = st) { showStorage(0) }
        val mem = "${size(mi.availMem)} free of ${size(mi.totalMem)}"
        info("Memory (RAM)", mem, "Free memory right now and the total of the TV box")
        header("Network")
        info("Connection", net, "How the TV is connected right now")
        header("Time")
        info("Running for", running, "How long the TV has been on since it was last started")
        info("Started", started, "When the TV was last started")
        info("Time zone", java.util.TimeZone.getDefault().id, "The time zone of the TV")
        info("Language", Locale.getDefault().displayName, "The language of the TV")
        focusAt(focusIndex)
    }

    // Storage > Apps and app data: every installed app with its size, data and cache (largest first). OK opens its app info.
    private class AppSize(val pkg: String, val label: String, val code: Long, val data: Long, val cache: Long, val exact: Boolean, val enabled: Boolean, val system: Boolean, var icon: android.graphics.drawable.Drawable? = null)

    // The app menu. Android keeps Force stop, Clear data and Disable on its own App info screen and an app cannot press them for
    // another app, so those are done by the helper (accessibility) service, which presses the button on that screen for you.
    private fun manageApp(a: AppSize) {
        val home = getSharedPreferences("home", Context.MODE_PRIVATE)
        val isHidden = a.pkg in (home.getStringSet("hidden", emptySet()) ?: emptySet())
        val info = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + a.pkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val labels = ArrayList<String>(); val actions = ArrayList<() -> Unit>()
        fun helper(job: String, confirmTitle: String? = null, confirmText: String? = null, confirmButton: String = "Continue") {
            val go = {
                if (!PowerService.isOn()) com.mb.airplay.TvDialog(this, "Turn on the helper", "To press this button for you, switch on \"Apple TV Home Sleep\" in Accessibility. It only does this right after you choose the action here.")
                    .button("Open Accessibility", primary = true) { openSystem(Settings.ACTION_ACCESSIBILITY_SETTINGS) }.button("Cancel").show()
                else { PowerService.start(job); runCatching { startActivity(info) } }
            }
            if (confirmTitle == null) go() else com.mb.airplay.TvDialog(this, confirmTitle, confirmText).button(confirmButton, primary = true) { go() }.button("Cancel").show()
        }
        labels.add("Open app info"); actions.add { runCatching { startActivity(info) } }
        labels.add("Force stop"); actions.add { helper("force_stop") }
        labels.add("Clear cache"); actions.add { helper("clear_cache") }
        labels.add("Clear data"); actions.add { helper("clear_data", "Clear the data of ${a.label}?", "Its settings, logins and saved items inside the app are deleted.", "Clear data") }
        if (a.system) {
            labels.add(if (a.enabled) "Disable app" else "Enable app")
            actions.add { if (a.enabled) helper("disable", "Disable ${a.label}?", "The app stops running and disappears from the home screen until you enable it again.", "Disable") else helper("enable") }
        }
        labels.add(if (isHidden) "Show on the home screen" else "Hide from the home screen")
        actions.add {
            val h = HashSet(home.getStringSet("hidden", emptySet()) ?: emptySet())
            if (isHidden) h.remove(a.pkg) else h.add(a.pkg)
            home.edit().putStringSet("hidden", h).apply()
            LToast.show(this, if (isHidden) a.label + " is shown on the home screen" else a.label + " is hidden from the home screen")
        }
        if (!a.system) {
            labels.add("Uninstall")
            actions.add { runCatching { startActivity(Intent(Intent.ACTION_DELETE, android.net.Uri.parse("package:" + a.pkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        }
        val status = (if (a.enabled) "Enabled" else "Disabled") + (if (a.system) "  \u00B7  System app" else "  \u00B7  Downloaded app")
        val note = if (!a.system) "\nNo Disable for downloaded apps: use Hide or Uninstall." else ""
        val icon = a.icon ?: runCatching { packageManager.getApplicationIcon(a.pkg) }.getOrNull()
        com.mb.airplay.TvDialog(this, a.label, status + note)
            .withAppIcon(icon)
            .items(labels) { i -> actions[i]() }
            .button("Close").show()
    }

    private fun smallSize(b: Long) = if (b < 1_000_000L) "<1 MB" else size(b)

    @Suppress("DEPRECATION")
    private fun showAppSizes(focusIndex: Int) {
        startPage("appsizes")
        row("Measuring the apps\u2026", null, { setLeft("Apps and app data", "Measuring every app, one moment", -1, STORAGE_COLOR) }) { }
        focusAt(0)
        Thread {
            val pm = packageManager
            val ssm = if (android.os.Build.VERSION.SDK_INT >= 26) getSystemService(Context.STORAGE_STATS_SERVICE) as android.app.usage.StorageStatsManager else null
            var denied = false
            val items = ArrayList<AppSize>()
            for (ai in runCatching { pm.getInstalledApplications(0) }.getOrDefault(emptyList())) {
                val label = runCatching { pm.getApplicationLabel(ai).toString() }.getOrDefault(ai.packageName)
                var code = 0L; var data = 0L; var cache = 0L; var exact = false
                if (ssm != null) try {
                    val st = ssm.queryStatsForPackage(android.os.storage.StorageManager.UUID_DEFAULT, ai.packageName, android.os.Process.myUserHandle())
                    code = st.appBytes; data = st.dataBytes; cache = st.cacheBytes; exact = true
                } catch (e: SecurityException) { denied = true } catch (e: Exception) { }
                if (!exact) code = runCatching { java.io.File(ai.sourceDir).length() }.getOrDefault(0L)
                val sys = (ai.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0 && (ai.flags and android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
                if (code + data > 0) items.add(AppSize(ai.packageName, label, code, data, cache, exact, ai.enabled, sys))
            }
            items.sortByDescending { it.code + it.data }
            items.take(60).forEach { it.icon = runCatching { pm.getApplicationIcon(it.pkg) }.getOrNull() }
            handler.post {
                if (page != "appsizes") return@post
                startPage("appsizes")
                val total = items.sumOf { it.code + it.data }
                val summary = "${items.size} apps  \u00B7  ${size(total)}"
                row("All apps", null, { setLeft("Apps and app data", summary, -1, STORAGE_COLOR) }, value = summary) { }
                if (denied) row("Allow usage access", "See each app's data and cache", { setLeft("Usage access", "Android shows an app's data and cache size only with this permission. Without it only the app size is shown.", -1, STORAGE_COLOR) }) {
                    openSystem(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                }
                items.take(60).forEach { a ->
                    val v = (if (a.enabled) "" else "Disabled  \u00B7  ") + (if (a.exact) "App ${smallSize(a.code)}  \u00B7  Data ${smallSize(a.data)}" else "App ${smallSize(a.code)}")
                    val detail = (if (a.enabled) "Enabled" else "Disabled") + "  \u00B7  App ${smallSize(a.code)}" + (if (a.exact) "  \u00B7  Data ${smallSize(a.data)}  \u00B7  Cache ${smallSize(a.cache)}" else "") + "\nPress OK to manage: open app info, stop, hide or uninstall."
                    val appRow = row(a.label, null, { setLeft(a.label, detail, -1, STORAGE_COLOR) }, value = v) { manageApp(a) }
                    // The app's own icon in front of its name.
                    (appRow as LinearLayout).addView(android.widget.ImageView(this).apply { setImageDrawable(a.icon); scaleType = android.widget.ImageView.ScaleType.FIT_CENTER },
                        0, LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(14) })
                }
                focusAt(focusIndex)
            }
        }.start()
    }

    // Opens the More apps page and looks for newer versions in the background; the page is drawn again when one is found.
    private fun openMoreApps() {
        showMoreApps(0)
        com.mb.airplay.MoreApps.refresh(this) { redrawMoreApps() }
    }

    // Draws the More apps page again and keeps the selected row, but only while that page is open.
    private fun redrawMoreApps() {
        if (!isFinishing && page == "moreapps") showMoreApps(currentFocus?.let { focusIndexOf(it) }?.takeIf { it >= 0 } ?: 0)
    }

    // More apps: the other free apps by the same maker, each with its picture and what can be done with it (download, update, open).
    private fun showMoreApps(focusIndex: Int) {
        startPage("moreapps")
        com.mb.airplay.MoreApps.others(this).forEach { a ->
            val icon = com.mb.airplay.MoreApps.icon(this, a)
            val r = row(a.name, null, {
                setLeftApp(a.name, a.about, icon)
                iconBox.removeAllViews()   // the same picture with rounded corners
                iconBox.addView(com.mb.airplay.MoreApps.picture(this, icon), FrameLayout.LayoutParams(dp(150), dp(150), Gravity.CENTER))
            }, value = com.mb.airplay.MoreApps.stateText(this, a),
                badge = com.mb.airplay.MoreApps.state(this, a) == com.mb.airplay.MoreApps.State.UPDATE) { com.mb.airplay.MoreApps.press(this, a) { redrawMoreApps() } }
            (r as LinearLayout).addView(com.mb.airplay.MoreApps.picture(this, icon), 0, LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(14) })
        }
        focusAt(focusIndex)
    }

    // Software update: check now, switch the automatic check on or off, and bring back a skipped version.
    private object UpdateChannelHolder { fun get(c: Context) = UpdateChecker.channel(c) }

    private fun showUpdate(focusIndex: Int) {
        startPage("update")
        val ver = UpdateChecker.currentVersion(this)
        row("Check for updates now", "Installed version $ver", { setLeft("Software update", "Version $ver") }) {
            LToast.show(this, "Checking...")
            UpdateChecker.clearSkip(this)
            UpdateChecker.check(this) { info, failed ->
                if (isFinishing) return@check
                when {
                    info != null -> UpdateChecker.showPrompt(this, info)
                    failed -> LToast.show(this, "Could not check. Is the TV online?")
                    else -> LToast.show(this, "You have the newest version ($ver)")
                }
            }
        }
        val ch = UpdateChannelHolder.get(this)
        row("Update channel", UpdateChecker.channelName(ch), { setLeft("Update channel", UpdateChecker.channelName(ch) + "\nProduction: only releases that were published for everyone. Beta: also test releases, to try a new version first.") }) {
            com.mb.airplay.TvDialog(this, "Update channel", "Production = normal releases. Beta = also test releases (pre-releases) before they go to everyone.")
                .items(listOf("Production (recommended)", "Beta (test releases first)"), ch) { w -> UpdateChecker.setChannel(this, w); UpdateChecker.clearSkip(this); showUpdate(1) }
                .button("Cancel").show()
        }
        val auto = UpdateChecker.autoOn(this)
        row("Automatic check: " + if (auto) "On" else "Off", "Show a pop-up when a new version is out. You can always skip it.", { setLeft("Automatic check", if (auto) "On" else "Off") }) {
            UpdateChecker.setAuto(this, !auto); showUpdate(2)
        }
        val skipped = UpdateChecker.skippedTag(this)
        if (skipped.isNotEmpty()) row("Skipped version: $skipped", "Press OK to be asked about it again", { setLeft("Skipped version", skipped) }) {
            UpdateChecker.clearSkip(this); showUpdate(3)
        }
        focusAt(focusIndex)
    }

    // Let users choose a persistent Light or Dark palette without mixing it into wallpaper controls.
    private fun showAppearance(focusIndex: Int) {
        startPage("appearance")
        val darkSelected = darkMode
        row("Light mode", if (darkSelected) "Use the bright, frosted-glass appearance" else "Selected · bright frosted-glass appearance", {
            setLeft("Light mode", if (darkSelected) "Bright frosted-glass appearance" else "Currently selected", StatusIcon.GEAR)
        }) {
            LauncherAppearance.setDark(this, false)
            applyAppearanceChrome()
            showAppearance(0)
        }
        row("Dark mode", if (darkSelected) "Selected · dark surfaces and softly dimmed icons" else "Use dark surfaces and softly dimmed icons", {
            setLeft("Dark mode", if (darkSelected) "Currently selected" else "Dark surfaces and softly dimmed icons", StatusIcon.GEAR)
        }) {
            LauncherAppearance.setDark(this, true)
            applyAppearanceChrome()
            showAppearance(1)
        }
        // How big the pop-up cards are (name / password boxes, lists): compact, normal or large.
        val sizeNames = listOf("Compact", "Normal", "Large")
        val curSize = getSharedPreferences("home", Context.MODE_PRIVATE).getInt("dialog_size", 1)
        // How the app icons look on the home screen: glossy like the reference launcher, or flat.
        val gloss = getSharedPreferences("home", Context.MODE_PRIVATE).getBoolean("icon_gloss", true)
        row("App icon style", onFocus = { setLeft("App icon style", "Glossy gives every icon a soft shine and a bright edge, and shows YouTube with its real icon. Flat is the plain look. Icon size is not changed.", StatusIcon.GEAR) }, value = if (gloss) "Glossy" else "Flat") {
            com.mb.airplay.TvDialog(this, "App icon style")
                .items(listOf("Glossy (like the reference design)", "Flat"), if (gloss) 0 else 1) { w ->
                    getSharedPreferences("home", Context.MODE_PRIVATE).edit().putBoolean("icon_gloss", w == 0).apply()
                    showAppearance(2)
                }.button("Cancel").show()
        }
        row("Pop-up size", sizeNames[curSize.coerceIn(0, 2)], { setLeft("Pop-up size", "How big the pop-up cards and the keyboard are: " + sizeNames[curSize.coerceIn(0, 2)], StatusIcon.GEAR) }) {
            com.mb.airplay.TvDialog(this, "Pop-up size", "Name and password boxes, the keyboard and lists.")
                .items(sizeNames, curSize.coerceIn(0, 2)) { w ->
                    getSharedPreferences("home", Context.MODE_PRIVATE).edit().putInt("dialog_size", w).apply()
                    showAppearance(3)
                }.button("Cancel").show()
        }
        focusAt(focusIndex)
    }

    // Animations: everything that moves, each with its own switch, plus speed and background choices.
    private fun showAnimations(focusIndex: Int) {
        startPage("animations")
        val home = getSharedPreferences("home", Context.MODE_PRIVATE)
        val scene = home.getString("anim_scene", "") ?: ""
        val speedNames = listOf("Slow", "Normal", "Fast")
        val speed = home.getInt("anim_speed", 1).coerceIn(0, 2)
        val ccOn = home.getBoolean("anim_cc", true)
        val bg = home.getString(StandByView.PREF_BG, "aurora") ?: "aurora"

        header("Home screen")
        row("Animated wallpaper", onFocus = { setLeft("Animated wallpaper", "A moving background instead of the photos. Choose Off to go back to your pictures.", StatusIcon.GEAR) }, value = LiveScene.label(scene)) {
            val kinds = LiveScene.KINDS
            com.mb.airplay.TvDialog(this, "Animated wallpaper", "Off shows your own wallpaper pictures.")
                .items(listOf("Off (my pictures)") + kinds.map { it.second }, if (scene.isEmpty()) 0 else kinds.indexOfFirst { it.first == scene } + 1) { w ->
                    home.edit().putString("anim_scene", if (w == 0) "" else kinds[w - 1].first).apply()
                    wallpaper.reload()
                    showAnimations(0)
                }.button("Cancel").show()
        }
        row("Animation speed", onFocus = { setLeft("Animation speed", "How fast the moving wallpaper and StandBy background move. Slow is the calmest and uses the least power.", StatusIcon.GEAR) }, value = speedNames[speed]) {
            com.mb.airplay.TvDialog(this, "Animation speed")
                .items(speedNames, speed) { w ->
                    home.edit().putInt("anim_speed", w).apply()
                    wallpaper.reload()
                    showAnimations(1)
                }.button("Cancel").show()
        }

        header("Panels and pop-ups")
        row("Panel animations", onFocus = { setLeft("Panel animations", "The tiles fade in one after another and slide when they change size or move. Turn off for an instant panel.", StatusIcon.CONTROL_CENTER) }, value = if (ccOn) "On" else "Off") {
            home.edit().putBoolean("anim_cc", !ccOn).apply()
            showAnimations(2)
        }
        val popOn = home.getBoolean("anim_popup", true)
        row("Pop-up animations", onFocus = { setLeft("Pop-up animations", "Pop-up cards grow in and their rows rise one after another. Turn off for pop-ups that appear instantly. The glass design stays either way.", StatusIcon.GEAR) }, value = if (popOn) "On" else "Off") {
            home.edit().putBoolean("anim_popup", !popOn).apply()
            showAnimations(3)
        }

        header("StandBy")
        row("StandBy background", onFocus = { setLeft("StandBy background", "What shows behind the big clock: a moving scene, plain dark, or your own wallpaper picture.", StatusIcon.GEAR) }, value = StandByView.bgLabel(bg)) {
            val opts = LiveScene.KINDS.map { it.first to it.second } + listOf("dark" to "Plain dark", "photo" to "My wallpaper")
            com.mb.airplay.TvDialog(this, "StandBy background")
                .items(opts.map { it.second }, opts.indexOfFirst { it.first == bg }.coerceAtLeast(0)) { w ->
                    home.edit().putString(StandByView.PREF_BG, opts[w].first).apply()
                    showAnimations(4)
                }.button("Cancel").show()
        }
        row("Start StandBy now", onFocus = { setLeft("Start StandBy now", "Shows the big clock screen. Press any key to close it.", StatusIcon.GEAR) }) {
            startActivity(Intent(this, StandByActivity::class.java))
        }
        row("Use as screensaver", onFocus = { setLeft("Use as screensaver", "Opens Android screensaver settings. Pick Apple TV Home StandBy there so it starts by itself when the TV is idle.", StatusIcon.GEAR) }) {
            openSystem(Settings.ACTION_DREAM_SETTINGS)
        }
        focusAt(focusIndex)
    }

    // Restyle the settings background immediately when the user changes appearance.
    private fun applyAppearanceChrome() {
        themeOverlay.background = settingsGlass()
        settingsHeader.setTextColor(if (darkMode) 0xFFBCC5D4.toInt() else 0xFF7C8699.toInt())
        leftTitle.setTextColor(rowTitleColor)
        leftSub.setTextColor(rowSubtitleColor)
    }

    // Goes back to the page that is open after a picker dialog closes.
    private fun reshow() { when (page) { "home" -> showHomeScreen(0); "datetime" -> showDateTime(0); else -> showMain(lastMainIndex) } }

    private fun showHomeScreen(focusIndex: Int) {
        startPage("home")
        val home = getSharedPreferences("home", Context.MODE_PRIVATE)
        val sizes = listOf("Tiny" to 10, "Small" to 8, "Medium" to 6, "Large" to 5, "Extra large" to 4)
        val cols = home.getInt("cols", 6)
        val sizeName = sizes.firstOrNull { it.second == cols }?.first ?: "Medium"
        row("Icon size: $sizeName", "How big the app icons are on the home screen", { setLeft("Icon size", sizeName) }) {
            com.mb.airplay.TvDialog(this, "Icon size")
                .items(sizes.map { "${it.first}  (${it.second} per row)" }, sizes.indexOfFirst { it.second == cols }.coerceAtLeast(0)) { w ->
                    home.edit().putInt("cols", sizes[w].second).apply(); showHomeScreen(0)
                }.button("Cancel").show()
        }
        val favList = (home.getString("favs", "") ?: "").split("|").filter { it.isNotEmpty() }
        row("Favorite apps", if (favList.isEmpty()) "Pick the apps shown first on the home screen" else "${favList.size} chosen", { setLeft("Favorite apps", if (favList.isEmpty()) "None chosen" else "${favList.size} chosen") }) { pickFavorites(home) }
        val startLabel = home.getString("startup_label", null)
        row("Start-up input: " + (startLabel ?: "Off"), "Open this input automatically when the TV starts", { setLeft("Start-up input", startLabel ?: "Off") }) { pickStartupInput(home) }
        val wpSummary = wallpaperSummary(home)
        row("Wallpaper", wpSummary, { setLeft("Wallpaper", wpSummary) }) { showWallpaper(0) }
        focusAt(focusIndex)
    }

    private fun showDateTime(focusIndex: Int) {
        startPage("datetime")
        val home = getSharedPreferences("home", Context.MODE_PRIVATE)
        val h24 = home.getBoolean("clock24", false)
        row("Clock: " + if (h24) "24-hour" else "12-hour", "Press OK to switch", { setLeft("Clock", if (h24) "24-hour" else "12-hour") }) {
            home.edit().putBoolean("clock24", !h24).apply(); showDateTime(0)
        }
        val tzId = home.getString("clock_tz", null)
        val tzName = if (tzId == null) "System (" + java.util.TimeZone.getDefault().getDisplayName(false, java.util.TimeZone.SHORT) + ")" else zoneLabel(tzId)
        row("Time zone: $tzName", "Show another time zone in the launcher if the clock is off", { setLeft("Time zone", tzName) }) { pickClockZone(home) }
        row("Set date and time", "Open the own date and time settings of the TV", { setLeft("Date and time", "TV settings") }) { openSystem(Settings.ACTION_DATE_SETTINGS) }
        focusAt(focusIndex)
    }

    private fun showSound(focusIndex: Int) {
        startPage("sound")
        val home = getSharedPreferences("home", Context.MODE_PRIVATE)
        val mode = Tick.mode(this)
        // Press OK to go round: the launcher's own tick, the TV's system sound, off.
        val desc = when (mode) {
            1 -> "The launcher plays its own soft tick when you move or press OK"
            2 -> "The sound comes from the Android box itself (Android's own click sounds)"
            else -> "No tick sound"
        }
        // One drop-down: choose the launcher's tick, the TV's own click sounds, or no sound at all.
        row("Sound effects", desc, { setLeft("Sound effects", Tick.modeName(mode) + "\n" + desc) }, value = Tick.modeName(mode)) {
            val names = listOf("Launcher tick", "TV system sound", "Off: no sound at all")
            val modes = listOf(1, 2, 0)
            com.mb.airplay.TvDialog(this, "Sound effects", "What you hear when you move with the arrow keys and press OK.")
                .items(names, modes.indexOf(mode).coerceAtLeast(0)) { i ->
                    val m = modes[i]
                    Tick.setMode(this, m)
                    val ok = Tick.applySystem(this, m)
                    showSound(0)
                    if (!ok) askSystemSoundPermission(m) else Tick.play(this, 1)
                }.button("Cancel").show()
        }
        row("Audio output and volume", "Open the own sound settings of the TV", { setLeft("Sound", "TV settings") }) { openSystem(Settings.ACTION_SOUND_SETTINGS) }
        focusAt(focusIndex)
    }

    // Android's own click sounds can only be switched by an app that is allowed to "modify system settings". Ask once, with a clear reason.
    private fun askSystemSoundPermission(mode: Int) {
        val what = if (mode == 2) "turn the TV's own click sounds on" else "silence the TV's own click sounds"
        com.mb.airplay.TvDialog(this, "One more step", "To $what, Android needs you to allow Apple TV Home to modify system settings. It only changes the sound effects switch.")
            .button("Open the permission", primary = true, side = true) {
                val i = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, android.net.Uri.parse("package:$packageName"))
                if (runCatching { startActivity(i) }.isFailure) openSystem(Settings.ACTION_SOUND_SETTINGS)
            }
            .button("Not now", side = true)
            .show()
    }

    private fun showGeneral(focusIndex: Int) {
        startPage("general")
        val storage = storageSummary()
        row("Storage", storage, { setLeft("Storage", storage) }) { showStorage(0) }
        row("Speed boost", "Free memory and faster animations", { setLeft("Speed boost", "Make the TV feel faster") }) { showBoost(0) }
        focusAt(focusIndex)
    }

    private fun showSystem(focusIndex: Int) {
        startPage("system")
        val items = listOf(
            "Display" to Settings.ACTION_DISPLAY_SETTINGS,
            "Apps" to Settings.ACTION_APPLICATION_SETTINGS,
            "Language" to Settings.ACTION_LOCALE_SETTINGS,
            "Accessibility" to Settings.ACTION_ACCESSIBILITY_SETTINGS,
            "About this TV" to Settings.ACTION_DEVICE_INFO_SETTINGS,
            "All system settings" to Settings.ACTION_SETTINGS
        )
        row("Screen resolution", null, { setLeft("Screen resolution", "Shows the biggest picture size your screen supports and lets the launcher use it automatically.", StatusIcon.GEAR) }, value = Resolution.current(this)?.name) { showResolution(0) }
        items.forEach { it -> row(it.first, null, { setLeft(it.first, "Open") }) { openSystem(it.second) } }
        focusAt(focusIndex)
    }

    // Screen resolution: what the screen reports, the biggest mode (found automatically), and a choice of modes for the launcher.
    private fun showResolution(focusIndex: Int) {
        startPage("resolution")
        val modes = Resolution.modes(this)
        val cur = Resolution.current(this)
        val best = Resolution.best(this)
        val auto = Resolution.auto(this)
        val dm = resources.displayMetrics
        header("This screen")
        row("Now showing", cur?.label ?: "${dm.widthPixels} x ${dm.heightPixels}", { setLeft("Now showing", "The picture size the screen is using right now.", StatusIcon.GEAR) }) {}
        row("Biggest found", best?.let { it.name + "  (" + it.label + ")" } ?: "Not reported", { setLeft("Biggest found", "Found automatically: the largest picture size and the smoothest refresh rate the screen says it can show.", StatusIcon.GEAR) }) {}
        header("Launcher")
        row("Pick the best automatically", onFocus = { setLeft("Pick the best automatically", "On: the launcher asks for the biggest mode your screen supports each time it opens. Off: you choose a mode below.", StatusIcon.GEAR) }, value = if (auto) "On" else "Off") {
            Resolution.setAuto(this, !auto); Resolution.apply(this); showResolution(2)
        }
        if (modes.isNotEmpty()) {
            header("Modes")
            modes.forEachIndexed { i, m ->
                val on = if (auto) m.id == best?.id else m.id == Resolution.chosen(this)
                row(m.label, null, { setLeft(m.label, "Use this size for the launcher.", StatusIcon.GEAR) }, value = if (on) "In use" else null) {
                    Resolution.setAuto(this, false); Resolution.setChosen(this, m.id); Resolution.apply(this); showResolution(3 + i)
                }
            }
        }
        header("Whole TV")
        row("TV display settings", onFocus = { setLeft("TV display settings", "Android only lets an app choose the picture size for its own screens. To change it for the whole TV, use the TV's own Display settings.", StatusIcon.GEAR) }) { openSystem(Settings.ACTION_DISPLAY_SETTINGS) }
        focusAt(focusIndex)
    }

    // Wallpaper page: preview each picture, select one or enable the automatic slideshow.
    private val intervals = listOf("15 seconds" to 15_000L, "40 seconds" to 40_000L, "2 minutes" to 120_000L, "5 minutes" to 300_000L, "15 minutes" to 900_000L)

    // Give the supplied photos short labels that make sense from across the room.
    private fun wallpaperLabel(name: String): String = when (name) {
        "01-moraine-lake.jpg" -> "Mountain lake"
        "02-arctic-coast.jpg" -> "Arctic coast"
        "03-iceland-sunset.jpg" -> "Iceland at sunset"
        "04-falcon-front.jpg" -> "Falcon · front"
        "05-falcon-profile.jpg" -> "Falcon · profile"
        else -> name.substringBeforeLast('.').replace(Regex("^\\d+-"), "").replace('-', ' ').replaceFirstChar { it.uppercase() }
    }

    // Big picture preview on the left while a wallpaper row is selected.
    private var previewName: String? = null
    private fun setLeftPicture(title: String, sub: String, name: String?) {
        leftTitle.text = title; leftSub.text = sub
        leftTitle.setTextColor(rowTitleColor); leftSub.setTextColor(rowSubtitleColor)
        (iconBox.layoutParams as? LinearLayout.LayoutParams)?.let { it.width = dp(330); it.height = dp(186); iconBox.layoutParams = it }
        iconBox.removeAllViews()
        iconBox.background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(0xFF15181E.toInt()) }
        val bmp = name?.let { runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            WallpaperView.open(this, it).use { s -> BitmapFactory.decodeStream(s, null, bounds) }
            var sample = 1
            while (bounds.outWidth / sample > 1000) sample *= 2
            WallpaperView.open(this, it).use { s -> BitmapFactory.decodeStream(s, null, BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.RGB_565 }) }
        }.getOrNull() }
        if (bmp != null) iconBox.addView(android.widget.ImageView(this).apply {
            setImageBitmap(bmp); scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(v: View, o: android.graphics.Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(20).toFloat()) }
            }
        }, FrameLayout.LayoutParams(-1, -1))
        else iconBox.addView(TextView(this).apply { text = "Off"; textSize = 26f; gravity = Gravity.CENTER; setTextColor(0xFFB8BEC9.toInt()) }, FrameLayout.LayoutParams(-1, -1))
    }

    private fun intervalLabel(ms: Long) = intervals.firstOrNull { it.second == ms }?.first ?: "${ms / 1000} seconds"

    // Decode a small preview so the wallpaper list remains light on low-memory TV boxes.
    private fun loadWallpaperThumbnail(name: String): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        WallpaperView.open(this, name).use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > 320 || bounds.outHeight / sample > 180) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        WallpaperView.open(this, name).use { BitmapFactory.decodeStream(it, null, options) }
    }.getOrNull()

    // Put a cropped photo preview before its title in the TV-remote-friendly settings row.
    private fun addWallpaperThumbnail(row: View, name: String) {
        val preview = android.widget.ImageView(this).apply {
            setImageBitmap(loadWallpaperThumbnail(name))
            scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
            contentDescription = wallpaperLabel(name)
        }
        (row as LinearLayout).addView(preview, 0, LinearLayout.LayoutParams(dp(96), dp(54)).apply {
            rightMargin = dp(16)
        })
    }

    // Mark the chosen photo or slideshow mode with a check instead of the regular navigation arrow.
    private fun markWallpaperChoice(row: View, selected: Boolean) {
        val marker = (row as? LinearLayout)?.getChildAt(row.childCount - 1) as? TextView ?: return
        marker.text = if (selected) "\u2713" else "\u203A"
        marker.setTextColor(if (selected) 0xFF1971C2.toInt() else 0xFF8A93A6.toInt())
    }

    private fun wallpaperSummary(home: android.content.SharedPreferences): String {
        if (WallpaperView.isOff(this)) return "Off (plain background)"
        val live = home.getString("anim_scene", "") ?: ""
        if (live.isNotEmpty()) return "Moving · " + LiveScene.label(live)
        val names = WallpaperView.wallpaperNames(this)
        if (names.isEmpty()) return "Built-in mountain scene"
        val fixed = home.getString(WallpaperView.PREF_FIXED, null)?.takeIf { it in names }
        return if (fixed != null) wallpaperLabel(fixed)
        else "Automatic slideshow · ${names.size} photos"
    }

    private fun showWallpaper(focusIndex: Int) {
        startPage("wallpaper")
        val home = getSharedPreferences("home", Context.MODE_PRIVATE)
        val names = WallpaperView.wallpaperNames(this)
        val color = 0xFF1971C2.toInt()
        val off = WallpaperView.isOff(this)
        val fixed = home.getString(WallpaperView.PREF_FIXED, null)?.takeIf { it in names }
        val intervalMs = home.getLong(WallpaperView.PREF_INTERVAL, WallpaperView.DEFAULT_INTERVAL)

        // Save a choice immediately and refresh both the settings preview and the launcher's wallpaper.
        // A picture choice also switches the moving wallpaper off; otherwise the moving one would still cover the new picture.
        fun chooseWallpaper(choice: String?) {
            val e = home.edit().remove("anim_scene")
            if (choice == null) e.remove(WallpaperView.PREF_FIXED) else e.putString(WallpaperView.PREF_FIXED, choice)
            e.apply()
            wallpaper.reload()
            showWallpaper(0)
        }
        val liveKind = home.getString("anim_scene", "") ?: ""
        fun chooseLive(kind: String) {
            home.edit().putString("anim_scene", kind).apply()
            wallpaper.reload()
            showWallpaper(0)
        }

        // Moving wallpapers come first, the pictures below them.
        header("Animated")
        val liveColors = mapOf("aurora" to intArrayOf(0xFF0B1030.toInt(), 0xFF22C7A0.toInt()), "waves" to intArrayOf(0xFFE8743B.toInt(), 0xFF3A2A6B.toInt()),
            "nebula" to intArrayOf(0xFF6A2BA8.toInt(), 0xFF1B6BC4.toInt()), "ocean" to intArrayOf(0xFF0B3A7A.toInt(), 0xFF3CC6E8.toInt()))
        LiveScene.KINDS.forEach { (kind, label) ->
            val selected = liveKind == kind
            val liveRow = row(label, if (selected) "Selected · moving wallpaper" else "Moving wallpaper", { setLeft(label, "A moving wallpaper. Speed and more in Settings > Animations.", -1, liveColors[kind]?.get(1) ?: color) }, compact = true) { chooseLive(kind) }
            val tile = View(this).apply {
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR, liveColors[kind] ?: intArrayOf(0xFF223355.toInt(), 0xFF5588BB.toInt())).apply { cornerRadius = dp(12).toFloat() }
                contentDescription = label
            }
            (liveRow as LinearLayout).addView(tile, 0, LinearLayout.LayoutParams(dp(96), dp(54)).apply { rightMargin = dp(16) })
            markWallpaperChoice(liveRow, selected)
        }
        header("Pictures")

        val automaticSummary = if (fixed == null && !off && liveKind.isEmpty()) "Selected · every ${intervalLabel(intervalMs)}"
        else "Cycle through ${names.size} photos · every ${intervalLabel(intervalMs)}"
        val automatic = row("Automatic slideshow", automaticSummary, {
            setLeftPicture("Automatic slideshow", automaticSummary, (fixed ?: names.firstOrNull()))
        }, compact = true) { chooseWallpaper(null) }
        val autoIcon = TextView(this).apply {
            text = "\u21BB"
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(0xFF3878B8.toInt())
            }
            contentDescription = "Automatic slideshow"
        }
        (automatic as LinearLayout).addView(autoIcon, 0, LinearLayout.LayoutParams(dp(96), dp(54)).apply {
            rightMargin = dp(16)
        })
        markWallpaperChoice(automatic, fixed == null && !off && liveKind.isEmpty())

        // Each supplied photo is visible as a thumbnail, and selecting a row fixes that wallpaper.
        names.forEach { name ->
            val title = wallpaperLabel(name)
            val selected = fixed == name && liveKind.isEmpty()
            val subtitle = if (selected) "Selected wallpaper" else "Use this photo"
            val photoRow = row(title, subtitle, { setLeftPicture(title, subtitle, name) }, compact = true) {
                chooseWallpaper(name)
            }
            addWallpaperThumbnail(photoRow, name)
            markWallpaperChoice(photoRow, selected)
        }

        val offRow = row("Off", "Use a plain dark background", {
            setLeftPicture("Wallpaper off", "Plain dark background", null)
        }, compact = true) { chooseWallpaper(WallpaperView.FIXED_OFF) }
        val offIcon = TextView(this).apply {
            text = "OFF"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(0xFFE7EAF0.toInt())
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(0xFF343941.toInt())
            }
            contentDescription = "Wallpaper off"
        }
        (offRow as LinearLayout).addView(offIcon, 0, LinearLayout.LayoutParams(dp(96), dp(54)).apply {
            rightMargin = dp(16)
        })
        markWallpaperChoice(offRow, off && liveKind.isEmpty())

        // Download new pictures that were added to the pictures folder on GitHub.
        row("Get new wallpapers", "Download new photos from GitHub", { setLeft("Get new wallpapers", "Checks the project pictures folder", -1, color) }, compact = true) {
            LToast.show(this, "Checking for new wallpapers...")
            WallpaperUpdater.fetch(this) { added, failed ->
                if (isFinishing) return@fetch
                when {
                    added > 0 -> { LToast.show(this, "Added $added new wallpaper" + (if (added == 1) "" else "s")); wallpaper.reload(); showWallpaper(0) }
                    failed -> LToast.show(this, "Could not check. Is the TV online?")
                    else -> LToast.show(this, "You already have all the wallpapers")
                }
            }
        }

        if (off || names.isEmpty()) { focusAt(focusIndex); return }
        val every = if (fixed != null) "Automatic slideshow only" else "Changes automatically"
        row("Change every: ${intervalLabel(intervalMs)}", every, {
            setLeft("Change every", intervalLabel(intervalMs), -1, color)
        }) {
            com.mb.airplay.TvDialog(this, "Change wallpaper every")
                .items(intervals.map { it.first }, intervals.indexOfFirst { it.second == intervalMs }) { w ->
                    home.edit().putLong(WallpaperView.PREF_INTERVAL, intervals[w].second).apply()
                    wallpaper.reload()
                    showWallpaper(names.size + 6)
                }.button("Cancel").show()
        }
        val zoom = home.getBoolean(WallpaperView.PREF_ZOOM, false)
        row("Motion: " + if (zoom) "On" else "Off", "Slow zoom on the wallpaper (Off is lighter on slow boxes)", { setLeft("Motion", if (zoom) "On" else "Off", -1, color) }) {
            home.edit().putBoolean(WallpaperView.PREF_ZOOM, !zoom).apply()
            wallpaper.reload()
            showWallpaper(names.size + 3)
        }
        focusAt(focusIndex)
    }

    // Time zones the launcher clock can show (does not change the device's own setting).
    private val zones: List<Pair<String, String>> = listOf(
        "GMT-12:00" to "UTC-12", "GMT-11:00" to "UTC-11", "GMT-10:00" to "UTC-10 (Hawaii)", "GMT-09:00" to "UTC-9 (Alaska)",
        "GMT-08:00" to "UTC-8 (Los Angeles)", "GMT-07:00" to "UTC-7 (Denver)", "GMT-06:00" to "UTC-6 (Chicago, Mexico City)",
        "GMT-05:00" to "UTC-5 (New York, Bogota)", "GMT-04:00" to "UTC-4 (Caracas, Halifax)", "GMT-03:00" to "UTC-3 (Sao Paulo, Buenos Aires)",
        "GMT-02:00" to "UTC-2", "GMT-01:00" to "UTC-1 (Azores)", "GMT+00:00" to "UTC+0 (London, Lisbon, Accra)",
        "GMT+01:00" to "UTC+1 (Paris, Berlin, Lagos)", "GMT+02:00" to "UTC+2 (Cairo, Athens, Johannesburg)",
        "GMT+03:00" to "UTC+3 (Riyadh, Baghdad, Kuwait, Istanbul, Moscow, Nairobi, Addis Ababa)", "GMT+03:30" to "UTC+3:30 (Tehran)",
        "GMT+04:00" to "UTC+4 (Dubai, Baku)", "GMT+04:30" to "UTC+4:30 (Kabul)", "GMT+05:00" to "UTC+5 (Karachi, Tashkent)",
        "GMT+05:30" to "UTC+5:30 (India, Sri Lanka)", "GMT+05:45" to "UTC+5:45 (Nepal)", "GMT+06:00" to "UTC+6 (Dhaka, Almaty)",
        "GMT+07:00" to "UTC+7 (Bangkok, Jakarta)", "GMT+08:00" to "UTC+8 (Beijing, Singapore, Perth)", "GMT+09:00" to "UTC+9 (Tokyo, Seoul)",
        "GMT+09:30" to "UTC+9:30 (Adelaide)", "GMT+10:00" to "UTC+10 (Sydney, Brisbane)", "GMT+12:00" to "UTC+12 (Auckland, Fiji)"
    )

    private fun zoneLabel(id: String) = zones.firstOrNull { it.first == id }?.second ?: id

    private fun pickClockZone(home: android.content.SharedPreferences) {
        val names = listOf("System default") + zones.map { it.second }
        val cur = home.getString("clock_tz", null)
        com.mb.airplay.TvDialog(this, "Clock time zone")
            .items(names, if (cur == null) 0 else zones.indexOfFirst { it.first == cur } + 1) { w ->
                if (w == 0) home.edit().remove("clock_tz").apply() else home.edit().putString("clock_tz", zones[w - 1].first).apply()
                reshow()
            }.button("Cancel").show()
    }

    // Pick the input (HDMI 1-3, AV, VGA, antenna) that opens by itself a few seconds after the TV starts.
    private fun pickStartupInput(home: android.content.SharedPreferences) {
        if (android.os.Build.VERSION.SDK_INT < 21) { LToast.show(this, "This TV has no inputs"); return }
        val tim = getSystemService(Context.TV_INPUT_SERVICE) as android.media.tv.TvInputManager
        val inputs = runCatching { tim.tvInputList }.getOrDefault(emptyList()).mapNotNull { info ->
            val l = runCatching { info.loadLabel(this)?.toString() }.getOrNull()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Triple(info.id, l, info.type)
        }.sortedWith(compareBy({ if (it.third == android.media.tv.TvInputInfo.TYPE_TUNER) 1 else 0 }, { it.second.lowercase() }))
        val names = listOf("Off (show the home screen)") + inputs.map { it.second }
        com.mb.airplay.TvDialog(this, "Start-up input")
            .items(names) { w ->
                val e = home.edit()
                if (w == 0) e.remove("startup_input").remove("startup_label")
                else e.putString("startup_input", inputs[w - 1].first).putString("startup_label", inputs[w - 1].second)
                e.apply()
                reshow()
            }.button("Cancel").show()
    }

    // Favorite apps is a normal page: every app is a row with its own icon and a tick circle; OK ticks or unticks it.
    private fun pickFavorites(home: android.content.SharedPreferences, focusIndex: Int = 0) {
        val apps = (home.getString("applist", "") ?: "").split("\n").mapNotNull {
            val p = it.split("\t", limit = 2); if (p.size == 2 && p[0].isNotEmpty()) p[0] to p[1] else null
        }
        if (apps.isEmpty()) { LToast.show(this, "Open the home screen once, then try again"); return }
        startPage("favs")
        val sorted = apps.sortedBy { it.second.lowercase() }
        val old = (home.getString("favs", "") ?: "").split("|").filter { it.isNotEmpty() }.toMutableList()
        fun summary() = if (old.isEmpty()) "None chosen" else "${old.size} chosen"
        setLeft("Favorite apps", summary())
        for ((pkg, name) in sorted) {
            val icon = runCatching { packageManager.getApplicationIcon(pkg) }.getOrNull()
            val r = row(name, if (pkg in old) "Shown first on the home screen" else null, { setLeftApp(name, summary(), icon) }) {
                if (pkg in old) old.remove(pkg) else old.add(pkg)
                home.edit().putString("favs", old.joinToString("|")).apply()
                pickFavorites(home, list.indexOfChild(currentFocus).coerceAtLeast(0))
            }
            // App icon on the left of the row, tick circle on the right (replaces the arrow).
            val iv = android.widget.ImageView(this).apply { setImageDrawable(icon); scaleType = android.widget.ImageView.ScaleType.FIT_CENTER }
            (r as LinearLayout).addView(iv, 0, LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(16) })
            val chev = r.getChildAt(r.childCount - 1) as TextView
            chev.text = ""
            val on = pkg in old
            chev.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                if (on) setColor(0xFF0A84FF.toInt()) else { setColor(0x00000000); setStroke(dp(2), 0xFF9AA3B5.toInt()) }
            }
            chev.text = if (on) "\u2713" else ""
            chev.setTextColor(Color.WHITE); chev.gravity = Gravity.CENTER; chev.textSize = 16f
            chev.layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
        }
        focusAt(focusIndex)
    }

    // Big app icon on the left side (used by Favorite apps).
    private fun setLeftApp(title: String, sub: String, icon: android.graphics.drawable.Drawable?) {
        leftTitle.text = title
        leftSub.text = sub
        leftTitle.setTextColor(rowTitleColor)
        leftSub.setTextColor(rowSubtitleColor)
        iconBox.removeAllViews()
        iconBox.background = GradientDrawable().apply {
            cornerRadius = dp(44).toFloat()
            setColor(if (darkMode) 0xFF28313F.toInt() else 0xFFE9EEF7.toInt())
        }
        iconBox.addView(android.widget.ImageView(this).apply {
            setImageDrawable(icon)
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            alpha = if (darkMode) 0.88f else 1f
        },
            FrameLayout.LayoutParams(dp(150), dp(150), Gravity.CENTER))
    }

    private fun secured(r: ScanResult) = r.capabilities.contains("WPA") || r.capabilities.contains("WEP") || r.capabilities.contains("PSK")

    // Android 12 returns no Wi-Fi networks and no Bluetooth devices to an app while the TV Location setting is off.
    @TargetApi(19)
    private fun locationOff(): Boolean = if (android.os.Build.VERSION.SDK_INT >= 19) runCatching {
        Settings.Secure.getInt(contentResolver, Settings.Secure.LOCATION_MODE) == 0
    }.getOrDefault(false) else false

    // Apps built for Android 10+ can no longer switch Wi-Fi or join networks themselves, and for Android 13+ the same
    // goes for the Bluetooth switch. On those versions these pages hand over to the TV's own settings screens.
    private val wifiLocked get() = android.os.Build.VERSION.SDK_INT >= 29 && applicationInfo.targetSdkVersion >= 29
    private val btSwitchLocked get() = android.os.Build.VERSION.SDK_INT >= 33 && applicationInfo.targetSdkVersion >= 33

    private fun showWifi(focusIndex: Int) {
        startPage("wifi")
        if (wifiLocked) { showWifiModern(focusIndex); return }
        val on = wm.isWifiEnabled
        row("Wi-Fi: " + if (on) "On" else "Off", currentSsid(), { setLeft("Wi-Fi", currentSsid(), StatusIcon.WIFI) }) {
            wm.isWifiEnabled = !on
            handler.postDelayed({ showWifi(0) }, 1500)
        }
        if (on && locationOff()) row("Turn on Location", "Needed to list nearby Wi-Fi networks. Press OK", { setLeft("Location is off", "Turn it on to see networks", StatusIcon.WIFI) }) { openSystem(Settings.ACTION_LOCATION_SOURCE_SETTINGS) }
        if (on) {
            row("Scan for networks", "Looking for nearby networks", { setLeft("Wi-Fi", "Scan again", StatusIcon.WIFI) }) {
                wm.startScan(); LToast.show(this, "Scanning")
            }
            val saved = wm.configuredNetworks?.map { it.SSID.removeSurrounding("\"") }?.toSet() ?: emptySet()
            val cur = wm.connectionInfo?.ssid?.removeSurrounding("\"")
            android.util.Log.d("TVH", "scan size=${wm.scanResults?.size}")
            val results = wm.scanResults.orEmpty().filter { it.SSID.isNotBlank() }
                .groupBy { it.SSID }.map { e -> e.value.maxByOrNull { it.level }!! }.sortedByDescending { it.level }
            results.forEach { r ->
                val status = when {
                    r.SSID == cur -> "Connected"
                    r.SSID in saved -> "Saved"
                    secured(r) -> "Secured"
                    else -> "Open"
                }
                row(r.SSID, status, { setLeft(r.SSID, status, StatusIcon.WIFI) }) { connectWifi(r, r.SSID in saved) }
            }
            if (results.isEmpty()) row("No networks found yet", if (locationOff()) "Location is off - turn it on above" else "Press Scan and wait a few seconds") { }
            row("Connection details", "IP address, gateway and DNS", { setLeft("Network", "Connection details", StatusIcon.LAN) }) { showNetwork(0) }
            row("Other options", "Open the TV's own Wi-Fi settings", { setLeft("Wi-Fi", "System Wi-Fi settings", StatusIcon.WIFI) }) { openSystem(Settings.ACTION_WIFI_SETTINGS) }
            if (results.isEmpty()) handler.postDelayed({ if (page == "wifi") wm.startScan() }, 2500)
        }
        focusAt(focusIndex)
    }

    // Android 10+ version of the page: it can still show the networks and the connection and join a new network with
    // a password (as a "network suggestion"), but switching Wi-Fi on or off and the saved networks stay with the system.
    private fun showWifiModern(focusIndex: Int) {
        val on = wm.isWifiEnabled
        val now = currentSsid()
        row("Wi-Fi: " + if (on) "On" else "Off", now, { setLeft("Wi-Fi", now, StatusIcon.WIFI) }) { openSystem(Settings.ACTION_WIFI_SETTINGS) }
        if (on) {
            val canScan = android.os.Build.VERSION.SDK_INT < 23 || checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (!canScan) {
                row("Allow location access", "Needed to list nearby Wi-Fi networks", { setLeft("Location access", "Android lets an app list Wi-Fi networks only with this permission", StatusIcon.WIFI) }) {
                    requestAppPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 1)
                }
            } else {
                if (locationOff()) row("Turn on Location", "Needed to list nearby Wi-Fi networks. Press OK", { setLeft("Location (GPS) is off", "Android shows Wi-Fi networks only while it is on. Press OK to turn it on", StatusIcon.WIFI) }) { turnOnLocation { showWifi(0) } }
                row("Scan for networks", "Looking for nearby networks", { setLeft("Wi-Fi", "Scan again", StatusIcon.WIFI) }) {
                    runCatching { wm.startScan() }; LToast.show(this, "Scanning")
                    handler.postDelayed({ if (page == "wifi") showWifi(0) }, 3500)
                }
                val cur = realSsid()
                val results = runCatching { wm.scanResults.orEmpty() }.getOrDefault(emptyList()).filter { it.SSID.isNotBlank() }
                    .groupBy { it.SSID }.map { e -> e.value.maxByOrNull { it.level }!! }.sortedByDescending { it.level }
                results.forEach { r ->
                    val status = when { r.SSID == cur -> "Connected"; secured(r) -> "Secured"; else -> "Open" }
                    row(r.SSID, status, { setLeft(r.SSID, status, StatusIcon.WIFI) }) {
                        if (r.SSID == cur) showNetwork(0) else connectModern(r)
                    }
                }
                if (results.isEmpty()) {
                    row("No networks found yet", "Press Scan and wait a few seconds") { }
                    handler.postDelayed({ if (page == "wifi") runCatching { wm.startScan() } }, 1500)
                }
            }
        }
        row("Connection details", "IP address, gateway and DNS", { setLeft("Network", "Connection details", StatusIcon.LAN) }) { showNetwork(0) }
        row("Other options", "Switch Wi-Fi on or off and saved networks (the TV's own screen)", { setLeft("Wi-Fi", "Other options", StatusIcon.WIFI) }) { openSystem(Settings.ACTION_WIFI_SETTINGS) }
        focusAt(focusIndex)
    }

    // Switches Location on when this app is allowed to change secure settings (the same permission Speed boost uses);
    // otherwise opens the TV's own Location screen.
    private fun turnOnLocation(then: () -> Unit) {
        val ok = runCatching { Settings.Secure.putInt(contentResolver, Settings.Secure.LOCATION_MODE, 3) }.getOrDefault(false)
        if (ok) { LToast.show(this, "Location is on"); handler.postDelayed({ then(); runCatching { wm.startScan() } }, 800) }
        else openSystem(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
    }

    @TargetApi(29)
    private fun connectModern(r: ScanResult) {
        fun add(pass: String?) {
            val b = android.net.wifi.WifiNetworkSuggestion.Builder().setSsid(r.SSID).setIsAppInteractionRequired(false)
            if (pass != null) { if (r.capabilities.contains("SAE")) b.setWpa3Passphrase(pass) else b.setWpa2Passphrase(pass) }
            val s = listOf(b.build())
            runCatching { wm.removeNetworkSuggestions(s) }
            val res = runCatching { wm.addNetworkSuggestions(s) }.getOrDefault(-1)
            val msg = if (res == WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS)
                "Added undefined. Allow the Android question if it appears. The TV joins it when no other Wi-Fi is in use. To switch now, use Other options."
            else "Android did not accept it. Use Other options."
            LToast.show(this, msg)
            handler.postDelayed({ if (page == "wifi") showWifi(0) }, 2500)
        }
        if (r.capabilities.contains("WEP") || r.capabilities.contains("EAP")) { openSystem(Settings.ACTION_WIFI_SETTINGS); return }
        if (!secured(r)) { add(null); return }
        val d = com.mb.airplay.TvDialog(this, "Connect to ${r.SSID}", "Type the Wi-Fi password (at least 8 characters).").withInput("", "Password", password = true)
        d.button("Connect", primary = true) { if (d.text().length >= 8) add(d.text()) else LToast.show(this, "The password has at least 8 characters") }.button("Cancel").show()
    }

    private fun connectWifi(r: ScanResult, saved: Boolean) {
        if (saved) {
            val cfg = wm.configuredNetworks?.firstOrNull { it.SSID.removeSurrounding("\"") == r.SSID }
            if (cfg != null) { wm.enableNetwork(cfg.networkId, true); wm.reconnect(); LToast.show(this, "Connecting to ${r.SSID}") }
            return
        }
        if (!secured(r)) { addAndConnect(r, null); return }
        val d = com.mb.airplay.TvDialog(this, "Connect to ${r.SSID}", "Type the Wi-Fi password.").withInput("", "Password", password = true)
        d.button("Connect", primary = true) { addAndConnect(r, d.text()) }.button("Cancel").show()
    }

    private fun addAndConnect(r: ScanResult, password: String?) {
        val cfg = WifiConfiguration().apply { SSID = "\"${r.SSID}\"" }
        when {
            password == null -> cfg.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE)
            r.capabilities.contains("WEP") -> {
                cfg.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE)
                cfg.wepKeys[0] = "\"$password\""; cfg.wepTxKeyIndex = 0
            }
            else -> cfg.preSharedKey = "\"$password\""
        }
        val id = wm.addNetwork(cfg)
        if (id < 0) { LToast.show(this, "Could not add network"); return }
        wm.enableNetwork(id, true)
        wm.reconnect()
        wm.saveConfiguration()
        LToast.show(this, "Connecting to ${r.SSID}")
    }

    private fun showBluetooth(focusIndex: Int) {
        startPage("bt")
        val b = bt
        if (b == null) { row("Bluetooth is not available on this TV", null) { }; return }
        if (android.os.Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            row("Allow Bluetooth access", "Needed to show and manage paired devices", { setLeft("Bluetooth access", "Permission is needed") }) {
                requestAppPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN), 2)
            }
            focusAt(focusIndex)
            return
        }
        val on = b.isEnabled
        row("Bluetooth: " + if (on) "On" else "Off", null, { setLeft("Bluetooth", if (on) "On" else "Off", StatusIcon.BLUETOOTH) }) {
            if (btSwitchLocked) { openSystem(Settings.ACTION_BLUETOOTH_SETTINGS) } else {
                if (on) b.disable() else b.enable()
                handler.postDelayed({ showBluetooth(0) }, 1500)
            }
        }
        if (on && locationOff()) row("Turn on Location", "Needed to find nearby Bluetooth devices. Press OK", { setLeft("Location is off", "Turn it on to find devices", StatusIcon.BLUETOOTH) }) { openSystem(Settings.ACTION_LOCATION_SOURCE_SETTINGS) }
        if (on) {
            row(if (b.isDiscovering) "Searching…" else "Scan for devices", "Put your device in pairing mode", { setLeft("Bluetooth", "Scan for devices", StatusIcon.BLUETOOTH) }) {
                found.clear(); b.cancelDiscovery(); b.startDiscovery()
                LToast.show(this, "Searching for devices")
                // Keep the focus on the row that was pressed (its position moves when the Location row is showing).
                val keep = list.indexOfChild(currentFocus).coerceAtLeast(0)
                handler.postDelayed({ showBluetooth(keep) }, 400)
            }
            // Only on the TV box model this was made for (see G10Remote).
            if (G10Remote.isThisBox()) {
                switchRow("Auto-connect G10 remote", "Connects the G10 remote by itself. Does nothing when a remote is already connected.", G10Remote.isOn(this), StatusIcon.BLUETOOTH) { G10Remote.setOn(this, it) }
            }
            b.bondedDevices.orEmpty().forEach { d ->
                row(d.name ?: d.address, "Paired", { setLeft(d.name ?: d.address, "Paired", StatusIcon.BLUETOOTH) }) {
                    com.mb.airplay.TvDialog(this, d.name ?: d.address)
                        .items(listOf("Forget this device")) { _ ->
                            runCatching { d.javaClass.getMethod("removeBond").invoke(d) }
                            handler.postDelayed({ showBluetooth(1) }, 800)
                        }.button("Cancel").show()
                }
            }
            val paired = b.bondedDevices.orEmpty().map { it.address }.toSet()
            found.values.filter { it.address !in paired }.forEach { d ->
                row(d.name ?: d.address, "Tap to pair", { setLeft(d.name ?: d.address, "Tap to pair", StatusIcon.BLUETOOTH) }) {
                    b.cancelDiscovery(); pair(d)
                    LToast.show(this, "Pairing with ${d.name}")
                }
            }
        }
        focusAt(focusIndex)
    }

    // ---- Storage: real numbers from the file system, in the same units as Android's own Settings (1 GB = 1000 MB) ----

    private val STORAGE_COLOR = 0xFF5C677D.toInt()
    private var userFiles: Long? = null

    private class Space(val total: Long, val free: Long) { val used: Long get() = total - free }

    private fun size(bytes: Long): String =
        if (bytes >= 1_000_000_000L && bytes % 1_000_000_000L == 0L) "${bytes / 1_000_000_000L} GB"
        else if (bytes >= 1_000_000_000L) String.format(Locale.US, "%.2f GB", bytes / 1e9)
        else String.format(Locale.US, "%d MB", bytes / 1_000_000L)

    // Total and free bytes of a folder. The *Bytes calls need Android 4.3+, so older Android multiplies block counts instead.
    @Suppress("DEPRECATION")
    private fun space(path: String): Space? = runCatching {
        StatFs(path).let {
            if (android.os.Build.VERSION.SDK_INT >= 18) Space(it.totalBytes, it.availableBytes)
            else Space(it.blockCount.toLong() * it.blockSize, it.availableBlocks.toLong() * it.blockSize)
        }
    }.getOrNull()

    // Starts pairing with a Bluetooth device. createBond is public from Android 4.4; before that it is reached by reflection.
    private fun pair(d: BluetoothDevice) {
        if (android.os.Build.VERSION.SDK_INT >= 19) d.createBond()
        else runCatching { d.javaClass.getMethod("createBond").invoke(d) }
    }

    private fun dataSpace(): Space = space(Environment.getDataDirectory().path) ?: Space(0, 0)

    // The whole flash chip (system, firmware and the space for apps together). Exact size when the kernel lets apps
    // read it; otherwise Android's own figure for the device's storage (the size it was sold as, e.g. 8 GB).
    private fun chipBytes(): Long? =
        runCatching { java.io.File("/sys/block/mmcblk0/size").readText().trim().toLong() * 512 }.getOrNull()?.takeIf { it > 0 }
            ?: if (android.os.Build.VERSION.SDK_INT >= 26) runCatching {
                (getSystemService(Context.STORAGE_STATS_SERVICE) as android.app.usage.StorageStatsManager)
                    .getTotalBytes(android.os.storage.StorageManager.UUID_DEFAULT)
            }.getOrNull()?.takeIf { it > 0 } else null

    // Android refuses to install or update apps when free space falls below this (5% of the total, at most 500 MiB).
    private fun lowBytes(total: Long): Long {
        val pct = Settings.Global.getInt(contentResolver, "sys_storage_threshold_percentage", 5)
        val max = Settings.Global.getLong(contentResolver, "sys_storage_threshold_max_bytes", 500L * 1024 * 1024)
        return minOf(total * pct / 100, max)
    }

    private fun storageSummary(): String { val d = dataSpace(); return "${size(d.free)} free of ${size(d.total)}" }

    // Adds up a folder. Skips links (they can loop back on themselves) and stops very deep trees.
    private fun folderBytes(f: java.io.File, depth: Int = 0): Long = runCatching {
        when {
            f.isFile -> f.length()
            depth > 12 || f.canonicalPath != f.absolutePath -> 0L
            else -> f.listFiles()?.sumOf { folderBytes(it, depth + 1) } ?: 0L
        }
    }.getOrDefault(0L)

    // Downloads, pictures, videos and other files in shared storage (app folders under Android/ count as app data).
    private fun measureUserFiles(): Long =
        Environment.getExternalStorageDirectory().listFiles()?.filter { it.name != "Android" }?.sumOf { folderBytes(it) } ?: 0L

    private fun addBar(box: View, pct: Int, color: Int) {
        val p = pct.coerceIn(0, 100)
        val track = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply { cornerRadius = dp(4).toFloat(); setColor(0x66888888) }
        }
        track.addView(View(this).apply { background = GradientDrawable().apply { cornerRadius = dp(4).toFloat(); setColor(color) } }, LinearLayout.LayoutParams(0, -1, p.toFloat()))
        track.addView(View(this), LinearLayout.LayoutParams(0, -1, (100 - p).toFloat()))
        // The bar goes inside the text column (under the title), because the row itself lays out sideways.
        ((box as LinearLayout).getChildAt(0) as LinearLayout).addView(track, LinearLayout.LayoutParams(-1, dp(10)).apply { topMargin = dp(10) })
    }

    private fun showStorage(focusIndex: Int, measure: Boolean = true) {
        startPage("storage")
        val d = dataSpace()
        val low = lowBytes(d.total)
        val pct = if (d.total > 0) (d.used * 100 / d.total).toInt() else 0
        val left = { setLeft("Storage", "${size(d.free)} free", -1, STORAGE_COLOR) }
        val top = row("Space for apps and files: ${size(d.total)}", "Used ${size(d.used)} ($pct%)   ·   Free ${size(d.free)}", left) { }
        addBar(top, pct, if (d.free < low * 2) 0xFFE03131.toInt() else 0xFF4DABF7.toInt())
        row("Room to install apps: ${size(maxOf(0L, d.free - low))}", "Android always keeps ${size(low)} free and stops installs below that", left) { }
        val files = userFiles
        row("Your files: " + (files?.let { size(it) } ?: "measuring…"), "Downloads, pictures, videos and other files", left) { }
        row("Apps and app data: " + (files?.let { size(maxOf(0L, d.used - it)) } ?: "measuring…"), "Installed apps with their data and cache, plus Android's own files. Press OK to see every app", left) { showAppSizes(0) }
        space(Environment.getRootDirectory().path)?.let { s ->
            row("Android system: ${size(s.total)}", "Read-only part of the chip, not counted above", left) { }
        }
        chipBytes()?.let { c -> row("Whole storage chip: ${size(c)}", "Space for apps and files + Android system + firmware", left) { } }
        row("Open the TV's storage settings", "Clear an app's cache or data", left) { openSystem(Settings.ACTION_INTERNAL_STORAGE_SETTINGS) }
        focusAt(focusIndex)
        lastFree = d.free
        if (measure) Thread {
            val b = runCatching { measureUserFiles() }.getOrNull()
            handler.post {
                val changed = b != null && b != userFiles
                if (b != null) userFiles = b
                if (page == "storage" && changed) showStorage(currentFocus?.let { list.indexOfChild(it) }?.takeIf { it >= 0 } ?: 0, measure = false)
            }
        }.start()
    }

    // ---- Network: connection type, IPv4 address, gateway, subnet mask and DNS of every connected network ----

    // Android 4.x has no per-network info, so use the active connection plus the first IPv4 address of an up interface.
    @Suppress("DEPRECATION")
    private fun networksLegacy(): List<Net> {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val info = cm.activeNetworkInfo?.takeIf { it.isConnected } ?: return emptyList()
        val kind = when (info.type) {
            android.net.ConnectivityManager.TYPE_ETHERNET -> "LAN"
            android.net.ConnectivityManager.TYPE_WIFI -> { val s = realSsid(); if (s.isBlank()) "Wi-Fi" else "Wi-Fi $s" }
            else -> return emptyList()
        }
        val ip = java.net.NetworkInterface.getNetworkInterfaces().toList()
            .filter { !it.isLoopback && it.isUp }
            .flatMap { it.inetAddresses.toList() }
            .firstOrNull { it is java.net.Inet4Address }?.hostAddress
        return listOf(Net(kind, ip, null, null, emptyList()))
    }

    private class Net(val kind: String, val ip: String?, val mask: String?, val gateway: String?, val dns: List<String>)

    private fun maskOf(prefix: Int): String {
        val m = if (prefix <= 0) 0L else (0xFFFFFFFFL shl (32 - prefix.coerceAtMost(32))) and 0xFFFFFFFFL
        return "${(m shr 24) and 255}.${(m shr 16) and 255}.${(m shr 8) and 255}.${m and 255}"
    }

    @Suppress("DEPRECATION")
    private fun networks(): List<Net> = runCatching {
        if (android.os.Build.VERSION.SDK_INT < 21) return@runCatching networksLegacy()
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val out = ArrayList<Net>()
        for (n in cm.allNetworks) {
            val info = cm.getNetworkInfo(n)?.takeIf { it.isConnected } ?: continue
            val kind = when (info.type) {
                android.net.ConnectivityManager.TYPE_ETHERNET -> "LAN"
                android.net.ConnectivityManager.TYPE_WIFI -> {
                    val s = realSsid()
                    if (s.isBlank()) "Wi-Fi" else "Wi-Fi $s"
                }
                else -> continue
            }
            val lp = cm.getLinkProperties(n) ?: continue
            val addr = lp.linkAddresses.firstOrNull { it.address is java.net.Inet4Address }
            val gw = lp.routes.firstOrNull { it.isDefaultRoute && it.gateway is java.net.Inet4Address }?.gateway?.hostAddress
            out.add(Net(kind, addr?.address?.hostAddress, addr?.let { maskOf(it.prefixLength) }, gw,
                lp.dnsServers.filterIsInstance<java.net.Inet4Address>().mapNotNull { it.hostAddress }))
        }
        out.sortedBy { if (it.kind == "LAN") 0 else 1 }
    }.getOrDefault(emptyList())

    private var lastNetSig = ""

    private fun showNetwork(focusIndex: Int) {
        startPage("network")
        val nets = networks()
        lastNetSig = nets.joinToString("|") { "${it.kind}${it.ip}${it.gateway}" }
        val left = { setLeft("Network", if (nets.isEmpty()) "Not connected" else nets.first().kind, StatusIcon.LAN, 0xFF1C7ED6.toInt()) }
        if (nets.isEmpty()) row("Not connected", "No LAN cable or Wi-Fi connection found", left) { }
        for (n in nets) {
            row("${n.kind} (connected)", "Connection type", left) { }
            row("IPv4 address: ${n.ip ?: "none"}", "This device's address on the network", left) { }
            row("Gateway: ${n.gateway ?: "none"}", "The router's IPv4 address", left) { }
            n.mask?.let { row("Subnet mask: $it", null, left) { } }
            if (n.dns.isNotEmpty()) row("DNS: ${n.dns.joinToString(", ")}", "Name servers", left) { }
        }
        row("Open the TV's network settings", "Change Wi-Fi or LAN", left) { openSystem(Settings.ACTION_WIRELESS_SETTINGS) }
        focusAt(focusIndex)
    }

    // Keeps the Storage and Network pages (and the Storage line on the main list) live: every few seconds it re-reads
    // the real numbers and redraws only if something changed.
    private var lastFree = -1L
    private var storageTicks = 0
    private val storageLive = object : Runnable {
        override fun run() {
            // The row the cursor is on, without the group titles: counting them moved the cursor down at every redraw.
            val idx0 = currentFocus?.let { focusIndexOf(it) }?.takeIf { it >= 0 } ?: 0
            if (page == "main" && dataSpace().free != lastFree) showMain(idx0)
            if (page == "about" && runningText() != aboutSig) showAbout(currentFocus?.let { focusIndexOf(it) }?.takeIf { it >= 0 } ?: 0)
            if (page == "network") {
                val sig = networks().joinToString("|") { "${it.kind}${it.ip}${it.gateway}" }
                if (sig != lastNetSig) showNetwork(idx0)
            }
            if (page == "storage") {
                val idx = idx0
                if (dataSpace().free != lastFree) showStorage(idx, measure = true)
                else if (++storageTicks % 5 == 0) Thread { // walking every file is heavy: only every ~20 s unless free space changed
                    val b = runCatching { measureUserFiles() }.getOrNull()
                    handler.post { if (page == "storage" && b != null && b != userFiles) { userFiles = b; showStorage(idx, measure = false) } }
                }.start()
            }
            handler.postDelayed(this, 4000)
        }
    }

    private fun freeMb(): Long {
        val mi = ActivityManager.MemoryInfo()
        (getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mi)
        return mi.availMem / (1024 * 1024)
    }

    private fun animScale(): Float = runCatching { Settings.Global.getFloat(contentResolver, Settings.Global.WINDOW_ANIMATION_SCALE) }.getOrDefault(1f)

    private fun setAnim(v: Float) {
        runCatching {
            Settings.Global.putFloat(contentResolver, Settings.Global.WINDOW_ANIMATION_SCALE, v)
            Settings.Global.putFloat(contentResolver, Settings.Global.TRANSITION_ANIMATION_SCALE, v)
            Settings.Global.putFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, v)
        }.onFailure { LToast.show(this, "Permission missing for animations") }
    }

    private fun showBoost(focusIndex: Int) {
        startPage("boost")
        row("Free up memory now", "Free: ${freeMb()} MB", { setLeft("Speed boost", "Free: ${freeMb()} MB", -1, 0xFFE8590C.toInt()) }) {
            val before = freeMb()
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            packageManager.getInstalledApplications(0).forEach { if (it.packageName != packageName) runCatching { am.killBackgroundProcesses(it.packageName) } }
            handler.postDelayed({
                LToast.show(this, "Freed about ${maxOf(0, freeMb() - before)} MB")
                showBoost(0)
            }, 900)
        }
        val s = animScale()
        val name = if (s == 0f) "Off" else if (s < 1f) "Fast (${s}x)" else "Normal"
        val canSet = checkCallingOrSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED
        row("Animations", if (canSet) name else "$name  ·  OK opens Developer options", { setLeft("Animations", name, -1, 0xFFE8590C.toInt()) }) {
            if (!canSet) {
                LToast.show(this, "Set Window, Transition and Animator scale to 0.5x")
                openSystem(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                return@row
            }
            com.mb.airplay.TvDialog(this, "System animations")
                .items(listOf("Off (fastest)", "Fast (0.5x)", "Normal (1x)")) { w ->
                    setAnim(floatArrayOf(0f, 0.5f, 1f)[w]); showBoost(1)
                }.button("Cancel").show()
        }
        focusAt(focusIndex)
    }
}

// An on/off switch like the reference design: green when on, grey when off, with a round white knob.
private class SwitchPill(context: Context, on: Boolean) : View(context) {
    private val d = resources.displayMetrics.density
    private val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    var on: Boolean = on
        set(v) { field = v; invalidate() }
    var focused: Boolean = false
        set(v) { field = v; invalidate() }
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension((54 * d).toInt(), (32 * d).toInt())
    override fun onDraw(c: android.graphics.Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        p.color = if (on) 0xFF34C759.toInt() else if (focused) 0xFFB9BEC8.toInt() else 0xFF59616F.toInt()
        c.drawRoundRect(0f, 0f, w, h, h / 2, h / 2, p)
        p.color = Color.WHITE
        p.setShadowLayer(3 * d, 0f, 1 * d, 0x55000000)
        c.drawCircle(if (on) w - h / 2 else h / 2, h / 2, h / 2 - 3 * d, p)
        p.clearShadowLayer()
    }
}

// A small drawing of the Control Center panel. Hidden items are left out, like in the real panel,
// and the item that is selected in the list gets a white outline.
private class CcPreview(context: Context, private val hidden: Set<String>) : View(context) {
    var focus: String? = null
    var extra: List<Pair<String, String>> = emptyList()   // the shortcuts the user added
    private val d = resources.displayMetrics.density
    private val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    private val t = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val r = android.graphics.RectF()

    private fun tile(c: android.graphics.Canvas, l: Float, tp: Float, rt: Float, b: Float, label: String, key: String?, radius: Float = 9 * d) {
        r.set(l, tp, rt, b)
        val sel = key != null && key == focus
        p.style = android.graphics.Paint.Style.FILL
        p.color = if (sel) 0x66FFFFFF else 0x33FFFFFF
        c.drawRoundRect(r, radius, radius, p)
        if (sel) {
            p.style = android.graphics.Paint.Style.STROKE; p.strokeWidth = 2 * d; p.color = Color.WHITE
            c.drawRoundRect(r, radius, radius, p)
            p.style = android.graphics.Paint.Style.FILL
        }
        t.textAlign = android.graphics.Paint.Align.CENTER
        t.color = if (sel) Color.WHITE else 0xDDFFFFFF.toInt()
        c.drawText(label, (l + rt) / 2, (tp + b) / 2 + 3 * d, t)
    }

    override fun onDraw(c: android.graphics.Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        p.style = android.graphics.Paint.Style.FILL
        p.color = 0xCC2B2E35.toInt()
        c.drawRoundRect(0f, 0f, w, h, 18 * d, 18 * d, p)
        val pad = 10 * d; val gap = 6 * d
        t.textAlign = android.graphics.Paint.Align.LEFT; t.textSize = 8f * d; t.color = 0xAAFFFFFF.toInt()
        c.drawText("9:41 PM", pad + 3 * d, pad + 8 * d, t)
        t.textSize = 8.5f * d
        var y = pad + 14 * d
        val mainH = 62 * d
        val leftW = (w - 2 * pad - gap) * 0.38f
        val rx = pad + leftW + gap
        tile(c, pad, y, pad + leftW, y + mainH, "Power Off", null)
        if ("sound" !in hidden) {
            val half = (mainH - gap) / 2
            tile(c, rx, y, w - pad, y + half, "Network", null)
            tile(c, rx, y + half + gap, w - pad, y + mainH, "Sound settings", "sound")
        } else {
            tile(c, rx, y, w - pad, y + mainH, "Network", null)
        }
        y += mainH + gap
        val devices = listOf("bluetooth" to "Bluetooth", "sleep" to "Sleep Timer").filter { it.first !in hidden }
        if (devices.isNotEmpty()) {
            val dh = 26 * d
            val each = (w - 2 * pad - gap * (devices.size - 1)) / devices.size
            devices.forEachIndexed { i, (k, n) -> tile(c, pad + i * (each + gap), y, pad + i * (each + gap) + each, y + dh, n, k) }
            y += dh + gap
        }
        val buttons = listOf("input" to "Input", "datetime" to "Time", "accessibility" to "Access", "apps" to "Search", "airplay" to "AirPlay", "recents" to "Recent").plus(extra).filter { it.first !in hidden }
        if (buttons.isNotEmpty()) {
            val bh = 22 * d
            val each = (w - 2 * pad - gap * (buttons.size - 1)) / buttons.size
            t.textSize = 7.5f * d
            buttons.forEachIndexed { i, (k, n) -> tile(c, pad + i * (each + gap), y, pad + i * (each + gap) + each, y + bh, n, k, bh / 2) }
        }
    }
}
