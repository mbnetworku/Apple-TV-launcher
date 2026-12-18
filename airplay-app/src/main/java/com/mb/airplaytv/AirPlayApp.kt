package com.mb.airplaytv

import android.app.Application
import android.content.Intent
import android.os.Build
import com.mb.airplay.AirPlayHost

/** Starts the AirPlay receiver (and the small background service that keeps it alive) whenever the app's process starts. */
class AirPlayApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Switching AirPlay off in the app also stops the background service (and its notification); on starts it again.
        AirPlayHost.onEnabledChanged = { on ->
            runCatching {
                val i = Intent(this, AirPlayService::class.java)
                if (!on) stopService(i) else if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
            }
        }
        AirPlayHost.ensureStarted(this)
        // Not allowed in some background situations: then the receiver simply runs while the app is open.
        runCatching {
            val i = Intent(this, AirPlayService::class.java)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        }
    }
}
