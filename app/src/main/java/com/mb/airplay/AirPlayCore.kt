package com.mb.airplay

import android.content.Context
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaFormat
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.util.Log
import android.view.Surface
import java.nio.ByteBuffer
import java.security.MessageDigest

/**
 * The AirPlay receiver. The heavy lifting (pairing, decryption, protocol) is done by the native
 * code in libairplayjni; this class announces the TV on the network, decodes the video with
 * MediaCodec and plays the audio with AudioTrack.
 */
class AirPlayCore(private val ctx: Context, private val ui: Listener) {

    interface Listener {
        fun onStatus(text: String)          // short text for the screen
        fun onSession(active: Boolean)      // an iPhone / Mac started or stopped mirroring
        fun onVideoSize(w: Int, h: Int)     // size of the picture, so the screen can keep its shape
        fun askApproval(name: String, model: String, id: String): Boolean   // Allow / Deny on the TV (may wait for the user)
    }

    // ---- native side ----
    external fun nativeFetchPlaylist(url: String): ByteArray?
    private external fun nativeStart(name: String, hw: ByteArray, password: String): Int
    private external fun nativeStop()
    private external fun nativeSetVideo(on: Boolean)
    private external fun nativeVideoEvent(state: String)
    private external fun nativeAliveAgoMs(): Long
    companion object {
        private const val TAG = "AirPlay"
        private const val QUIET_LIMIT_MS = 10_000L      // silent this long = the phone is gone
        init { System.loadLibrary("airplayjni") }
    }

    private val nsd = ctx.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val listeners = HashMap<Int, NsdManager.RegistrationListener>()
    private var multicastLock: WifiManager.MulticastLock? = null
    private var dial: DialServer? = null
    private var wifiLock: WifiManager.WifiLock? = null
    @Volatile private var started = false

    /** Name of the device that last asked to mirror (shown in the "Mirroring from..." banner). */
    @Volatile var lastDeviceName: String = ""
        private set

    // The name chosen in Settings (default "AirPlay TV", not the box's own "stc tv": that name is already taken on the network).
    var tvName: String = Prefs.name(ctx)
        private set

    // A fixed fake hardware address for this TV, so iPhones recognise it every time.
    private fun hwAddress(): ByteArray {
        val id = android.provider.Settings.Secure.getString(ctx.contentResolver, "android_id") ?: "airplay-tv"
        // The launcher keeps its original address; the separate AirPlay app adds its own package name, so both can be installed without clashing.
        val salt = if (ctx.packageName == "com.mb.appletvlauncher") "" else ctx.packageName
        val h = MessageDigest.getInstance("SHA-1").digest(("airplay-" + id + salt).toByteArray())
        val b = h.copyOf(6)
        b[0] = ((b[0].toInt() and 0xFE) or 0x02).toByte()   // locally administered, not multicast
        return b
    }

    fun start() {
        if (started) return
        val wifi = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        multicastLock = wifi.createMulticastLock("airplay").apply { setReferenceCounted(false); acquire() }
        // Keep the Wi-Fi chip awake: while it dozes it ignores the phone's "who is out there?" messages and the TV vanishes from the AirPlay list.
        wifiLock = runCatching { wifi.createWifiLock(if (android.os.Build.VERSION.SDK_INT >= 29) WifiManager.WIFI_MODE_FULL_LOW_LATENCY else WifiManager.WIFI_MODE_FULL_HIGH_PERF, "airplay").apply { setReferenceCounted(false); acquire() } }.getOrNull()
        tvName = Prefs.name(ctx)
        nativeSetVideo(Prefs.video(ctx))   // tell phones whether this TV takes video casts (off = they mirror, which YouTube needs)
        val port = nativeStart(tvName, hwAddress(), Prefs.password(ctx))
        if (port <= 0) { ui.onStatus("Could not start the AirPlay server (error $port)"); return }
        started = true
        startKeepAlive()
        // YouTube cast from the phone (shows the TV in the YouTube app's cast list, like a Chromecast)
        dial = DialServer(ctx, tvName, hwAddress()).also { it.start() }
        val address = runCatching {
            java.util.Collections.list(java.net.NetworkInterface.getNetworkInterfaces())
                .filter { it.isUp && !it.isLoopback }
                .flatMap { java.util.Collections.list(it.inetAddresses) }
                .firstOrNull { it is java.net.Inet4Address && it.isSiteLocalAddress }?.hostAddress
        }.getOrNull()
        // The TV now shows up as a cast device inside the YouTube app by itself (DIAL), so the old "open this web address" hint is gone.
        ui.onStatus("Ready")
    }

