package com.mb.tvlauncher

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

// A tiny accessibility service whose only job is to put the TV to sleep.
// Android does not let a normal app do that, but an accessibility service may press the system's lock/power action.
// It listens to nothing and reads nothing from the screen.
class PowerService : AccessibilityService() {
    override fun onServiceConnected() {
        instance = this
        // Remember that the user wants the helper on, so the launcher can switch it back on after an app update (see ensureOn).
        getSharedPreferences("home", MODE_PRIVATE).edit().putBoolean("helper_wanted", true).apply()
    }
    override fun onUnbind(intent: android.content.Intent?): Boolean { instance = null; return super.onUnbind(intent) }
    // Android shows "App isn't available" (SuspendedAppActivity) when something opens an app that was switched off on purpose,
    // for example the operator watchdog at every start. Press Back once to close it (see isSuspendedAppMessage).
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && isSuspendedAppMessage(e)) {
            // The message can report itself more than once: keep one Back press waiting, so a second one never reaches the screen behind it.
            handler.removeCallbacks(closeMessage); handler.postDelayed(closeMessage, 700)
        }
        // An update that the user started from the launcher is waiting for Android's own "Install" question (see expectInstall):
        // press Install for them. Only for a few minutes after they chose Update now, and only in the system package installer.
        if (System.currentTimeMillis() < installUntil && (e.packageName?.toString() ?: "") in INSTALLER_PACKAGES) {
            handler.removeCallbacks(tryInstall); handler.postDelayed(tryInstall, 500)
        }
        // A button of Android's App info screen was asked for (see start()): look for it, only in Android's own settings windows.
        if (job != null && (e.packageName?.toString() ?: "") in SETTINGS_PACKAGES) {
            handler.removeCallbacks(tryStep); handler.postDelayed(tryStep, 400)
        }
    }

    // Tells whether this event is Android's own "App isn't available" message. Android 12 reports that window as a plain
    // android.app.Dialog of the package "android", not as SuspendedAppActivity, so the title is compared with Android's own
    // text for it (which also works in every language). Other system messages are left alone.
    private fun isSuspendedAppMessage(e: AccessibilityEvent): Boolean {
        if (e.className?.toString()?.endsWith("SuspendedAppActivity") == true) return true
        if (e.packageName?.toString() != "android") return false
        val system = android.content.res.Resources.getSystem()
        val id = system.getIdentifier("app_suspended_title", "string", "android")
        if (id == 0) return false
        val title = system.getString(id)
        return e.text.any { it?.toString() == title }
    }

    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    // Presses Back once to close the "App isn't available" message.
    private val closeMessage = Runnable { performGlobalAction(GLOBAL_ACTION_BACK) }
    private val tryStep = Runnable { step() }
    // Presses the "Install" (or, on newer Android, "Update") button of the system installer. It never presses
    // "Install anyway", "Open" or anything else, so Google Play Protect questions stay with the user.
    private val tryInstall = Runnable {
        val root = rootInActiveWindow
        if (root != null && (root.packageName?.toString() ?: "") in INSTALLER_PACKAGES) {
            val node = find(root, listOf("Install", "Update"))
            if (node != null && clickNode(node)) installUntil = 0L
        }
    }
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
        @Volatile var installUntil = 0L
        private val INSTALLER_PACKAGES = setOf("com.android.packageinstaller", "com.google.android.packageinstaller")

        // Called when the launcher starts an update: for the next 5 minutes the helper presses Install on Android's question.
        // Returns false when the helper is off (then the user presses Install themselves).
        fun expectInstall(): Boolean {
            if (instance == null) return false
            installUntil = System.currentTimeMillis() + 5 * 60_000L
            return true
        }

        // An app update switches the helper off. When Android allowed it (WRITE_SECURE_SETTINGS granted once through adb) and the user
        // had the helper on before, switch it on again. Call it when the launcher starts.
        fun ensureOn(c: android.content.Context) {
            if (instance != null) return
            if (!c.getSharedPreferences("home", android.content.Context.MODE_PRIVATE).getBoolean("helper_wanted", false)) return
            if (c.checkCallingOrSelfPermission("android.permission.WRITE_SECURE_SETTINGS") != android.content.pm.PackageManager.PERMISSION_GRANTED) return
            runCatching {
                val name = c.packageName + "/" + PowerService::class.java.name
                val cr = c.contentResolver
                val cur = android.provider.Settings.Secure.getString(cr, "enabled_accessibility_services") ?: ""
                if (!cur.split(':').contains(name)) android.provider.Settings.Secure.putString(cr, "enabled_accessibility_services", if (cur.isEmpty()) name else "$cur:$name")
                android.provider.Settings.Secure.putInt(cr, "accessibility_enabled", 1)
            }
        }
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
