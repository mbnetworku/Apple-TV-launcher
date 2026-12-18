package com.mb.airplay

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * The launcher's own on-screen keyboard (glass keys that light up white when selected), used instead of
 * Android's keyboard so typing a name or password looks like the rest of the launcher.
 * Moves with the arrow keys; OK types the key. The Shift key goes round: one capital letter, then Caps Lock, then off.
 */
class LKeyboard(
    private val ctx: Context,
    private val dark: Boolean,
    private val allowShow: Boolean,                 // show a Show / Hide key (for passwords)
    private val onChar: (String) -> Unit,
    private val onBackspace: () -> Unit,
    private val onShowToggle: (Boolean) -> Unit,
    private val keyH: Int = 34,
    private val scale: Float = 1f                   // Settings > Appearance > Pop-up size
) : LinearLayout(ctx) {

    private var symbols = false
    private var capsMode = 0       // 0 = lower case, 1 = the next letter is a capital, 2 = Caps Lock
    private var shown = false
    private var firstKeyView: View? = null

    private fun dp(v: Int) = Ui.dp(ctx, v)

    init {
        orientation = VERTICAL
        render()
    }

    fun firstKey(): View? = firstKeyView

    private fun row(keys: List<Triple<String, Float, () -> Unit>>): LinearLayout {
        val r = LinearLayout(ctx).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER }
        keys.forEach { (label, weight, action) ->
            // Shift lights up blue while it is armed (one capital or Caps Lock).
            val armed = (label == "⇧" && capsMode == 1) || label == "CAPS"
            val k = TextView(ctx).apply {
                text = label; textSize = (if (label.length > 3) 13f else 16f) * scale; gravity = Gravity.CENTER; maxLines = 1
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                isFocusable = true; isClickable = true
                fun paint(has: Boolean) {
                    background = GradientDrawable().apply {
                        cornerRadius = dp(10).toFloat()
                        setColor(if (has) 0xFFF2F2F5.toInt() else if (armed) 0xFF0A84FF.toInt() else if (dark) 0x33FFFFFF else 0x228191A5)
                    }
                    setTextColor(if (has) 0xFF111111.toInt() else if (armed) 0xFFFFFFFF.toInt() else if (dark) 0xFFF1F3F7.toInt() else 0xFF1D2736.toInt())
                }
                paint(false)
                setOnFocusChangeListener { _, has -> paint(has) }
                setOnClickListener { action() }
            }
            r.addView(k, LayoutParams(0, dp((keyH * scale).toInt()), weight).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
        }
        return r
    }

    // Where the focus is now (row, key), so it can go back to the same place after the keys are rebuilt.
    private fun focusPos(): Pair<Int, Int>? {
        for (i in 0 until childCount) {
            val rr = getChildAt(i) as? LinearLayout ?: continue
            for (j in 0 until rr.childCount) if (rr.getChildAt(j).hasFocus()) return i to j
        }
        return null
    }

    private fun render() {
        val keep = focusPos()
        removeAllViews()
        // A letter key: capital when Shift is armed; after one capital the keyboard goes back to lower case by itself.
        fun ch(s: String): Triple<String, Float, () -> Unit> {
            val upper = !symbols && capsMode != 0
            val t = if (upper) s.uppercase() else s
            return Triple(t, 1f) { onChar(t); if (capsMode == 1) { capsMode = 0; render() } }
        }
        val r1 = "1234567890".map { ch(it.toString()) }
        val r2 = (if (symbols) "!@#\$%^&*()" else "qwertyuiop").map { ch(it.toString()) }
        val r3 = (if (symbols) "_+=/\\:;\"'~" else "asdfghjkl-").map { ch(it.toString()) }
        val back = Triple("⌫", 1f) { onBackspace() }
        val r4 = if (symbols) "?,.<>[]{}".map { ch(it.toString()) } + back
        else listOf(Triple(if (capsMode == 2) "CAPS" else "⇧", 1f) { capsMode = (capsMode + 1) % 3; render() }) +
            "zxcvbnm.".map { ch(it.toString()) } + back
        val r5 = ArrayList<Triple<String, Float, () -> Unit>>()
        r5.add(Triple(if (symbols) "abc" else "?123", 2f) { symbols = !symbols; render() })
        r5.add(Triple("space", 5f) { onChar(" ") })
        r5.add(ch("@"))
        r5.add(if (allowShow) Triple(if (shown) "Hide" else "Show", 2f) { shown = !shown; onShowToggle(shown); render() }
               else Triple(".com", 2f) { onChar(".com") })
        listOf(r1, r2, r3, r4, r5).forEach { addView(row(it), LayoutParams(-1, -2)) }
        firstKeyView = (getChildAt(1) as LinearLayout).getChildAt(0)
        if (keep != null) {
            val rr = getChildAt(keep.first) as? LinearLayout
            rr?.getChildAt(minOf(keep.second, rr.childCount - 1))?.requestFocus()
        }
    }
}