    /** Starts again with the newest name / password from Settings. */
    fun restart(done: () -> Unit) {
        Thread {
            stop()
            Thread.sleep(900)       // let the old name leave the network before the new one appears
            start()
            done()
        }.start()
    }

    // ---- video casting (Safari, Photos...): the phone sends a web address and controls the player ----
    @Suppress("unused") fun onVideoPlay(url: String, start: Double, inSeconds: Boolean): Boolean = VideoSession.play(ctx, this, url, start, inSeconds)
    @Suppress("unused") fun onVideoRate(rate: Double) { VideoSession.rate(rate) }
    @Suppress("unused") fun onVideoSeek(seconds: Double) { VideoSession.seek(seconds) }
    @Suppress("unused") fun onVideoStop() { VideoSession.stop() }
    @Suppress("unused") fun onVideoInfo(out: DoubleArray) { VideoSession.info(out) }

    /** Tells the phone what the player is doing: "loading", "playing", "paused" or "stopped". */
    fun sendVideoEvent(state: String) { if (started) nativeVideoEvent(state) }

    // ---- called from native: a device asks to mirror ----
    @Suppress("unused")
    fun onApprove(name: String, model: String, id: String): Boolean {
        lastDeviceName = name
        if (!Prefs.approval(ctx)) return true
        if (id.isNotEmpty() && id in Prefs.approved(ctx)) return true
        return ui.askApproval(name, model, id)
    }

