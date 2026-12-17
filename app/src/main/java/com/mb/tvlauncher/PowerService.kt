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
    }
    override fun onInterrupt() {}

    companion object {
        @Volatile var instance: PowerService? = null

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
