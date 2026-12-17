package com.devmode.tv

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast

/**
 * Helper that waits on the About screen of Settings, finds the "Build" item
 * and clicks it 7 times - exactly what you would do by hand with the remote.
 */
class ClickService : AccessibilityService() {

    companion object {
        // Set to true by MainActivity when it opens the About screen for us.
        @Volatile var armed = false
        @Volatile var instance: ClickService? = null
    }

    private val handler = Handler(Looper.getMainLooper())
    private var running = false   // true while the 7 clicks are in progress
    private var scrollTries = 0   // how many times we scrolled looking for "Build"

    override fun onServiceConnected() { instance = this }
    override fun onUnbind(intent: Intent?): Boolean { instance = null; return super.onUnbind(intent) }
    override fun onInterrupt() {}

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Only act when the app asked for it, and only once at a time.
        if (!armed || running) return
        val root = rootInActiveWindow ?: return
        val build = findBuildItem(root)
        if (build != null) {
            running = true
            clickSeven(0)
        } else if (scrollTries < 15) {
            // "Build" may be below the visible part of the list: scroll down and look again.
            scrollTries++
            scrollDown(root)
        }
    }

    // Click the Build item, one click every 350 ms, 7 times in total.
    private fun clickSeven(done: Int) {
        if (done >= 7) {
            armed = false
            running = false
            scrollTries = 0
            // Give the system a moment to switch the setting on, then show Developer options.
            handler.postDelayed({
                try {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (e: Exception) {
                    Toast.makeText(this, "Done - look for Developer options in Settings", Toast.LENGTH_LONG).show()
                }
            }, 1200)
            return
        }
        // Look the item up again each time because the screen refreshes after every click.
        val item = rootInActiveWindow?.let { findBuildItem(it) }
        if (item != null) clickNodeOrParent(item)
        handler.postDelayed({ clickSeven(done + 1) }, 350)
    }

    // Find the row called "Build" / "Build number" (exact names first, then anything with "build").
    private fun findBuildItem(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val exact = listOf("build", "build number", "android tv os build", "os build")
        var loose: AccessibilityNodeInfo? = null
        val stack = ArrayDeque<AccessibilityNodeInfo>()
        stack.add(root)
        while (stack.isNotEmpty()) {
            val n = stack.removeLast()
            val t = n.text?.toString()?.trim()?.lowercase()
            if (t != null) {
                if (t in exact) return n
                if (loose == null && t.contains("build") && t.length < 30) loose = n
            }
            for (i in 0 until n.childCount) n.getChild(i)?.let { stack.add(it) }
        }
        return loose
    }

    // Click the node, or the nearest parent that can be clicked (the whole row).
    private fun clickNodeOrParent(node: AccessibilityNodeInfo) {
        var n: AccessibilityNodeInfo? = node
        while (n != null) {
            if (n.isClickable) { n.performAction(AccessibilityNodeInfo.ACTION_CLICK); return }
            n = n.parent
        }
        node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    // Scroll the first scrollable list on screen down by one page.
    private fun scrollDown(root: AccessibilityNodeInfo) {
        val stack = ArrayDeque<AccessibilityNodeInfo>()
        stack.add(root)
        while (stack.isNotEmpty()) {
            val n = stack.removeLast()
            if (n.isScrollable && n.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) return
            for (i in 0 until n.childCount) n.getChild(i)?.let { stack.add(it) }
        }
    }
}
