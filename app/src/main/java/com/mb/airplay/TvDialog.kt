package com.mb.airplay

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * A dialog made for a remote control: an icon, big text and buttons that light up when selected.
 * (The system dialog buttons do not show on this TV.)
 */
class TvDialog(private val act: Context, title: String, message: String? = null, icon: Int = -1, private val overlay: Boolean = false) {
    // overlay = true shows the dialog on top of whatever app is open (needs the "display over other apps" permission).
    private val dlg = Dialog(if (overlay) android.view.ContextThemeWrapper(act, android.R.style.Theme_DeviceDefault) else act)
    private val panel = LinearLayout(act)
    private val buttons = LinearLayout(act)
    private var msgView: TextView? = null
    private var barTrack: FrameLayout? = null
    private var barFill: View? = null
    private var inputBuf: StringBuilder? = null
    private var kb: LKeyboard? = null
    private val first = ArrayList<View>()
    private val darkTheme get() = Prefs.dark(act)

    private fun dp(v: Int) = Ui.dp(act, v)
    // Settings > Appearance > Pop-up size: Compact 0.82, Normal 1.0, Large 1.2 (card width, text and keyboard keys).
    private val scale: Float = when (act.getSharedPreferences("home", Context.MODE_PRIVATE).getInt("dialog_size", 1)) { 0 -> 0.82f; 2 -> 1.2f; else -> 1f }

