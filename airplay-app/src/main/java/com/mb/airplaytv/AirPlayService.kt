package com.mb.airplaytv

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.mb.airplay.AirPlayHost
import com.mb.airplay.Prefs
import com.mb.airplayreceiver.R

/**
 * Keeps the AirPlay receiver running in the background, so iPhones, iPads and Macs can always see the TV.
 * It shows one small notification ("AirPlay is on") because Android requires that for a service that stays on.
 * When AirPlay is switched off in the app's settings the service stops itself.
 */
class AirPlayService : Service() {
    override fun onCreate() {
        super.onCreate()
        val n = buildNotification()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(1, n)
        AirPlayHost.ensureStarted(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Prefs.enabled(this)) { stopSelf(); return START_NOT_STICKY }
        AirPlayHost.ensureStarted(this)
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(): Notification {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("airplay", "AirPlay", NotificationManager.IMPORTANCE_MIN))
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "airplay") else @Suppress("DEPRECATION") Notification.Builder(this)
        return b.setSmallIcon(R.drawable.ic_airplay).setContentTitle("AirPlay is on")
            .setContentText("This TV can be found by iPhones, iPads and Macs.").setOngoing(true).build()
    }
}
