package com.mb.airplay

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInstaller
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Updates for the separate "AirPlay TV" app (the launcher has its own updater, UpdateChecker, and its AirPlay settings simply
 * open that). Reads the GitHub releases of the project, finds AirPlayTV.apk, downloads it with a progress card and installs it
 * through Android's installer. Production = normal releases, Beta = also pre-releases.
 */
object AirPlayUpdater {
    const val LAUNCHER = "com.mb.appletvlauncher"
    private const val LATEST_URL = "https://api.github.com/repos/mbnetworku/Apple-TV-launcher/releases/latest"
    private const val ALL_URL = "https://api.github.com/repos/mbnetworku/Apple-TV-launcher/releases?per_page=10"
    private const val CHECK_EVERY_MS = 6L * 60 * 60 * 1000

    class Info(val tag: String, val version: String, val apkUrl: String, val notes: String, val pre: Boolean)

    @Volatile var onInstallStatus: ((Int, String) -> Unit)? = null

    fun isLauncher(c: Context) = c.packageName == LAUNCHER

    fun current(c: Context): String =
        runCatching { c.packageManager.getPackageInfo(c.packageName, 0).versionName.substringBefore('-') }.getOrDefault("0")

    fun channel(c: Context): Int {
        val debuggable = (c.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        return Prefs.updateChannel(c, if (debuggable) 1 else 0)
    }
    fun channelName(ch: Int) = if (ch == 1) "Beta" else "Production"

    fun isNewer(remote: String, local: String): Boolean {
        val r = remote.trimStart('v', 'V').split('.').map { it.toIntOrNull() ?: 0 }
        val l = local.trimStart('v', 'V').split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(r.size, l.size)) { val a = r.getOrElse(i) { 0 }; val b = l.getOrElse(i) { 0 }; if (a != b) return a > b }
        return false
    }

    // Asks GitHub in the background: onDone gets the newer release (or null) and whether the request failed.
    fun check(c: Context, onDone: (Info?, Boolean) -> Unit) {
        val app = c.applicationContext
        Thread {
            var best: Info? = null
            var failed = false
            try {
                val beta = channel(app) == 1
                val conn = URL(if (beta) ALL_URL else LATEST_URL).openConnection() as HttpURLConnection
                conn.connectTimeout = 8000; conn.readTimeout = 8000
                conn.setRequestProperty("Accept", "application/vnd.github+json"); conn.setRequestProperty("User-Agent", "AirPlayTV-updater")
                if (conn.responseCode == 200) {
                    val text = conn.inputStream.bufferedReader().use { it.readText() }
                    fun parse(j: JSONObject): Info? {
                        if (j.optBoolean("draft")) return null
                        val tag = j.optString("tag_name"); val assets = j.optJSONArray("assets") ?: return null
                        for (i in 0 until assets.length()) {
                            val a = assets.getJSONObject(i); val n = a.optString("name")
                            if (n.startsWith("AirPlayTV") && n.endsWith(".apk"))
                                return Info(tag, tag.trimStart('v', 'V'), a.optString("browser_download_url"), j.optString("body"), j.optBoolean("prerelease"))
                        }
                        return null
                    }
                    if (beta) { val arr = JSONArray(text); for (i in 0 until arr.length()) { val x = parse(arr.getJSONObject(i)) ?: continue; if (best == null || isNewer(x.version, best.version)) best = x } }
                    else best = parse(JSONObject(text))
                } else failed = true
                conn.disconnect()
            } catch (e: Exception) { failed = true }
            Prefs.setUpdateLast(app, System.currentTimeMillis())
            val newer = best?.takeIf { isNewer(it.version, current(app)) }
            Handler(Looper.getMainLooper()).post { onDone(newer, failed) }
        }.start()
    }

    /** A quiet check when the app screen opens (standalone app only, at most every 6 hours, only if switched on). */
    fun autoCheck(activity: Activity) {
        if (isLauncher(activity) || !Prefs.updateAuto(activity)) return
        if (System.currentTimeMillis() - Prefs.updateLast(activity) < CHECK_EVERY_MS) return
        check(activity) { info, _ -> if (info != null && info.tag != Prefs.updateSkip(activity) && !activity.isFinishing) showPrompt(activity, info) }
    }

