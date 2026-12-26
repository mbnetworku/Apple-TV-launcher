package com.mb.airplay

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.mb.tvlauncher.LToast
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * "More apps": the other free apps by the same maker, to download from inside the launcher and AirPlay TV.
 * Nothing is downloaded by itself. The user picks an app, the newest file comes from that app's public GitHub page,
 * its name and signing certificate are checked, and Android's own installer asks before anything is installed.
 */
object MoreApps {
    private const val OWNER = "https://github.com/mbnetworku/"

    /** One app of the list. cert = SHA-256 of the certificate its public files are signed with; file = the name of the file for this TV. */
    class App(val pkg: String, val name: String, val about: String, val repo: String, val minSdk: Int, val minName: String,
              val cert: String, val icon: String, val file: () -> String)

    enum class State { BUILT_IN, TOO_OLD, GET, INSTALLED, UPDATE }

    private val ALL = listOf(
        App("com.younew.tv", "YouTV Plus", "YouTube on your TV, made simple. Easy with the remote, no account needed.",
            "YouNew", 21, "5.0", "f1a8be92252fa84d70671b85b8c2ccb93998bdce7bed821a7801604eb11e9ebe", "more_youtv") { youTvFile() },
        App("com.mbclone.tvfilemanager", "File Manager Plus", "Copy, move and open your files, play videos and connect to network computers.",
            "FileManagerPlus", 21, "5.0", "e10b89209f1c2271701dc03053597c35d7101502b43f201a780dd9ae437bca81", "more_files") { "MBFileManagerTV.apk" },
        App("com.musicplayer.lite", "Music Player", "A small, fast player for the songs on this device or a USB drive. No ads, no account.",
            "MusicPlayer", 26, "8.0", "d7313d2baf2716058ee5da85b7adaab8d7313f65343e80ab127e612ca9fb9157", "more_music") { "MusicPlayer.apk" },
        App("com.mb.airplayreceiver", "AirPlay TV", "Shows the screen of your iPhone, iPad or Mac on the TV.",
            "Apple-TV-launcher", 21, "5.0", "af66ad5a3d3efe4f1d5d34395295569be49ff049ef2b89d3bf006935b9db3318", "more_airplay") { "AirPlayTV.apk" },
        App(AirPlayUpdater.LAUNCHER, "Apple TV Home", "A clean home screen for your TV. AirPlay is built in, so it can replace AirPlay TV.",
            "Apple-TV-launcher", 21, "5.0", "af66ad5a3d3efe4f1d5d34395295569be49ff049ef2b89d3bf006935b9db3318", "more_home") {
            if (Build.VERSION.SDK_INT >= 29) "AppleTVHome.apk" else "AppleTVHome-Legacy.apk"
        }
    )

    // Newest public version of each app, filled by refresh(). Kept while the app runs, so the page opens at once the next time.
    private val latest = ConcurrentHashMap<String, String>()

    // Called by MoreAppsReceiver with the answer of Android's installer.
    @Volatile var onInstallStatus: ((Int) -> Unit)? = null

    /** Picks the YouTV Plus file for this processor. It is about half the size of the file for all processors. */
    private fun youTvFile(): String = when (Build.SUPPORTED_ABIS.firstOrNull()) {
        "arm64-v8a" -> "YouTvPlus-arm64-v8a.apk"
        "armeabi-v7a" -> "YouTvPlus-armeabi-v7a.apk"
        else -> "YouTvPlus.apk"
    }

    /** All apps of the list except the one that is showing it. */
    fun others(c: Context): List<App> = ALL.filter { it.pkg != c.packageName }

    /** The picture of an app. It ships with this app, so it also shows for apps that are not installed. */
    fun icon(c: Context, a: App): Drawable? = runCatching {
        @Suppress("DEPRECATION") c.resources.getDrawable(c.resources.getIdentifier(a.icon, "drawable", c.packageName))
    }.getOrNull()

    /** A small picture view with rounded corners, for the start of a row. */
    fun picture(c: Context, d: Drawable?): android.widget.ImageView = android.widget.ImageView(c).apply {
        setImageDrawable(d); scaleType = android.widget.ImageView.ScaleType.FIT_CENTER; clipToOutline = true
        outlineProvider = object : android.view.ViewOutlineProvider() {
            override fun getOutline(v: android.view.View, o: android.graphics.Outline) { o.setRoundRect(0, 0, v.width, v.height, v.width * 0.22f) }
        }
    }

    /** Version of the installed app without endings like "-legacy", or null when it is not installed. */
    private fun installedVersion(c: Context, a: App): String? =
        runCatching { (c.packageManager.getPackageInfo(a.pkg, 0).versionName ?: "").substringBefore('-') }.getOrNull()

    /** SHA-256 of the certificate that signed a package, as lower-case hex. */
    @Suppress("DEPRECATION")
    private fun certOf(info: PackageInfo?): String? = info?.signatures?.firstOrNull()?.let { s ->
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
    }

