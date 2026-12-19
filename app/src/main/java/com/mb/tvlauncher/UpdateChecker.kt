package com.mb.tvlauncher

import android.app.AlertDialog
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

// Looks for a newer launcher version in the GitHub releases, asks the user, and installs it through the system installer.
// Nothing about the user or the TV is sent: it is one plain read of the public "latest release" page.
object UpdateChecker {
    private const val LATEST_URL = "https://api.github.com/repos/mbnetworku/Apple-TV-launcher/releases/latest"
    private const val ALL_URL = "https://api.github.com/repos/mbnetworku/Apple-TV-launcher/releases?per_page=10"
    private const val CHECK_EVERY_MS = 6L * 60 * 60 * 1000   // automatic checks run at most every 6 hours

    class Info(val tag: String, val version: String, val apkUrl: String, val notes: String, val pre: Boolean = false)

    // Update channel: 0 = Production (only normal GitHub releases), 1 = Beta (also GitHub pre-releases, for testing first).
    // A test (debuggable) build starts on Beta, a released build on Production; Settings > Software update changes it.
    fun channel(c: Context): Int {
        val debuggable = (c.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
        return prefs(c).getInt("update_channel", if (debuggable) 1 else 0)
    }
    fun setChannel(c: Context, ch: Int) = prefs(c).edit().putInt("update_channel", ch).apply()
    fun channelName(ch: Int) = if (ch == 1) "Beta" else "Production"

    // ---- Saved choices (same preferences file as the rest of the launcher) ----
    private fun prefs(c: Context) = c.getSharedPreferences("home", Context.MODE_PRIVATE)
    fun autoOn(c: Context) = prefs(c).getBoolean("update_auto", true)
    fun setAuto(c: Context, on: Boolean) = prefs(c).edit().putBoolean("update_auto", on).apply()
    fun skippedTag(c: Context): String = prefs(c).getString("update_skip", "") ?: ""
    // The update that was found last time, if it is still newer than what is installed.
    fun pending(c: Context): Info? {
        val p = prefs(c); val v = p.getString("pend_ver", null) ?: return null
        if (!isNewer(v, currentVersion(c))) { clearPending(c); return null }
        return Info(p.getString("pend_tag", "") ?: "", v, p.getString("pend_apk", "") ?: "", p.getString("pend_notes", "") ?: "", p.getBoolean("pend_pre", false))
    }
    fun clearPending(c: Context) = prefs(c).edit().remove("pend_ver").remove("pend_tag").remove("pend_apk").remove("pend_notes").remove("pend_pre").apply()
    fun clearSkip(c: Context) = prefs(c).edit().remove("update_skip").apply()

    // Version of the installed launcher without the "-modern" / "-legacy" suffix, e.g. "1.2.83".
    fun currentVersion(c: Context): String =
        runCatching { c.packageManager.getPackageInfo(c.packageName, 0).versionName.substringBefore('-') }.getOrDefault("0")

    // True when "remote" (like 1.2.10) is higher than "local" (like 1.2.9), comparing the numbers part by part.
    fun isNewer(remote: String, local: String): Boolean {
        val r = remote.trimStart('v', 'V').split('.').map { it.toIntOrNull() ?: 0 }
        val l = local.trimStart('v', 'V').split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(r.size, l.size)) {
            val a = r.getOrElse(i) { 0 }; val b = l.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    // Asks GitHub in the background. onDone gets the newest release, or null, and whether the request itself failed.
    fun check(c: Context, onDone: (info: Info?, failed: Boolean) -> Unit) {
        val app = c.applicationContext
        Thread {
            var info: Info? = null
            var failed = false
            try {
                val beta = channel(app) == 1
                val conn = URL(if (beta) ALL_URL else LATEST_URL).openConnection() as HttpURLConnection
                conn.connectTimeout = 8000; conn.readTimeout = 8000
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                conn.setRequestProperty("User-Agent", "AppleTVHome-updater")
                if (conn.responseCode == 200) {
                    val text = conn.inputStream.bufferedReader().use { it.readText() }
                    // The release has one APK per build: the legacy build (Android 5-9) takes the file with "legacy" in its name,
                    // the modern build (Android 10+) takes the other one.
                    val isLegacy = runCatching { app.packageManager.getPackageInfo(app.packageName, 0).versionName.endsWith("-legacy") }.getOrDefault(false)
                    fun parse(json: JSONObject): Info? {
                        if (json.optBoolean("draft")) return null
                        val tag = json.optString("tag_name")
                        val assets = json.optJSONArray("assets")
                        var apk = ""
                        if (assets != null) for (i in 0 until assets.length()) {
                            val a = assets.getJSONObject(i)
                            val n = a.optString("name")
                            if (n.startsWith("AppleTVHome") && n.endsWith(".apk") && n.contains("legacy", ignoreCase = true) == isLegacy) { apk = a.optString("browser_download_url"); break }
                        }
                        return if (tag.isNotBlank() && apk.isNotBlank()) Info(tag, tag.trimStart('v', 'V'), apk, json.optString("body"), json.optBoolean("prerelease")) else null
                    }
                    if (beta) {
                        // Beta: the highest version among all recent releases, pre-releases included.
                        val arr = org.json.JSONArray(text)
                        for (i in 0 until arr.length()) {
                            val c = parse(arr.getJSONObject(i)) ?: continue
                            if (info == null || isNewer(c.version, info.version)) info = c
                        }
                    } else info = parse(JSONObject(text))
                } else failed = true
                conn.disconnect()
            } catch (e: Exception) { failed = true }
            prefs(app).edit().putLong("update_last", System.currentTimeMillis()).apply()
            val newer = info?.takeIf { isNewer(it.version, currentVersion(app)) }
            // Remember a waiting update so the Settings row and the notification bell at the top can show it (cleared when up to date).
            if (newer != null) prefs(app).edit().putString("pend_tag", newer.tag).putString("pend_ver", newer.version).putString("pend_apk", newer.apkUrl).putString("pend_notes", newer.notes).putBoolean("pend_pre", newer.pre).apply()
            else if (!failed) clearPending(app)
            Handler(Looper.getMainLooper()).post { onDone(newer, failed) }
        }.start()
    }

    // Called from the home screen: a quiet check when automatic updates are on and the last check is old enough.
    fun autoCheck(activity: android.app.Activity, after: () -> Unit = {}) {
        if (!autoOn(activity)) return
        if (System.currentTimeMillis() - prefs(activity).getLong("update_last", 0L) < CHECK_EVERY_MS) return
        check(activity) { info, _ ->
            after()
            if (info != null && info.tag != skippedTag(activity) && !activity.isFinishing) showPrompt(activity, info)
        }
    }

    // The pop-up: update now, later, or skip this version for good.
    fun showPrompt(activity: android.app.Activity, info: Info) {
        // A short "What's new" list taken from the release notes on GitHub.
        val pts = com.mb.airplay.ReleaseNotes.points(info.notes)
        val plain = if (pts.isEmpty()) com.mb.airplay.ReleaseNotes.whatsNew(info.notes) else ""   // no bullets: first paragraph as text
        com.mb.airplay.TvDialog(activity, "Version ${info.version} is available" + if (info.pre) " (beta)" else "",
            "You have ${currentVersion(activity)}." + if (plain.isNotEmpty()) "\n\n$plain" else "")
            .withAppIcon(try { activity.packageManager.getApplicationIcon(activity.packageName) } catch (e: Exception) { null })
            .withNotes(pts)
            .glass()
            .button("Update now", primary = true, side = true) { startInstall(activity, info) }
            .button("Later", side = true)
            .button("Skip", side = true) {
                prefs(activity).edit().putString("update_skip", info.tag).apply()
                LToast.show(activity, "Skipped. You can still update from Settings > Software update.")
            }.show()
    }

    // Downloads the APK with the system download manager, then opens the system installer.
    // Called by InstallResultReceiver with the system installer's answer (PackageInstaller.STATUS_*).
    @Volatile var onInstallStatus: ((Int, String) -> Unit)? = null

    // The update, all inside the launcher: a glass progress card while it downloads, then the system installer (PackageInstaller)
    // does the install. Android asks for one confirmation the first time; after that Android 12+ may update without asking.
    fun startInstall(activity: android.app.Activity, info: Info) {
        PowerService.expectInstall()   // the helper presses Android's Install question for the user (if it is switched on)
        val app = activity.applicationContext
        val ui = Handler(Looper.getMainLooper())
        var cancelled = false
        val dlg = com.mb.airplay.TvDialog(activity, "Updating to version ${info.version}", "Starting the download\u2026").withProgress()
        dlg.button("Cancel") { cancelled = true }
        dlg.show()
        onInstallStatus = { status, message ->
            when (status) {
                android.content.pm.PackageInstaller.STATUS_PENDING_USER_ACTION -> dlg.dismiss()   // Android's own confirmation is on screen now
                android.content.pm.PackageInstaller.STATUS_SUCCESS -> {}
                else -> { dlg.dismiss(); LToast.show(activity, "The update could not be installed" + if (message.isNotBlank()) " ($message)" else "") }
            }
        }
        Thread {
            try {
                val file = java.io.File(app.cacheDir, "update.apk")
                val conn = URL(info.apkUrl).openConnection() as HttpURLConnection
                conn.connectTimeout = 15000; conn.readTimeout = 30000
                conn.setRequestProperty("User-Agent", "AppleTVHome-updater")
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
                            val txt = "Downloading\u2026 " + (if (total > 0) "$pct%  (${done / 1_000_000} of ${total / 1_000_000} MB)" else "${done / 1_000_000} MB")
                            ui.post { dlg.setProgress(pct, txt) }
                        }
                    }
                } }
                conn.disconnect()
                ui.post { dlg.setProgress(100, "Installing\u2026 Android may ask you to confirm once.") }
                val installer = app.packageManager.packageInstaller
                val params = android.content.pm.PackageInstaller.SessionParams(android.content.pm.PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                params.setAppPackageName(app.packageName)
                if (android.os.Build.VERSION.SDK_INT >= 31) params.setRequireUserAction(android.content.pm.PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                val sid = installer.createSession(params)
                installer.openSession(sid).use { s ->
                    file.inputStream().use { i -> s.openWrite("update", 0, file.length()).use { o -> i.copyTo(o); s.fsync(o) } }
                    val pending = android.app.PendingIntent.getBroadcast(app, sid,
                        Intent(app, InstallResultReceiver::class.java).setAction("com.mb.appletvlauncher.INSTALL_RESULT"),
                        android.app.PendingIntent.FLAG_UPDATE_CURRENT or (if (android.os.Build.VERSION.SDK_INT >= 31) android.app.PendingIntent.FLAG_MUTABLE else 0))
                    s.commit(pending.intentSender)
                }
            } catch (e: Exception) {
                // Anything went wrong: fall back to the plain download + system installer.
                ui.post { dlg.dismiss(); download(activity, info) }
            }
        }.start()
    }

    private fun download(c: Context, info: Info) {
        val app = c.applicationContext
        val dm = app.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val id = runCatching {
            dm.enqueue(
                DownloadManager.Request(Uri.parse(info.apkUrl))
                    .setTitle("Apple TV Home ${info.version}")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalFilesDir(app, Environment.DIRECTORY_DOWNLOADS, "AppleTVHome-${info.version}.apk")
            )
        }.getOrElse {
            LToast.show(c, "Could not start the download"); return
        }
        LToast.show(c, "Downloading the update...")
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) != id) return
                runCatching { app.unregisterReceiver(this) }
                val uri = dm.getUriForDownloadedFile(id)
                if (uri == null) { LToast.show(app, "The download did not finish"); return }
                runCatching {
                    app.startActivity(
                        Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    )
                }.onFailure { LToast.show(app, "Could not open the installer") }
            }
        }
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (android.os.Build.VERSION.SDK_INT >= 33) app.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED) else app.registerReceiver(receiver, filter)
    }
}
