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
    private const val CHECK_EVERY_MS = 6L * 60 * 60 * 1000   // automatic checks run at most every 6 hours

    class Info(val tag: String, val version: String, val apkUrl: String, val notes: String)

    // ---- Saved choices (same preferences file as the rest of the launcher) ----
    private fun prefs(c: Context) = c.getSharedPreferences("home", Context.MODE_PRIVATE)
    fun autoOn(c: Context) = prefs(c).getBoolean("update_auto", true)
    fun setAuto(c: Context, on: Boolean) = prefs(c).edit().putBoolean("update_auto", on).apply()
    fun skippedTag(c: Context): String = prefs(c).getString("update_skip", "") ?: ""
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
                val conn = URL(LATEST_URL).openConnection() as HttpURLConnection
                conn.connectTimeout = 8000; conn.readTimeout = 8000
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                conn.setRequestProperty("User-Agent", "AppleTVHome-updater")
                if (conn.responseCode == 200) {
                    val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                    val tag = json.optString("tag_name")
                    val assets = json.optJSONArray("assets")
                    var apk = ""
                    // The release has one APK per build: the legacy build (Android 5-9) takes the file with "legacy" in its name,
                    // the modern build (Android 10+) takes the other one.
                    val isLegacy = runCatching { app.packageManager.getPackageInfo(app.packageName, 0).versionName.endsWith("-legacy") }.getOrDefault(false)
                    if (assets != null) for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        val n = a.optString("name")
                        if (n.startsWith("AppleTVHome") && n.endsWith(".apk") && n.contains("legacy", ignoreCase = true) == isLegacy) { apk = a.optString("browser_download_url"); break }
                    }
                    if (tag.isNotBlank() && apk.isNotBlank()) info = Info(tag, tag.trimStart('v', 'V'), apk, json.optString("body"))
                } else failed = true
                conn.disconnect()
            } catch (e: Exception) { failed = true }
            prefs(app).edit().putLong("update_last", System.currentTimeMillis()).apply()
            val newer = info?.takeIf { isNewer(it.version, currentVersion(app)) }
            Handler(Looper.getMainLooper()).post { onDone(newer, failed) }
        }.start()
    }

    // Called from the home screen: a quiet check when automatic updates are on and the last check is old enough.
    fun autoCheck(activity: android.app.Activity) {
        if (!autoOn(activity)) return
        if (System.currentTimeMillis() - prefs(activity).getLong("update_last", 0L) < CHECK_EVERY_MS) return
        check(activity) { info, _ ->
            if (info != null && info.tag != skippedTag(activity) && !activity.isFinishing) showPrompt(activity, info)
        }
    }

    // The pop-up: update now, later, or skip this version for good.
    fun showPrompt(activity: android.app.Activity, info: Info) {
        // First paragraph only; if it is long, cut at the end of a sentence or word and add "..." (never mid-word).
        val firstPara = info.notes.trim().replace("\r", "").substringBefore("\n\n")
        val notes = if (firstPara.length <= 260) firstPara else {
            val cut = firstPara.take(260)
            val end = maxOf(cut.lastIndexOf(". "), cut.lastIndexOf(','))
            (if (end > 120) cut.substring(0, end + 1) else cut.substringBeforeLast(' ')) + (if (end > 120 && cut[end] == '.') "" else "\u2026")
        }
        AlertDialog.Builder(activity, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setTitle("Update available: version ${info.version}")
            .setMessage("You have version ${currentVersion(activity)}." + if (notes.isNotEmpty()) "\n\n$notes" else "")
            .setPositiveButton("Update now") { _, _ -> download(activity, info) }
            .setNeutralButton("Later", null)
            .setNegativeButton("Skip this version") { _, _ ->
                prefs(activity).edit().putString("update_skip", info.tag).apply()
                Toast.makeText(activity, "Skipped. You can still update from Settings > Software update.", Toast.LENGTH_LONG).show()
            }
            .show()
    }

    // Downloads the APK with the system download manager, then opens the system installer.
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
            Toast.makeText(c, "Could not start the download", Toast.LENGTH_LONG).show(); return
        }
        Toast.makeText(c, "Downloading the update...", Toast.LENGTH_LONG).show()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) != id) return
                runCatching { app.unregisterReceiver(this) }
                val uri = dm.getUriForDownloadedFile(id)
                if (uri == null) { Toast.makeText(app, "The download did not finish", Toast.LENGTH_LONG).show(); return }
                runCatching {
                    app.startActivity(
                        Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    )
                }.onFailure { Toast.makeText(app, "Could not open the installer", Toast.LENGTH_LONG).show() }
            }
        }
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (android.os.Build.VERSION.SDK_INT >= 33) app.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED) else app.registerReceiver(receiver, filter)
    }
}
