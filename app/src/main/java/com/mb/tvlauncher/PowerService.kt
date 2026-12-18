package com.mb.tvlauncher

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

// A tiny accessibility service whose only job is to put the TV to sleep.
// Android does not let a normal app do that, but an accessibility service may press the system's lock/power action.
// It listens to nothing and reads nothing from the screen.
class PowerService : AccessibilityService() {
    override fun onServiceConnected() { instance = this }
    override fun onUnbind(intent: android.content.Intent?): Boolean { instance = null; return super.onUnbind(intent) }
    // Android shows "App isn't available" (SuspendedAppActivity) when something opens an app that was switched off on purpose,
    // for example the operator watchdog at every start. Press Back once to close it. Only the window name is looked at.
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && e.className?.toString()?.endsWith("SuspendedAppActivity") == true) {
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ performGlobalAction(GLOBAL_ACTION_BACK) }, 700)
        }
        // A button of Android's App info screen was asked for (see start()): look for it, only in Android's own settings windows.
        if (job != null && (e.packageName?.toString() ?: "") in SETTINGS_PACKAGES) {
            handler.removeCallbacks(tryStep); handler.postDelayed(tryStep, 400)
        }
    }

    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val tryStep = Runnable { step() }
    private val timeout = Runnable { finish("Android did not show \u201C" + (job?.label ?: "") + "\u201D for this app. " + (job?.hint ?: "")) }

    private fun clickNode(n: android.view.accessibility.AccessibilityNodeInfo): Boolean {
        var x: android.view.accessibility.AccessibilityNodeInfo? = n
        while (x != null) { if (x.isClickable && x.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)) return true; x = x.parent }
        return n.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun find(root: android.view.accessibility.AccessibilityNodeInfo, labels: List<String>): android.view.accessibility.AccessibilityNodeInfo? {
        for (l in labels) {
            val hit = root.findAccessibilityNodeInfosByText(l)?.firstOrNull { it.text?.toString()?.trim().equals(l, ignoreCase = true) }
            if (hit != null) return hit
        }
        return null
    }

    private fun step() {
        val j = job ?: return
        val root = rootInActiveWindow ?: return
        if ((root.packageName?.toString() ?: "") !in SETTINGS_PACKAGES) return
        val node = find(root, if (stage == 0) listOf(j.label) else listOf("OK", "Yes", "Force stop", "Disable app", "Delete"))
        if (node == null) return
        if (!clickNode(node)) return
        if (stage == 0 && j.confirm) { stage = 1; return }
        finish(j.done)
    }

    // Ends the job, tells the launcher what happened, and goes back from Android's screen to the launcher.
    private fun finish(message: String) {
        handler.removeCallbacks(timeout); handler.removeCallbacks(tryStep)
        job = null; stage = 0
        lastResult = message
        handler.postDelayed({ performGlobalAction(GLOBAL_ACTION_BACK) }, 900)
    }
    override fun onInterrupt() {}

    private class Job(val label: String, val confirm: Boolean, val done: String, val hint: String)
    private var job: Job? = null
    private var stage = 0

    companion object {
        @Volatile var instance: PowerService? = null
        @Volatile var lastResult: String? = null
        private val SETTINGS_PACKAGES = setOf("com.android.tv.settings", "com.android.settings", "com.google.android.tv.settings", "com.android.permissioncontroller", "com.google.android.permissioncontroller")

        // Presses one button of Android's App info screen: "force_stop", "clear_cache", "clear_data", "disable" or "enable".
        // Call it right before opening that screen. Returns false when the helper is not switched on.
        fun start(what: String): Boolean {
            val s = instance ?: return false
            s.handler.removeCallbacks(s.timeout)
            s.job = when (what) {
                "force_stop" -> Job("Force stop", true, "Force-stopped the app", "")
                "clear_cache" -> Job("Clear cache", false, "Cleared the cache", "")
                "clear_data" -> Job("Clear data", true, "Cleared the data", "")
                "disable" -> Job("Disable", true, "Disabled the app", "Android only allows this for system apps.")
                "enable" -> Job("Enable", false, "Enabled the app", "")
                else -> null
            }
            s.stage = 0
            if (s.job != null) s.handler.postDelayed(s.timeout, 12000)
            return s.job != null
        }

        // True when the user has switched the service on in Accessibility settings.
        fun isOn(): Boolean = instance != null

        // Puts the TV to sleep. Returns false when the service is off or the system refused.
        fun sleep(): Boolean {
            val s = instance ?: return false
            return if (android.os.Build.VERSION.SDK_INT >= 28) s.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            else s.performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)
        }
    }
}

// Fires when the Sleep Timer ends and puts the TV to sleep through the service above.
class SleepReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: android.content.Context, intent: android.content.Intent) {
        context.getSharedPreferences("home", android.content.Context.MODE_PRIVATE).edit().remove("control_center_sleep_end").apply()
        PowerService.sleep()
    }
}