    /** True when the installed copy has the public certificate. A private test copy has another one, and Android would refuse the public file over it. */
    @Suppress("DEPRECATION")
    private fun canUpdate(c: Context, a: App): Boolean =
        runCatching { certOf(c.packageManager.getPackageInfo(a.pkg, PackageManager.GET_SIGNATURES)) == a.cert }.getOrDefault(false)

    /** What can be done with an app on this TV right now. */
    fun state(c: Context, a: App): State {
        // The launcher has AirPlay inside. Two receivers on one TV would show up twice on the phone.
        if (a.pkg == "com.mb.airplayreceiver" && AirPlayUpdater.isLauncher(c)) return State.BUILT_IN
        val have = installedVersion(c, a)
        if (have == null) return if (Build.VERSION.SDK_INT < a.minSdk) State.TOO_OLD else State.GET
        val newest = latest[a.pkg]
        return if (newest != null && AirPlayUpdater.isNewer(newest, have) && canUpdate(c, a)) State.UPDATE else State.INSTALLED
    }

    /** The short grey text at the end of an app's row. */
    fun stateText(c: Context, a: App): String = when (state(c, a)) {
        State.BUILT_IN -> "Built in"
        State.TOO_OLD -> "Needs Android ${a.minName}"
        State.GET -> "Download"
        State.INSTALLED -> "Installed"
        State.UPDATE -> "Update to ${latest[a.pkg]}"
    }

    /** One line for the main Settings list: how many apps can still be downloaded or updated. */
    fun summary(c: Context): String {
        val states = others(c).map { state(c, it) }
        val get = states.count { it == State.GET }; val upd = states.count { it == State.UPDATE }
        return when { upd > 0 -> "$upd to update"; get > 0 -> "$get to download"; else -> "All installed" }
    }

    /** Asks each app's GitHub page for its newest version, in the background. onChange runs on the main thread when something new was learned. */
    fun refresh(c: Context, onChange: () -> Unit) {
        val app = c.applicationContext
        Thread {
            var changed = false
            for (a in others(app)) {
                if (installedVersion(app, a) == null) continue
                val v = latestVersion(a) ?: continue
                if (latest.put(a.pkg, v) != v) changed = true
            }
            if (changed) Handler(Looper.getMainLooper()).post { onChange() }
        }.start()
    }

    /** Reads the newest version from the address that ".../releases/latest" forwards to (".../releases/tag/v1.2.3"). */
    private fun latestVersion(a: App): String? = runCatching {
        val conn = URL("$OWNER${a.repo}/releases/latest").openConnection() as HttpURLConnection
        try {
            conn.instanceFollowRedirects = false
            conn.requestMethod = "HEAD"
            conn.connectTimeout = 8000; conn.readTimeout = 8000
            conn.getHeaderField("Location")?.substringAfter("/tag/", "")?.trimStart('v', 'V')?.takeIf { it.isNotBlank() }
        } finally { conn.disconnect() }
    }.getOrNull()

    /** OK was pressed on an app: offer what fits (download, update, open or uninstall). changed runs when the page should be drawn again. */
    fun press(act: Activity, a: App, changed: () -> Unit) {
        val dlg = when (state(act, a)) {
            State.BUILT_IN -> {
                val text = "AirPlay is already part of this launcher. You do not need the separate app."
                // The separate app is on this TV too: the user can remove it here.
                if (installedVersion(act, a) == null) { LToast.show(act, text); return }
                TvDialog(act, a.name, text + "\n\nIt is installed, version ${installedVersion(act, a)}.")
                    .button("Uninstall", side = true) { uninstall(act, a) }
            }
            State.TOO_OLD -> { LToast.show(act, "${a.name} needs Android ${a.minName} or newer"); return }
            State.GET -> TvDialog(act, a.name, a.about + "\n\nFree. Android asks you before it is installed.")
                .button("Download", primary = true, side = true) { startInstall(act, a, changed) }
            State.UPDATE -> TvDialog(act, a.name, "Version ${latest[a.pkg]} is available. You have ${installedVersion(act, a)}.")
                .button("Update", primary = true, side = true) { startInstall(act, a, changed) }
                .button("Open", side = true) { open(act, a) }
                .button("Uninstall", side = true) { uninstall(act, a) }
            State.INSTALLED -> TvDialog(act, a.name, a.about + "\n\nInstalled, version ${installedVersion(act, a)}.")
                .button("Open", primary = true, side = true) { open(act, a) }
                .button("Uninstall", side = true) { uninstall(act, a) }
        }
        dlg.withAppIcon(icon(act, a)).glass().button("Close", side = true).show()
    }