    fun showPrompt(activity: Activity, info: Info) {
        val pts = ReleaseNotes.points(info.notes)
        val plain = if (pts.isEmpty()) ReleaseNotes.whatsNew(info.notes) else ""   // no bullets: show the first paragraph as text
        TvDialog(activity, "Version ${info.version} is available" + if (info.pre) " (beta)" else "",
            "You have ${current(activity)}." + if (plain.isNotEmpty()) "\n\n$plain" else "")
            .withAppIcon(try { activity.packageManager.getApplicationIcon(activity.packageName) } catch (e: Exception) { null })
            .withNotes(pts)
            .glass()
            .button("Update now", primary = true, side = true) { startInstall(activity, info) }
            .button("Later", side = true)
            .button("Skip", side = true) { Prefs.setUpdateSkip(activity, info.tag) }
            .show()
    }

    // Download with a glass progress card, then Android's installer (PackageInstaller).
    fun startInstall(activity: Activity, info: Info) {
        val app = activity.applicationContext
        val ui = Handler(Looper.getMainLooper())
        var cancelled = false
        val dlg = TvDialog(activity, "Updating to version ${info.version}", "Starting the download\u2026").withProgress()
        dlg.button("Cancel") { cancelled = true }
        dlg.show()
        onInstallStatus = { status, message ->
            when (status) {
                PackageInstaller.STATUS_PENDING_USER_ACTION -> dlg.dismiss()
                PackageInstaller.STATUS_SUCCESS -> {}
                else -> { dlg.dismiss(); com.mb.tvlauncher.LToast.show(activity, "The update could not be installed" + if (message.isNotBlank()) " ($message)" else "") }
            }
        }
        Thread {
            try {
                val file = File(app.cacheDir, "update.apk")
                val conn = URL(info.apkUrl).openConnection() as HttpURLConnection
                conn.connectTimeout = 15000; conn.readTimeout = 30000
                conn.setRequestProperty("User-Agent", "AirPlayTV-updater")
                val total = conn.contentLength.toLong().takeIf { it > 0 } ?: 0L
                var done = 0L; var lastPost = 0L
                conn.inputStream.use { input -> file.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        if (cancelled) { file.delete(); return@Thread }
                        val n = input.read(buf); if (n < 0) break
                        out.write(buf, 0, n); done += n
                        val now = System.currentTimeMillis()
                        if (now - lastPost > 150) {
                            lastPost = now
                            val pct = if (total > 0) (done * 100 / total).toInt() else 0
                            ui.post { dlg.setProgress(pct, "Downloading\u2026 " + (if (total > 0) "$pct%  (${done / 1_000_000} of ${total / 1_000_000} MB)" else "${done / 1_000_000} MB")) }
                        }
                    }
                } }
                conn.disconnect()
                ui.post { dlg.setProgress(100, "Installing\u2026 Android may ask you to confirm once.") }
                val installer = app.packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                params.setAppPackageName(app.packageName)
                if (android.os.Build.VERSION.SDK_INT >= 31) params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                val sid = installer.createSession(params)
                installer.openSession(sid).use { s ->
                    file.inputStream().use { i -> s.openWrite("update", 0, file.length()).use { o -> i.copyTo(o); s.fsync(o) } }
                    val pending = PendingIntent.getBroadcast(app, sid, Intent(app, AirPlayInstallReceiver::class.java).setAction("com.mb.airplay.INSTALL_RESULT"),
                        PendingIntent.FLAG_UPDATE_CURRENT or (if (android.os.Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0))
                    s.commit(pending.intentSender)
                }
            } catch (e: Exception) {
                ui.post { dlg.dismiss(); com.mb.tvlauncher.LToast.show(activity, "Could not download the update. Is the TV online?") }
            }
        }.start()
    }
}

/** Receives the system installer's answer for an AirPlay TV update. */
class AirPlayInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: ""
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @Suppress("DEPRECATION") val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
            if (confirm != null) runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        Handler(Looper.getMainLooper()).post { AirPlayUpdater.onInstallStatus?.invoke(status, message) }
    }
}