    init {
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dlg.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        panel.orientation = LinearLayout.VERTICAL
        // Keep editing dialogs compact enough to feel like pop-ups on a 16:9 TV.
        panel.setPadding(dp(22), dp(16), dp(22), dp(14))
        // The same glass as the Control Center panel: see-through, with a thin light edge (the screen behind is blurred on Android 12+).
        panel.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            // Same card as the reference launcher pop-ups: solid near-black (#1C1C1E), 28 dp corners, no edge line.
            if (darkTheme) intArrayOf(0xFF1C1C1E.toInt(), 0xFF1C1C1E.toInt())
            else intArrayOf(0xE6F8FAFD.toInt(), 0xE6E4EAF3.toInt())
        ).apply {
            if (darkTheme) orientation = GradientDrawable.Orientation.TOP_BOTTOM
            cornerRadius = dp(28).toFloat()
            if (!darkTheme) setStroke(dp(1), 0x667185A0)
        }
        val head = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        if (icon >= 0) {
            val chip = FrameLayout(act).apply { background = Ui.glass(act, 14, 0x30) }
            chip.addView(Glyph(act, icon), FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER))
            head.addView(chip, LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(12) })
        }
        head.addView(TextView(act).apply {
            text = title
            setTextColor(if (darkTheme) Color.WHITE else 0xFF1D2736.toInt())
            textSize = 19f * scale
            maxLines = 2
        })
        panel.addView(head)
        if (message != null) panel.addView(TextView(act).also { msgView = it }.apply {
            text = message
            setTextColor(if (darkTheme) 0xFFB8BCC8.toInt() else 0xFF5C687A.toInt())
            textSize = 13.5f * scale
            setPadding(0, dp(6), 0, 0)
        })
        buttons.orientation = LinearLayout.HORIZONTAL
        buttons.gravity = Gravity.END
        // A focused button grows a little; none of its parents may cut it off, or its rounded corners look square.
        panel.clipChildren = false; panel.clipToPadding = false; buttons.clipChildren = false; buttons.clipToPadding = false
    }

    /** A text box with the launcher's own on-screen keyboard under it (password = dots, with a Show key). */
    fun withInput(initial: String, hint: String, password: Boolean = false): TvDialog {
        val buf = StringBuilder(initial)
        var shown = !password
        val field = TextView(act).apply {
            textSize = 21f * scale; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.START
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(18), dp(12), dp(18), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(if (darkTheme) 0x33000000 else 0x33FFFFFF)
                setStroke(dp(1), if (darkTheme) 0x44FFFFFF else 0x669AA8BB)
            }
        }
        fun refresh() {
            if (buf.isEmpty()) { field.text = hint; field.setTextColor(if (darkTheme) 0xFF7F8795.toInt() else 0xFF758196.toInt()) }
            else {
                field.text = (if (shown) buf.toString() else "\u2022".repeat(buf.length)) + "\u2502"
                field.setTextColor(if (darkTheme) 0xFFF1F3F7.toInt() else 0xFF1D2736.toInt())
            }
        }
        refresh()
        inputBuf = buf
        panel.addView(field, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })
        val keyboard = LKeyboard(act, darkTheme, password, { buf.append(it); refresh() },
            { if (buf.isNotEmpty()) { buf.deleteCharAt(buf.length - 1); refresh() } },
            { shown = it; refresh() }, 34, scale)
        kb = keyboard
        panel.addView(keyboard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        // If the launcher keyboard does not work for someone, a normal Android text box with the system keyboard is one press away.
        val edit = android.widget.EditText(act).apply {
            visibility = View.GONE; setSingleLine(true); textSize = 21f * scale
            setTextColor(if (darkTheme) 0xFFF1F3F7.toInt() else 0xFF1D2736.toInt())
            setPadding(dp(18), dp(12), dp(18), dp(12))
            background = field.background
            inputType = if (password) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_CLASS_TEXT
            setHint(hint)
        }
        panel.addView(edit, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })
        val sys = TextView(act).apply {
            text = "Use the Android keyboard instead"; textSize = 14f; gravity = Gravity.CENTER
            isFocusable = true; isClickable = true
            setPadding(dp(18), dp(8), dp(18), dp(8))
            fun paint(has: Boolean) {
                background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(if (has) 0xFFF2F2F5.toInt() else 0x00000000) }
                setTextColor(if (has) 0xFF111111.toInt() else if (darkTheme) 0xFF9AA3B2.toInt() else 0xFF5C687A.toInt())
            }
            paint(false)
            setOnFocusChangeListener { _, has -> paint(has) }
        }
        sys.setOnClickListener {
            edit.setText(buf); edit.setSelection(edit.text.length)
            field.visibility = View.GONE; keyboard.visibility = View.GONE; sys.visibility = View.GONE
            edit.visibility = View.VISIBLE
            edit.addTextChangedListener(object : android.text.TextWatcher {
                override fun afterTextChanged(e: android.text.Editable?) { buf.setLength(0); buf.append(e?.toString() ?: "") }
                override fun beforeTextChanged(x: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(x: CharSequence?, a: Int, b: Int, c: Int) {}
            })
            dlg.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
            edit.requestFocus()
            (act.getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).showSoftInput(edit, 0)
        }
        panel.addView(sys, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(4) })
        first.add(sys)
        // A USB keyboard works too.
        dlg.setOnKeyListener { _, code, ev ->
            if (edit.visibility == View.VISIBLE) false
            else if (ev.action != android.view.KeyEvent.ACTION_DOWN) false
            else if (code == android.view.KeyEvent.KEYCODE_DEL) { if (buf.isNotEmpty()) { buf.deleteCharAt(buf.length - 1); refresh() }; true }
            else if (code != android.view.KeyEvent.KEYCODE_ENTER && code != android.view.KeyEvent.KEYCODE_DPAD_CENTER && code != android.view.KeyEvent.KEYCODE_NUMPAD_ENTER && ev.unicodeChar >= 32 && !ev.isCtrlPressed) {
                buf.append(ev.unicodeChar.toChar()); refresh(); true
            } else false
        }
        return this
    }

    fun text(): String = inputBuf?.toString() ?: ""

    /** Adds a button. The action runs, then the dialog closes. */
    // Message pop-ups (no keyboard, no list) show their choices as full-width rows like the reference launcher: plain text, white pill when selected.
    private val rowMode get() = darkTheme && kb == null && listBox == null && inputBuf == null

    private var pairRow: LinearLayout? = null

    /** side = true puts this button next to the previous side button in one row (two equal halves) instead of under it. */
    fun button(label: String, primary: Boolean = false, side: Boolean = false, action: () -> Unit = {}): TvDialog {
        val rows = rowMode
        if (rows) { buttons.orientation = LinearLayout.VERTICAL; buttons.gravity = Gravity.START }
        val b = TextView(act).apply {
            text = label; textSize = (if (rows) 15f else 14.5f) * scale; gravity = if (rows) (Gravity.START or Gravity.CENTER_VERTICAL) else Gravity.CENTER
            if (rows) { setPadding(dp(12), 0, dp(12), 0); minHeight = dp(42); if (side) gravity = Gravity.CENTER; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
            else setPadding(dp(18), dp(8), dp(18), dp(8))
            isFocusable = true; isClickable = true; isFocusableInTouchMode = true
            fun paint(has: Boolean) {
                background = GradientDrawable().apply {
                    cornerRadius = dp(if (rows) 13 else 14).toFloat()
                    setColor(if (has) (if (rows) 0xF5FFFFFF.toInt() else 0xFFF2F2F5.toInt()) else if (rows) 0x00000000 else if (primary) 0xFF0A84FF.toInt() else if (darkTheme) 0xE5262D38.toInt() else 0x228191A5)
                }
                setTextColor(if (has) 0xFF111111.toInt() else if (primary || darkTheme) 0xFFF1F3F7.toInt() else 0xFF354257.toInt())
                val g = if (rows) 1.04f else 1.06f
                animate().scaleX(if (has) g else 1f).scaleY(if (has) g else 1f).setDuration(120).start()
            }
            paint(false)
            setOnFocusChangeListener { _, has -> paint(has) }
            setOnClickListener { action(); dlg.dismiss() }   // action first: closing also fires the dismiss listener
        }
        if (rows && side) {
            val pr = pairRow ?: LinearLayout(act).apply {
                orientation = LinearLayout.HORIZONTAL; clipChildren = false; clipToPadding = false
                buttons.addView(this, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2) })
            }.also { pairRow = it }
            pr.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { if (pr.childCount > 0) leftMargin = dp(6) })
        }
        else if (rows) buttons.addView(b, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2) })
        else buttons.addView(b, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(10) })
        first.add(b)
        return this
    }

    /** The real icon of an app in front of the title (for the app menu). */
    fun withAppIcon(d: android.graphics.drawable.Drawable?): TvDialog {
        val head = panel.getChildAt(0) as? LinearLayout ?: return this
        val iv = android.widget.ImageView(act).apply {
            setImageDrawable(d); scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            clipToOutline = true
            outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(v: View, o: android.graphics.Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(11).toFloat()) }
            }
        }
        head.addView(iv, 0, LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(12) })
        return this
    }

    private var wide = false

    /** Puts your own view (for example a grid of pictures) under the text, before the buttons. The first focusable thing in it gets the focus. */
    fun withContent(v: View): TvDialog {
        wide = true
        panel.addView(v, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        contentView = v
        return this
    }
    private var contentView: View? = null
    private var glass = false

    /** Glass look like the Control Center: the screen behind is blurred inside the card, with a dark tint, a gloss on top and a thin bright edge. */
    fun glass(): TvDialog { glass = true; return this }

    // Paints the blurred picture of the screen so that it lines up with where the card really is on the screen.
    private class GlassBackdrop(val panel: View, val bmp: android.graphics.Bitmap, val sw: Int, val sh: Int) : android.graphics.drawable.Drawable() {
        private val p = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
        private val dst = android.graphics.Rect(0, 0, sw, sh)
        private val clip = android.graphics.Path()
        var radius = 0f
        override fun draw(c: android.graphics.Canvas) {
            val loc = IntArray(2); panel.getLocationOnScreen(loc)
            clip.reset(); clip.addRoundRect(android.graphics.RectF(bounds), radius, radius, android.graphics.Path.Direction.CW)
            c.save(); c.clipPath(clip); c.translate(-loc[0].toFloat(), -loc[1].toFloat()); c.drawBitmap(bmp, null, dst, p); c.restore()
        }
        override fun setAlpha(a: Int) { p.alpha = a }
        override fun setColorFilter(f: android.graphics.ColorFilter?) { p.colorFilter = f }
        @Suppress("DEPRECATION") override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
    }

    // A soft blur of the screen: shrink it a lot, then smooth it twice (a simple box blur on the small picture).
    private fun blurredScreen(): android.graphics.Bitmap? = runCatching {
        val a = act as? android.app.Activity ?: return null
        val decor = a.window.decorView
        val sw = decor.width.coerceAtLeast(1); val sh = decor.height.coerceAtLeast(1)
        val w = sw / 12 + 1; val h = sh / 12 + 1
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp); c.scale(w.toFloat() / sw, h.toFloat() / sh); decor.draw(c)
        val px = IntArray(w * h); bmp.getPixels(px, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        repeat(3) {
            for (horizontal in booleanArrayOf(true, false)) {
                val (src, out) = if (horizontal) px to tmp else tmp to px
                val len = if (horizontal) w else h; val lines = if (horizontal) h else w
                for (l in 0 until lines) for (i in 0 until len) {
                    var r = 0; var g = 0; var b = 0; var n = 0
                    for (k in -2..2) { val j = (i + k).coerceIn(0, len - 1); val v = if (horizontal) src[l * w + j] else src[j * w + l]; r += v shr 16 and 255; g += v shr 8 and 255; b += v and 255; n++ }
                    val o = (255 shl 24) or (r / n shl 16) or (g / n shl 8) or (b / n)
                    if (horizontal) out[l * w + i] = o else out[i * w + l] = o
                }
            }
        }
        bmp.setPixels(px, 0, w, 0, 0, w, h); bmp
    }.getOrNull()

    /**
     * A "What's new" card for the update pop-up: a small heading, then one row per change with a blue check circle,
     * a bold short title (the words before a colon, if there are any) and the rest in grey. Shown inside a softly lighter panel.
     */
    fun withNotes(points: List<String>): TvDialog {
        if (points.isEmpty()) return this
        wide = true
        panel.addView(TextView(act).apply {
            text = "WHAT'S NEW"; textSize = 11f * scale; letterSpacing = 0.12f
            setTextColor(0xFF8E8E93.toInt()); typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(14); bottomMargin = dp(6) })
        val card = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(if (darkTheme) 0x1FFFFFFF else 0x14000000); setStroke(maxOf(1, dp(1)), if (darkTheme) 0x22FFFFFF else 0x11000000) }
        }
        for (p in points) {
            val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.TOP }
            // Blue circle with a white tick, drawn in code.
            row.addView(object : View(act) {
                override fun onDraw(c: android.graphics.Canvas) {
                    val pt = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                    pt.shader = android.graphics.LinearGradient(0f, 0f, 0f, height.toFloat(), 0xFF4DA3FF.toInt(), 0xFF0A6CFF.toInt(), android.graphics.Shader.TileMode.CLAMP)
                    c.drawCircle(width / 2f, height / 2f, width / 2f, pt); pt.shader = null
                    pt.color = 0x55FFFFFF; c.drawOval(android.graphics.RectF(width * 0.16f, height * 0.04f, width * 0.84f, height * 0.5f), pt)
                    pt.color = Color.WHITE; pt.style = android.graphics.Paint.Style.STROKE; pt.strokeWidth = width * 0.13f
                    pt.strokeCap = android.graphics.Paint.Cap.ROUND; pt.strokeJoin = android.graphics.Paint.Join.ROUND
                    val path = android.graphics.Path()
                    path.moveTo(width * 0.28f, height * 0.52f); path.lineTo(width * 0.44f, height * 0.67f); path.lineTo(width * 0.73f, height * 0.35f)
                    c.drawPath(path, pt)
                }
            }, LinearLayout.LayoutParams(dp(20), dp(20)).apply { topMargin = dp(1); rightMargin = dp(12) })
            val colon = p.indexOf(": ")
            val title = if (colon in 3..38) p.substring(0, colon) else ""
            val body = if (title.isNotEmpty()) p.substring(colon + 2) else p
            val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
            if (title.isNotEmpty()) col.addView(TextView(act).apply {
                text = title; textSize = 14f * scale; setTextColor(if (darkTheme) Color.WHITE else 0xFF1D2736.toInt())
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            })
            col.addView(TextView(act).apply {
                text = body; textSize = (if (title.isNotEmpty()) 12.5f else 13.5f) * scale
                setTextColor(if (title.isNotEmpty()) 0xFF9A9AA2.toInt() else if (darkTheme) 0xFFE6E6EA.toInt() else 0xFF1D2736.toInt())
                setLineSpacing(0f, 1.05f)
            })
            row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(5); bottomMargin = dp(5) })
        }
        val sv = object : android.widget.ScrollView(act) {
            override fun onMeasure(w: Int, h: Int) = super.onMeasure(w, View.MeasureSpec.makeMeasureSpec(dp(250), View.MeasureSpec.AT_MOST))
        }.apply { addView(card); isVerticalScrollBarEnabled = false }
        panel.addView(sv, LinearLayout.LayoutParams(-1, -2))
        return this
    }

    /** A thin progress bar under the text (for downloads). Update it with setProgress. */
    fun withProgress(): TvDialog {
        val track = FrameLayout(act).apply { background = GradientDrawable().apply { cornerRadius = dp(5).toFloat(); setColor(if (darkTheme) 0x33FFFFFF else 0x338191A5) } }
        val fill = View(act).apply { background = GradientDrawable().apply { cornerRadius = dp(5).toFloat(); setColor(0xFF0A84FF.toInt()) } }
        track.addView(fill, FrameLayout.LayoutParams(0, -1))
        panel.addView(track, LinearLayout.LayoutParams(-1, dp(10)).apply { topMargin = dp(16) })
        barTrack = track; barFill = fill
        return this
    }

    /** Moves the bar (0..100) and optionally changes the text. Call it from the main thread. */
    fun setProgress(pct: Int, text: String? = null) {
        val t = barTrack; val f = barFill
        if (t != null && f != null) {
            val w = t.width * pct.coerceIn(0, 100) / 100
            f.layoutParams = (f.layoutParams as FrameLayout.LayoutParams).apply { width = w }
        }
        if (text != null) msgView?.text = text
    }

    // ---- Lists: a scrollable column of full-width rows in the same style as the buttons ----
    private var listBox: LinearLayout? = null

    private fun listArea(): LinearLayout {
        listBox?.let { return it }
        val lb = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        // Never taller than about 300 dp: longer lists scroll.
        val sv = object : android.widget.ScrollView(act) {
            override fun onMeasure(w: Int, h: Int) = super.onMeasure(w, View.MeasureSpec.makeMeasureSpec(dp(230), View.MeasureSpec.AT_MOST))
        }.apply { addView(lb); isVerticalScrollBarEnabled = false; clipToPadding = false }
        panel.addView(sv, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        listBox = lb
        return lb
    }

    private fun listRow(label: String, ticked: Boolean?, focusFirst: Boolean, onClick: (TextView) -> Unit): TextView {
        val t = TextView(act).apply {
            text = (if (ticked == true) "\u2713  " else if (ticked == false) "     " else "") + label
            textSize = 15f * scale; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            setPadding(dp(12), 0, dp(12), 0)
            minHeight = dp(42); gravity = Gravity.CENTER_VERTICAL   // rows are 42 dp high, like the reference launcher lists
            isFocusable = true; isClickable = true; isFocusableInTouchMode = true
            fun paint(has: Boolean) {
                // Same colours as the rows on the Settings pages.
                background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(if (has) 0xF5FFFFFF.toInt() else if (darkTheme) 0x00000000 else 0x188191A5) }   // plain text until selected, then a white pill
                setTextColor(if (has) 0xFF111111.toInt() else if (darkTheme) 0xFFF1F3F7.toInt() else 0xFF1D2736.toInt())
            }
            paint(false)
            setOnFocusChangeListener { _, has -> paint(has) }
            setOnClickListener { onClick(this) }
        }
        listArea().addView(t, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(3) })
        if (focusFirst) first.add(0, t)
        return t
    }

    /** A list of choices. Picking one runs onPick(index) and closes the dialog. selected = the current choice (gets the focus and a tick). */
    fun items(labels: List<String>, selected: Int = -1, onPick: (Int) -> Unit): TvDialog {
        labels.forEachIndexed { i, l ->
            listRow(l, if (selected >= 0) i == selected else null, i == maxOf(selected, 0)) { onPick(i); dlg.dismiss() }
        }
        return this
    }

    /** A list of tick rows. OK ticks or unticks a row (the dialog stays open); the result is read from the checked array. */
    fun checks(labels: List<String>, checked: BooleanArray): TvDialog {
        labels.forEachIndexed { i, l ->
            listRow(l, checked[i], i == 0) { t -> checked[i] = !checked[i]; t.text = (if (checked[i]) "\u2713  " else "     ") + l }
        }
        return this
    }

    companion object {
        private val saved = java.util.WeakHashMap<ViewGroup, Int>()
        private val depth = java.util.WeakHashMap<ViewGroup, Int>()
        private fun lockBackground(h: ViewGroup) {
            val d = depth[h] ?: 0
            if (d == 0) { saved[h] = h.descendantFocusability; h.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS }
            depth[h] = d + 1
        }
        private fun unlockBackground(h: ViewGroup) {
            val d = (depth[h] ?: 1) - 1
            depth[h] = d
            if (d <= 0) { h.descendantFocusability = saved[h] ?: ViewGroup.FOCUS_BEFORE_DESCENDANTS; depth.remove(h); saved.remove(h) }
        }
    }

    private var userDismiss: (() -> Unit)? = null
    fun onDismiss(r: () -> Unit): TvDialog { userDismiss = r; return this }
    fun dismiss() { if (dlg.isShowing) dlg.dismiss() }

    private fun firstFocusable(g: ViewGroup): View? {
        for (i in 0 until g.childCount) { val c = g.getChildAt(i); if (c.isFocusable) return c; if (c is ViewGroup) firstFocusable(c)?.let { return it } }
        return null
    }

    fun show(): TvDialog {
        panel.addView(buttons, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        if (glass && darkTheme) {
            val shot = blurredScreen()
            val layers = ArrayList<android.graphics.drawable.Drawable>()
            val dm = act.resources.displayMetrics
            if (shot != null) layers.add(GlassBackdrop(panel, shot, dm.widthPixels, dm.heightPixels).apply { radius = dp(28).toFloat() })
            layers.add(GradientDrawable().apply { setColor(0x9914141A.toInt()); cornerRadius = dp(28).toFloat() })
            // Gloss: a soft white sheen over the top of the card, fading out.
            layers.add(GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0x30FFFFFF, 0x00FFFFFF, 0x00FFFFFF)).apply { cornerRadius = dp(28).toFloat() })
            layers.add(GradientDrawable().apply { setColor(Color.TRANSPARENT); cornerRadius = dp(28).toFloat(); setStroke(maxOf(1, dp(1)), 0x44FFFFFF) })
            panel.background = android.graphics.drawable.LayerDrawable(layers.toTypedArray())
        }
        dlg.setContentView(panel)
        dlg.window?.apply {
            if (overlay) setType(if (android.os.Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE)
            // Cap width and leave a clear margin so this reads as a dialog, not another full screen.
            setLayout(minOf((if (kb != null) dp(540) else if (wide) dp(470) else if (listBox != null || rowMode) dp(380) else dp(430)) * scale, (act.resources.displayMetrics.widthPixels - dp(60)).toFloat()).toInt(), WindowManager.LayoutParams.WRAP_CONTENT)
            setGravity(Gravity.CENTER)
            setDimAmount(0.45f)
            // The system keyboard stays hidden unless "Use the Android keyboard instead" is chosen.
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
            // Real glass: the screen behind the panel is blurred (Android 12 and later).
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                attributes = attributes.apply { blurBehindRadius = 40 }
            }
        }
        // While a pop-up is open, nothing behind it can take the focus: the arrow keys only move inside the pop-up.
        val host = (act as? android.app.Activity)?.window?.decorView as? ViewGroup
        if (host != null) lockBackground(host)
        dlg.setOnDismissListener { if (host != null) unlockBackground(host); userDismiss?.invoke() }
        dlg.show()
        (kb?.firstKey() ?: contentView?.let { cv -> (cv as? ViewGroup)?.let { g -> firstFocusable(g) } } ?: first.firstOrNull())?.requestFocus()
        // Pop-up animation (Settings > Animations > Pop-up animations): the card grows in and its rows rise one after another.
        if (act.getSharedPreferences("home", Context.MODE_PRIVATE).getBoolean("anim_popup", true)) {
            // Exactly the reference launcher opening: the card grows from 90% over 280 ms while it fades in over 200 ms,
            // then up to 7 rows rise 6 dp one after another (24 ms apart).
            val grow = android.view.animation.PathInterpolator(0.32f, 0.72f, 0f, 1f)
            val fade = android.view.animation.PathInterpolator(0.23f, 1f, 0.32f, 1f)
            panel.alpha = 0f; panel.scaleX = 0.9f; panel.scaleY = 0.9f
            panel.animate().scaleX(1f).scaleY(1f).setDuration(280).setInterpolator(grow).start()
            android.animation.ObjectAnimator.ofFloat(panel, View.ALPHA, 0f, 1f).apply { duration = 200; interpolator = fade; start() }
            val rows = ArrayList<View>()
            for (i in 0 until panel.childCount) {
                val c = panel.getChildAt(i)
                if (c is android.widget.ScrollView && listBox != null) { for (j in 0 until listBox!!.childCount) rows.add(listBox!!.getChildAt(j)) } else rows.add(c)
            }
            rows.take(7).forEachIndexed { n, v ->
                v.alpha = 0f; v.translationY = dp(6).toFloat()
                android.animation.ObjectAnimator.ofFloat(v, View.ALPHA, 0f, 1f).apply { startDelay = 40L + 24L * n; duration = 220; interpolator = grow; start() }
                android.animation.ObjectAnimator.ofFloat(v, View.TRANSLATION_Y, dp(6).toFloat(), 0f).apply { startDelay = 40L + 24L * n; duration = 220; interpolator = grow; start() }
            }
        }
        return this
    }
}