    // ---- keep the TV visible on the network ----
    // Phones find the TV through multicast messages. Android can drop the multicast permission (for example when Wi-Fi
    // reconnects), after which the TV silently disappears from the phone's AirPlay list. So the permission is checked every
    // 20 seconds, and the whole receiver is started again whenever the network comes back.
    private val keepHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var netCallback: android.net.ConnectivityManager.NetworkCallback? = null
    private var startedAt = 0L
    private val keepAlive = object : Runnable {
        override fun run() {
            if (!started) return
            val l = multicastLock
            if (l == null || !l.isHeld) { Log.w("APStats", "multicast permission was lost: taking it again"); runCatching { l?.acquire() } }
            keepHandler.postDelayed(this, 20_000)
        }
    }
    private fun startKeepAlive() {
        startedAt = android.os.SystemClock.elapsedRealtime()
        keepHandler.removeCallbacks(keepAlive); keepHandler.postDelayed(keepAlive, 20_000)
        if (netCallback == null) runCatching {
            val cm = ctx.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            val cb = object : android.net.ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: android.net.Network) {
                    // The first call comes right after start-up: ignore it. Later ones mean the network left and came back.
                    if (started && android.os.SystemClock.elapsedRealtime() - startedAt > 8_000) {
                        Log.i("APStats", "network is back: announcing the TV again")
                        restart { }
                    }
                }
            }
            val req = android.net.NetworkRequest.Builder().addTransportType(android.net.NetworkCapabilities.TRANSPORT_WIFI).addTransportType(android.net.NetworkCapabilities.TRANSPORT_ETHERNET).build()
            cm.registerNetworkCallback(req, cb)
            netCallback = cb
        }
    }

    fun stop() {
        if (!started) return
        started = false
        keepHandler.removeCallbacks(keepAlive)
        dial?.stop(); dial = null
        nativeStop()
        stopVideo(); stopAudio()
        multicastLock?.release(); multicastLock = null
        runCatching { wifiLock?.release() }; wifiLock = null
    }

    // ---- called from native: announcing the TV ----
    @Suppress("unused")
    fun onRegister(kind: Int, name: String, port: Int, txt: ByteArray) {
        val info = NsdServiceInfo().apply {
            serviceName = name
            serviceType = if (kind == 0) "_raop._tcp" else "_airplay._tcp"
            setPort(port)
            var i = 0
            while (i < txt.size) {
                val l = txt[i].toInt() and 0xFF
                if (i + 1 + l > txt.size) break
                val s = String(txt, i + 1, l, Charsets.UTF_8)
                val eq = s.indexOf('=')
                if (eq > 0) setAttribute(s.substring(0, eq), s.substring(eq + 1))
                i += 1 + l
            }
        }
        val l = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(i: NsdServiceInfo) { Log.i(TAG, "announced ${i.serviceType} as ${i.serviceName} on $port") }
            override fun onRegistrationFailed(i: NsdServiceInfo, code: Int) { Log.e(TAG, "announce failed ${i.serviceType}: $code") }
            override fun onServiceUnregistered(i: NsdServiceInfo) {}
            override fun onUnregistrationFailed(i: NsdServiceInfo, code: Int) {}
        }
        listeners[kind] = l
        nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, l)
    }

    @Suppress("unused")
    fun onUnregister(kind: Int) {
        listeners.remove(kind)?.let { runCatching { nsd.unregisterService(it) } }
    }

    // ---- called from native: a device connected / left ----
    @Suppress("unused") fun onMetadata(b: ByteArray) { YouTubeBridge.onMetadata(ctx, this, b) }
    @Suppress("unused") fun onProgress(start: Int, curr: Int, end: Int) { YouTubeBridge.onProgress(start, curr) }
    @Suppress("unused") fun onConnect() { Log.i("APStats", "device connected"); YouTubeBridge.reset(); YouTubeBridge.startPolling(ctx, this); startWatchdog(); ui.onSession(true) }
    @Suppress("unused") fun onDisconnect() { Log.i("APStats", "device disconnected"); watching = false; stopDiscovery(); dacpHost = null; dacpId = ""; stopVideo(); stopAudio(); ui.onSession(false) }

    // ---- Play / Pause of the phone's player from the TV (AirPlay remote control, "DACP") ----
    // The phone sends an id when it streams to us. The phone also announces a small control server on the network
    // (service iTunes_Ctrl_<id>). A GET like /ctrl-int/1/playpause on it pauses or resumes what is playing on the phone.
    // This works for apps that answer that channel (for example Music); other apps may ignore it.
    @Volatile private var dacpId = ""
    @Volatile private var activeRemote = ""
    @Volatile private var dacpHost: String? = null
    @Volatile private var dacpPort = 0
    private var dacpDiscovery: NsdManager.DiscoveryListener? = null

    @Suppress("unused")
    fun onRemoteControl(id: String, active: String) {
        if (id == dacpId && active == activeRemote && dacpHost != null) return
        dacpId = id; activeRemote = active; dacpHost = null
        Log.i("APStats", "phone remote control: id=$id")
        findPhoneControl()
    }

    private fun stopDiscovery() { dacpDiscovery?.let { runCatching { nsd.stopServiceDiscovery(it) } }; dacpDiscovery = null }

    private fun findPhoneControl() {
        if (dacpId.isEmpty()) return
        stopDiscovery()
        val want = "iTunes_Ctrl_" + dacpId
        val l = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(t: String) {}
            override fun onDiscoveryStopped(t: String) {}
            override fun onStartDiscoveryFailed(t: String, c: Int) { Log.w("APStats", "phone control search failed $c") }
            override fun onStopDiscoveryFailed(t: String, c: Int) {}
            override fun onServiceLost(i: NsdServiceInfo) {}
            override fun onServiceFound(i: NsdServiceInfo) {
                if (!i.serviceName.equals(want, ignoreCase = true)) return
                @Suppress("DEPRECATION")
                nsd.resolveService(i, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(s: NsdServiceInfo, c: Int) { Log.w("APStats", "phone control resolve failed $c") }
                    override fun onServiceResolved(s: NsdServiceInfo) {
                        dacpHost = s.host?.hostAddress; dacpPort = s.port
                        Log.i("APStats", "phone control found at $dacpHost:$dacpPort")
                        stopDiscovery()
                    }
                })
            }
        }
        dacpDiscovery = l
        runCatching { nsd.discoverServices("_dacp._tcp", NsdManager.PROTOCOL_DNS_SD, l) }
        // Stop looking after a while so discovery never keeps running.
        Thread { try { Thread.sleep(20000) } catch (e: InterruptedException) { return@Thread }; if (dacpDiscovery === l) stopDiscovery() }.also { it.isDaemon = true; it.start() }
    }

    /** Sends "playpause", "nextitem" or "previtem" to the phone. done(true) when the phone accepted it. */
    fun remoteCommand(cmd: String, done: (Boolean) -> Unit) {
        Thread {
            var waited = 0
            if (dacpHost == null) { findPhoneControl(); while (dacpHost == null && waited < 4000) { Thread.sleep(100); waited += 100 } }
            val host = dacpHost
            if (host == null || activeRemote.isEmpty()) { Log.w("APStats", "no phone control for $cmd"); done(false); return@Thread }
            val ok = try {
                val c = java.net.URL("http://$host:$dacpPort/ctrl-int/1/$cmd").openConnection() as java.net.HttpURLConnection
                c.connectTimeout = 3000; c.readTimeout = 3000
                c.setRequestProperty("Active-Remote", activeRemote)
                val code = c.responseCode; c.disconnect()
                Log.i("APStats", "phone control $cmd -> $code")
                code in 200..299
            } catch (e: Exception) { Log.w("APStats", "phone control $cmd failed: $e"); false }
            done(ok)
        }.start()
    }

    /** Reads something from the phone's remote-control server (what is playing). Blocks: call it from a worker thread. */
    fun dacpGet(path: String): ByteArray? {
        val host = dacpHost ?: run { findPhoneControl(); Thread.sleep(600); dacpHost } ?: return null
        if (activeRemote.isEmpty()) return null
        return try {
            val c = java.net.URL("http://$host:$dacpPort/ctrl-int/1/$path").openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 3000; c.readTimeout = 3000
            c.setRequestProperty("Active-Remote", activeRemote)
            val b = if (c.responseCode in 200..299) c.inputStream.readBytes() else null
            c.disconnect(); b
        } catch (e: Exception) { Log.w("APStats", "phone control $path failed: $e"); null }
    }

    // ---- the phone went quiet (for example its screen was locked): drop the session so nothing stays frozen ----
    // While a phone mirrors, it keeps sending something at least every few seconds (picture data, heartbeats, time-sync
    // answers). If nothing arrives for a while the phone has stopped (locked, asleep or out of range): close the AirPlay screen and
    // restart the receiver, so the phone can connect again from scratch when it wakes up. Video casting is left alone.
    @Volatile private var watching = false
    private fun startWatchdog() {
        if (watching) return
        watching = true
        Thread {
            while (watching && started) {
                try { Thread.sleep(2000) } catch (e: InterruptedException) { return@Thread }
                if (!watching || !started) return@Thread
                if (VideoSession.activity != null) continue          // a cast video is playing: it has its own control
                val ago = runCatching { nativeAliveAgoMs() }.getOrDefault(-1L)
                if (ago > QUIET_LIMIT_MS) {
                    Log.i("APStats", "the phone has been silent for ${ago / 1000}s: closing the session")
                    watching = false
                    stopVideo(); stopAudio()
                    ui.onSession(false)
                    restart { }
                    return@Thread
                }
            }
        }.also { it.isDaemon = true; it.start() }
    }
    @Suppress("unused") fun onFlush() { }

    // ---- video ----
    private val codecLock = Any()
    // ---- timing statistics, printed once a second to the log (tag APStats) while mirroring ----
    private val statIn = java.util.concurrent.atomic.AtomicInteger()
    private val statOut = java.util.concurrent.atomic.AtomicInteger()
    private val statDrop = java.util.concurrent.atomic.AtomicInteger()
    private val statBytes = java.util.concurrent.atomic.AtomicLong()
    private val statLatencySumMs = java.util.concurrent.atomic.AtomicLong()
    private val statLatencyMaxMs = java.util.concurrent.atomic.AtomicLong()
    @Volatile private var statLastInMs = 0L
    @Volatile private var statGapMaxMs = 0L
    private val inTimes = java.util.concurrent.ConcurrentHashMap<Long, Long>()   // picture time -> when it was queued
    private var statThread: Thread? = null
    private fun startStats(c: MediaCodec) {
        val name = runCatching { c.name }.getOrDefault("?")
        statThread = Thread {
            while (codec === c) {
                try { Thread.sleep(1000) } catch (e: InterruptedException) { return@Thread }
                val out = statOut.getAndSet(0); val n = statIn.getAndSet(0); val drop = statDrop.getAndSet(0)
                val kb = statBytes.getAndSet(0) / 1024
                val latSum = statLatencySumMs.getAndSet(0); val latMax = statLatencyMaxMs.getAndSet(0)
                val gap = statGapMaxMs; statGapMaxMs = 0
                Log.i("APStats", "decoder=$name in=$n/s out=$out/s dropped=$drop data=${kb}KB/s decodeDelay avg=${if (out > 0) latSum / out else 0}ms max=${latMax}ms biggestGapBetweenFrames=${gap}ms")
            }
        }.also { it.isDaemon = true; it.start() }
    }
    private var surface: Surface? = null
    private var codec: MediaCodec? = null
    private var sps: ByteArray? = null
    private var pps: ByteArray? = null
    @Volatile private var drain: Thread? = null

    fun setSurface(s: Surface?) {
        synchronized(codecLock) {
            surface = s
            if (s == null) releaseCodec() else startCodecIfReady()
        }
    }

    // data = 00 00 00 01 <SPS> 00 00 00 01 <PPS>
    private fun splitConfig(d: ByteArray) {
        var second = -1
        var i = 4
        while (i + 3 < d.size) {
            if (d[i].toInt() == 0 && d[i + 1].toInt() == 0 && d[i + 2].toInt() == 0 && d[i + 3].toInt() == 1) { second = i; break }
            i++
        }
        if (second < 0) return
        sps = d.copyOfRange(0, second)
        pps = d.copyOfRange(second, d.size)
        Log.i("APStats", "SPS=" + sps!!.joinToString("") { "%02x".format(it) } + " PPS=" + pps!!.joinToString("") { "%02x".format(it) })
    }

    @Suppress("unused")
    fun onVideo(buf: ByteBuffer, len: Int, isConfig: Boolean, pts: Long) {
        synchronized(codecLock) {
            if (isConfig) {
                val d = ByteArray(len); buf.position(0); buf.get(d, 0, len)
                splitConfig(d)
                pending.clear(); pendingBytes = 0
                releaseCodec()          // a new SPS/PPS (for example the phone turned) means a new decoder
                startCodecIfReady()
                return
            }
            val c = codec
            if (c == null) { cacheFrame(buf, len, pts); return }   // decoder not ready yet (screen still opening): keep the picture data
            try {
                val now = android.os.SystemClock.elapsedRealtime()
                if (statLastInMs != 0L) statGapMaxMs = maxOf(statGapMaxMs, now - statLastInMs)
                statLastInMs = now
                val idx = c.dequeueInputBuffer(20_000)
                if (idx < 0) { statDrop.incrementAndGet(); return }
                val ib = c.getInputBuffer(idx) ?: return
                ib.clear()
                buf.position(0); buf.limit(len)
                ib.put(buf)
                c.queueInputBuffer(idx, 0, len, pts / 1000, 0)
                statIn.incrementAndGet(); statBytes.addAndGet(len.toLong())
                inTimes[pts / 1000] = android.os.SystemClock.elapsedRealtime()
                if (inTimes.size > 400) inTimes.clear() else Unit
            } catch (e: Exception) { Log.e(TAG, "video feed: $e") }
        }
    }

    // ---- pictures that arrive before the decoder exists ----
    // When the AirPlay screen opens by itself after a phone connects, the first full picture (a key frame) arrives
    // before the decoder is ready. Without it the decoder shows nothing (black) until the next key frame, which a still
    // screen never sends. So everything since the last key frame is kept and fed in as soon as the decoder starts.
    private val pending = ArrayList<Pair<ByteArray, Long>>()
    private var pendingBytes = 0

    // True when this picture data holds a key frame (H.264 NAL type 5).
    private fun isKeyFrame(d: ByteArray): Boolean {
        var i = 0
        val end = minOf(d.size - 4, 96)
        while (i < end) {
            if (d[i].toInt() == 0 && d[i + 1].toInt() == 0 && d[i + 2].toInt() == 1) { if ((d[i + 3].toInt() and 0x1F) == 5) return true; i += 3 } else i++
        }
        return false
    }

    private fun cacheFrame(buf: ByteBuffer, len: Int, pts: Long) {
        val d = ByteArray(len); buf.position(0); buf.limit(len); buf.get(d, 0, len)
        if (isKeyFrame(d)) { pending.clear(); pendingBytes = 0 }
        else if (pending.isEmpty()) return                        // a delta frame with no key frame before it is useless
        if (pendingBytes + len > 8 * 1024 * 1024) { pending.clear(); pendingBytes = 0; return }
        pending.add(d to pts); pendingBytes += len
    }

    // Feeds the kept pictures to the new decoder, oldest first.
    private fun feedPending(c: MediaCodec) {
        val frames = ArrayList(pending); pending.clear(); pendingBytes = 0
        for ((d, pts) in frames) {
            try {
                val idx = c.dequeueInputBuffer(100_000)
                if (idx < 0) continue
                val ib = c.getInputBuffer(idx) ?: continue
                ib.clear(); ib.put(d)
                c.queueInputBuffer(idx, 0, d.size, pts / 1000, 0)
                statIn.incrementAndGet()
            } catch (e: Exception) { Log.e(TAG, "feed pending: $e"); return }
        }
        if (frames.isNotEmpty()) Log.i("APStats", "fed " + frames.size + " saved pictures to the decoder")
    }

    private fun startCodecIfReady() {
        val s = surface ?: return
        val a = sps ?: return
        val b = pps ?: return
        if (codec != null) return
        try {
            val f = MediaFormat.createVideoFormat("video/avc", 1920, 1080)
            f.setByteBuffer("csd-0", ByteBuffer.wrap(a))
            f.setByteBuffer("csd-1", ByteBuffer.wrap(b))
            f.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 2 * 1024 * 1024)
            val c = MediaCodec.createDecoderByType("video/avc")
            c.configure(f, s, null, 0)
            c.start()
            codec = c
            statLastInMs = 0L
            startStats(c)
            val t = Thread { drainLoop(c) }
            t.isDaemon = true; t.start(); drain = t
            feedPending(c)
        } catch (e: Exception) { Log.e(TAG, "decoder start: $e"); codec = null }
    }

    // Shows every decoded picture straight away (lowest delay).
    private fun drainLoop(c: MediaCodec) {
        val info = MediaCodec.BufferInfo()
        while (true) {
            try {
                when (val i = c.dequeueOutputBuffer(info, 50_000)) {
                    MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val f = c.outputFormat
                        var w = f.getInteger(MediaFormat.KEY_WIDTH); var h = f.getInteger(MediaFormat.KEY_HEIGHT)
                        if (f.containsKey("crop-right") && f.containsKey("crop-left")) w = f.getInteger("crop-right") - f.getInteger("crop-left") + 1
                        if (f.containsKey("crop-bottom") && f.containsKey("crop-top")) h = f.getInteger("crop-bottom") - f.getInteger("crop-top") + 1
                        ui.onVideoSize(w, h)
                    }
                    MediaCodec.INFO_TRY_AGAIN_LATER -> { if (codec !== c) return }
                    else -> { if (i >= 0) {
                        c.releaseOutputBuffer(i, true)
                        statOut.incrementAndGet()
                        inTimes.remove(info.presentationTimeUs)?.let { t0 ->
                            val d = android.os.SystemClock.elapsedRealtime() - t0
                            statLatencySumMs.addAndGet(d); if (d > statLatencyMaxMs.get()) statLatencyMaxMs.set(d)
                        }
                    } }
                }
            } catch (e: Exception) { return }       // codec was released
        }
    }

    private fun releaseCodec() {
        val c = codec ?: return
        codec = null
        try { c.stop() } catch (_: Exception) {}
        try { c.release() } catch (_: Exception) {}
    }

    private fun stopVideo() { synchronized(codecLock) { releaseCodec(); sps = null; pps = null; pending.clear(); pendingBytes = 0 } }

    // ---- audio ----
    @Volatile private var track: AudioTrack? = null
    @Volatile private var gain = 1f

    @Suppress("unused")
    fun onPcm(buf: ByteBuffer, len: Int) {
        if (YouTubeBridge.silenced) return     // the TV's YouTube app has taken over: drop the phone's copy of the sound
        var t = track
        if (t == null) {
            val min = AudioTrack.getMinBufferSize(44100, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
            // A small buffer and the "low latency" mode keep the sound close to the picture.
            val size = maxOf(min * 2, 8192)
            t = if (android.os.Build.VERSION.SDK_INT >= 26) {
                AudioTrack.Builder()
                    .setAudioAttributes(android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MOVIE).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(44100)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                    .setBufferSizeInBytes(size)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                    .build()
            } else {
                AudioTrack(AudioManager.STREAM_MUSIC, 44100, AudioFormat.CHANNEL_OUT_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT, size, AudioTrack.MODE_STREAM)
            }
            t.setStereoVolume(gain, gain)
            t.play()
            track = t
        }
        buf.position(0); buf.limit(len)
        t.write(buf, len, AudioTrack.WRITE_BLOCKING)
    }

    // iPhone volume arrives as decibels: -144 = silent, 0 = full.
    @Suppress("unused")
    fun onVolume(db: Float) {
        gain = if (db <= -60f) 0f else Math.pow(10.0, (db / 20f).toDouble()).toFloat().coerceIn(0f, 1f)
        track?.setStereoVolume(gain, gain)
    }

    private fun stopAudio() {
        gain = 1f
        val t = track ?: return
        track = null
        try { t.stop() } catch (_: Exception) {}
        t.release()
    }
}
