package com.mb.tvlauncher

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

// Downloads new wallpapers from the "pictures" folder of the project on GitHub.
// pictures/index.json lists the files; only the ones this TV does not have yet are downloaded (into the app's private folder).
object WallpaperUpdater {
    private const val BASE = "https://raw.githubusercontent.com/mbnetworku/Apple-TV-launcher/main/pictures/"

    // onDone(added, failed): how many new pictures were saved, and whether something went wrong (offline, file missing...).
    fun fetch(context: Context, onDone: (added: Int, failed: Boolean) -> Unit) {
        val app = context.applicationContext
        Thread {
            var added = 0
            var failed = false
            try {
                val have = WallpaperView.wallpaperNames(app).toSet()
                val index = JSONObject(readText(BASE + "index.json"))
                val list = index.optJSONArray("pictures")
                val folder = File(app.filesDir, "wallpapers").apply { mkdirs() }
                if (list != null) for (i in 0 until list.length()) {
                    val name = list.getJSONObject(i).optString("file")
                    // Only plain picture file names: nothing with a folder part.
                    if (name.isEmpty() || name.contains('/') || name.contains('\\') || name in have) continue
                    if (!name.lowercase().let { it.endsWith(".jpg") || it.endsWith(".jpeg") || it.endsWith(".png") || it.endsWith(".webp") }) continue
                    val tmp = File(folder, "$name.part")
                    val conn = URL(BASE + name).openConnection() as HttpURLConnection
                    conn.connectTimeout = 10000; conn.readTimeout = 20000
                    if (conn.responseCode == 200) {
                        conn.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                        if (tmp.renameTo(File(folder, name))) added++ else tmp.delete()
                    } else failed = true
                    conn.disconnect()
                }
            } catch (e: Exception) { failed = true }
            Handler(Looper.getMainLooper()).post { onDone(added, failed) }
        }.start()
    }

    private fun readText(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000; conn.readTimeout = 8000
        conn.setRequestProperty("User-Agent", "AppleTVHome-wallpapers")
        return try { conn.inputStream.bufferedReader().use { it.readText() } } finally { conn.disconnect() }
    }
}
