package com.mb.airplay

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * "YouTube mode". The YouTube app on an iPhone cannot send a video to this TV (that needs AirPlay 2), but when it is sent
 * to an AirPlay speaker it announces the video's title and channel and how far it has played. This finds that video on
 * YouTube and opens it in the TV's own YouTube app at the same place, then pauses the phone and silences the copy of the
 * sound that is still arriving. Ads are then handled by the TV's YouTube app.
 */
object YouTubeBridge {
    private const val TAG = "YouTubeBridge"

    @Volatile var silenced = false            // true while the TV's YouTube app has taken over: the phone's sound is dropped
    @Volatile private var title = ""
    @Volatile private var artist = ""
    @Volatile private var album = ""
    @Volatile private var positionSec = 0
    @Volatile private var lastTitle = ""
    @Volatile private var lastAt = 0L
    @Volatile private var busy = false

    fun reset() { silenced = false; title = ""; artist = ""; album = ""; positionSec = 0 }

    private fun intOf(b: ByteArray?): Long { var v = 0L; if (b != null) for (x in b) v = (v shl 8) or (x.toLong() and 255); return v }

    /** DMAP: a list of [4-letter tag][4-byte length][data]; "mlit", "mcon" and "cmst" hold lists of them. */
    private fun dmapRaw(b: ByteArray): Map<String, ByteArray> {
        val out = HashMap<String, ByteArray>()
        fun walk(from: Int, to: Int) {
            var i = from
            while (i + 8 <= to) {
                val tag = String(b, i, 4, Charsets.ISO_8859_1)
                val len = ((b[i + 4].toInt() and 255) shl 24) or ((b[i + 5].toInt() and 255) shl 16) or ((b[i + 6].toInt() and 255) shl 8) or (b[i + 7].toInt() and 255)
                val s = i + 8; val e = s + len
                if (len < 0 || e > to) return
                if (tag == "mlit" || tag == "mcon" || tag == "cmst") walk(s, e) else out[tag] = b.copyOfRange(s, e)
                i = e
            }
        }
        walk(0, b.size)
        return out
    }
    private fun dmap(b: ByteArray): Map<String, String> = dmapRaw(b).mapValues { String(it.value, Charsets.UTF_8) }

    /**
     * The phone often sends an empty title when it connects. Ask it directly, every 2 seconds for up to 30 seconds, what is
     * playing (the phone's remote-control service): the title, channel and play position appear once YouTube fills them in.
     */
    fun startPolling(ctx: Context, core: AirPlayCore) {
        if (Prefs.video(ctx)) return
        Thread {
            var tries = 0
            while (tries++ < 15 && !silenced && !busy) {
                try { Thread.sleep(2000) } catch (e: InterruptedException) { return@Thread }
                val raw = core.dacpGet("playstatusupdate?revision-number=1") ?: continue
                val m = runCatching { dmapRaw(raw) }.getOrDefault(emptyMap())
                val t = m["cann"]?.let { String(it, Charsets.UTF_8) }.orEmpty().trim()
                Log.i(TAG, "play status: title='" + t + "' artist='" + m["cana"]?.let { String(it, Charsets.UTF_8) }.orEmpty() + "' album='" + m["canl"]?.let { String(it, Charsets.UTF_8) }.orEmpty() + "' tags=" + m.keys)
                if (t.isEmpty() || t.equals("YouTube", ignoreCase = true)) continue
                val total = intOf(m["cast"]); val left = intOf(m["cant"])
                if (total > 0 && left in 0..total) positionSec = ((total - left) / 1000).toInt()
                handleTitle(ctx, core, t, m["cana"]?.let { String(it, Charsets.UTF_8) }.orEmpty().trim(), m["canl"]?.let { String(it, Charsets.UTF_8) }.orEmpty().trim())
                return@Thread
            }
        }.start()
    }

    fun onMetadata(ctx: Context, core: AirPlayCore, data: ByteArray) {
        if (Prefs.video(ctx)) return                         // normal video casting is on: nothing to do here
        val m = runCatching { dmap(data) }.getOrDefault(emptyMap())
        val t = m["minm"].orEmpty().trim()
        Log.i(TAG, "metadata " + data.size + " bytes: title='" + t + "' artist='" + m["asar"].orEmpty() + "' album='" + m["asal"].orEmpty() + "' tags=" + m.keys)
        // The phone first sends a plain "YouTube" (or nothing) and the real video title a few seconds later: wait for it.
        if (t.isEmpty() || t.equals("YouTube", ignoreCase = true)) return
        handleTitle(ctx, core, t, m["asar"].orEmpty().trim(), m["asal"].orEmpty().trim())
    }

    private fun handleTitle(ctx: Context, core: AirPlayCore, t: String, a: String, alb: String) {
        title = t; artist = a; album = alb
        // Music apps name an album; YouTube does not. Skip those so music keeps playing on the TV.
        if (album.isNotEmpty()) return
        val now = System.currentTimeMillis()
        if (t == lastTitle && now - lastAt < 180_000) return
        if (busy) return
        busy = true
        Thread {
            try {
                Thread.sleep(1200)                           // the play position usually arrives just after the title
                val id = findVideo("$title $artist") ?: run { Log.w(TAG, "no video found for '$title'"); return@Thread }
                lastTitle = t; lastAt = System.currentTimeMillis()
                val sec = positionSec.coerceAtLeast(0)
                val uri = "https://www.youtube.com/watch?v=$id" + if (sec > 3) "&t=${sec}s" else ""
                Log.i(TAG, "opening YouTube $id at ${sec}s")
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).setPackage("com.google.android.youtube.tv").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(intent)
                silenced = true
                Thread.sleep(800)
                core.remoteCommand("pause") { }               // stop the copy that is still playing on the phone
            } catch (e: Exception) { Log.w(TAG, "redirect failed: $e") } finally { busy = false }
        }.start()
    }

    fun onProgress(start: Int, curr: Int) { if (curr >= start) positionSec = (curr - start) / 44100 }

    // The first result of a YouTube search for the title and channel.
    private fun findVideo(query: String): String? {
        val c = URL("https://www.youtube.com/results?search_query=" + URLEncoder.encode(query, "UTF-8")).openConnection() as HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 10000
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36")
        c.setRequestProperty("Accept-Language", "en-US,en;q=0.9")
        val html = c.inputStream.bufferedReader().use { it.readText() }
        return Regex("\"videoRenderer\":\\{\"videoId\":\"([A-Za-z0-9_-]{11})\"").find(html)?.groupValues?.get(1)
            ?: Regex("\"videoId\":\"([A-Za-z0-9_-]{11})\"").find(html)?.groupValues?.get(1)
    }
}