    /** Starts an installed app. */
    private fun open(act: Activity, a: App) {
        val pm = act.packageManager
        val i = pm.getLeanbackLaunchIntentForPackage(a.pkg) ?: pm.getLaunchIntentForPackage(a.pkg)
        runCatching { act.startActivity(i!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { LToast.show(act, "Could not open ${a.name}") }
    }

    /** Asks Android to remove an app. Android shows its own question first, so nothing is removed without the user's yes. */
    private fun uninstall(act: Activity, a: App) {
        runCatching { act.startActivity(Intent(Intent.ACTION_DELETE, android.net.Uri.parse("package:${a.pkg}"))) }
            .onFailure { LToast.show(act, "${a.name} cannot be removed on this TV") }
    }

    /** Downloads the newest file with a progress card, checks it and hands it to Android's installer. */
    private fun startInstall(act: Activity, a: App, changed: () -> Unit) {
        val app = act.applicationContext
        val ui = Handler(Looper.getMainLooper())
        var cancelled = false
        val dlg = TvDialog(act, a.name, "Starting the download\u2026").withAppIcon(icon(act, a)).withProgress().onDismiss { cancelled = true }
        dlg.button("Cancel")
        dlg.show()
        // Closes the card and tells the user why it stopped.
        fun fail(text: String) = ui.post { dlg.dismiss(); LToast.show(act, text) }
        onInstallStatus = { status ->
            dlg.dismiss()   // on STATUS_PENDING_USER_ACTION Android's own question is on the screen now
            when (status) {
                PackageInstaller.STATUS_PENDING_USER_ACTION -> {}
                PackageInstaller.STATUS_SUCCESS -> { LToast.show(act, "${a.name} is installed"); changed() }
                PackageInstaller.STATUS_FAILURE_ABORTED -> LToast.show(act, "${a.name} was not installed")
                PackageInstaller.STATUS_FAILURE_STORAGE -> LToast.show(act, "Not enough free space for ${a.name}")
                else -> LToast.show(act, "${a.name} could not be installed on this TV")
            }
        }
        Thread {
            val file = File(app.cacheDir, "more-app.apk")
            try {
                val conn = URL("$OWNER${a.repo}/releases/latest/download/${a.file()}").openConnection() as HttpURLConnection
                conn.connectTimeout = 15000; conn.readTimeout = 30000
                if (conn.responseCode != 200) { conn.disconnect(); fail("Could not download ${a.name}. Try again later."); return@Thread }
                val total = conn.contentLength.toLong().coerceAtLeast(0L)
                var done = 0L; var lastPost = 0L
                conn.inputStream.use { input -> file.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        if (cancelled) return@Thread
                        val n = input.read(buf); if (n < 0) break
                        out.write(buf, 0, n); done += n
                        val now = System.currentTimeMillis()
                        if (now - lastPost > 150) {
                            lastPost = now
                            val pct = if (total > 0) (done * 100 / total).toInt() else 0
                            val text = "Downloading\u2026 " + if (total > 0) "$pct%  (${mb(done)} of ${mb(total)} MB)" else "${mb(done)} MB"
                            ui.post { dlg.setProgress(pct, text) }
                        }
                    }
                } }
                conn.disconnect()
                if (cancelled) return@Thread
                if (!isGenuine(app, a, file)) { fail("The file for ${a.name} did not pass the check, so it was not installed."); return@Thread }
                ui.post { dlg.setProgress(100, "Installing\u2026 Android asks you to confirm.") }
                install(app, a, file)
            } catch (e: Exception) {
                if (!cancelled) fail("Could not download ${a.name}. Is the TV online?")
            } finally { file.delete() }
        }.start()
    }

    /** Megabytes with one decimal, because the smallest app is only 0.3 MB. */
    private fun mb(bytes: Long) = String.format(java.util.Locale.US, "%.1f", bytes / 1_000_000.0)

    /** True only when the file is the expected app and is signed with the maker's own certificate. */
    @Suppress("DEPRECATION")
    private fun isGenuine(c: Context, a: App, file: File): Boolean {
        val info = c.packageManager.getPackageArchiveInfo(file.path, PackageManager.GET_SIGNATURES) ?: return false
        return info.packageName == a.pkg && certOf(info) == a.cert
    }

    /** Gives the file to Android's installer. Android then shows its own question. */
    private fun install(app: Context, a: App, file: File) {
        val installer = app.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(a.pkg)
        val sid = installer.createSession(params)
        installer.openSession(sid).use { s ->
            file.inputStream().use { i -> s.openWrite("app", 0, file.length()).use { o -> i.copyTo(o); s.fsync(o) } }
            val answer = PendingIntent.getBroadcast(app, sid, Intent(app, MoreAppsReceiver::class.java).setAction("com.mb.airplay.MORE_APP_RESULT"),
                PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0))
            s.commit(answer.intentSender)
        }
    }
}

/** Receives the answer of Android's installer for an app from the "More apps" list. */
class MoreAppsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            // Android wants the user's confirmation: show its question.
            @Suppress("DEPRECATION") val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
            if (confirm != null) runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        Handler(Looper.getMainLooper()).post { MoreApps.onInstallStatus?.invoke(status) }
    }
}
