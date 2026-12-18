package com.mb.airplay

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper

/**
 * Keeps the AirPlay receiver running for as long as the launcher is alive, so iPhones and Macs
 * always see the TV. The AirPlay screen (MainActivity) only attaches to it while it is open.
 * When a phone connects and no screen is open, the host opens the mirroring screen by itself.
 */
object AirPlayHost : AirPlayCore.Listener {
    private lateinit var app: Context
    private val main = Handler(Looper.getMainLooper())
    @Volatile var core: AirPlayCore? = null
        private set
    @Volatile private var screen: AirPlayCore.Listener? = null

    // What the screen needs to know when it opens in the middle of a session.
    @Volatile var status: String = ""
        private set
    @Volatile var sessionActive: Boolean = false
        private set
    @Volatile private var videoW = 0
    @Volatile private var videoH = 0

    /** Starts the receiver once (safe to call again). Called when the launcher starts. */
    @Volatile private var starting = false
    @Synchronized fun ensureStarted(context: Context) {
        if (!Prefs.enabled(context)) return           // switched off in Settings > AirPlay
        if (core != null || starting) return
        starting = true
        app = context.applicationContext
        // Everything runs in the background: loading the native libraries took part of the launcher start-up time.
        Thread {
            val c = AirPlayCore(app, this)
            core = c
            c.start()
        }.start()
    }

    /** Switches AirPlay on or off from Settings: off stops the receiver (the TV disappears from phones), on starts it again. */
    /** The separate AirPlay TV app sets this to start / stop its background service when AirPlay is switched on or off. */
    @Volatile var onEnabledChanged: ((Boolean) -> Unit)? = null

    fun setEnabled(context: Context, on: Boolean) {
        Prefs.setEnabled(context, on)
        onEnabledChanged?.invoke(on)
        val c = core
        if (!on) {
            Thread { c?.stop(); sessionActive = false; videoW = 0; videoH = 0; status = ""; main.post { screen?.onSession(false) } }.start()
        } else if (c == null) ensureStarted(context)
        else Thread { c.start() }.start()
    }

    /** For the AirPlay screen: waits (a moment at most) until the receiver object exists. */
    fun awaitCore(context: Context): AirPlayCore {
        ensureStarted(context)
        var waited = 0
        while (core == null && waited < 5000) { Thread.sleep(20); waited += 20 }
        return core ?: throw IllegalStateException("AirPlay receiver did not start")
    }

    /** The AirPlay screen asks to receive events; it gets the current state straight away. */
    fun attach(listener: AirPlayCore.Listener) {
        screen = listener
        if (status.isNotEmpty()) listener.onStatus(status)
        if (sessionActive) listener.onSession(true)
        if (sessionActive && videoW > 0) listener.onVideoSize(videoW, videoH)
    }

    fun detach(listener: AirPlayCore.Listener) { if (screen === listener) screen = null }

    // Opens the AirPlay screen by itself (a phone connected while it was closed).
    private fun openScreen() {
        main.post {
            runCatching {
                app.startActivity(Intent(app, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra("auto", true))
            }
        }
    }

    // ---- events from the receiver, passed on to the open screen (if any) ----
    override fun onStatus(text: String) { status = text; screen?.onStatus(text) }

    // While a phone streams to the TV, the TV remote's Play / Pause / Next / Previous keys go to the phone's player.
    private var media: android.media.session.MediaSession? = null
    private fun startMedia() {
        main.post {
            if (media != null || android.os.Build.VERSION.SDK_INT < 21) return@post
            runCatching {
                val m = android.media.session.MediaSession(app, "AirPlay")
                fun send(cmd: String) = core?.remoteCommand(cmd) { ok ->
                    if (!ok) main.post { android.widget.Toast.makeText(app, "Your phone did not accept Play / Pause for this app", android.widget.Toast.LENGTH_SHORT).show() }
                }
                m.setCallback(object : android.media.session.MediaSession.Callback() {
                    override fun onPlay() { send("playpause") }
                    override fun onPause() { send("playpause") }
                    override fun onSkipToNext() { send("nextitem") }
                    override fun onSkipToPrevious() { send("previtem") }
                })
                val acts = android.media.session.PlaybackState.ACTION_PLAY or android.media.session.PlaybackState.ACTION_PAUSE or
                    android.media.session.PlaybackState.ACTION_PLAY_PAUSE or android.media.session.PlaybackState.ACTION_SKIP_TO_NEXT or
                    android.media.session.PlaybackState.ACTION_SKIP_TO_PREVIOUS
                m.setPlaybackState(android.media.session.PlaybackState.Builder().setActions(acts)
                    .setState(android.media.session.PlaybackState.STATE_PLAYING, 0, 1f).build())
                m.isActive = true
                media = m
            }
        }
    }
    private fun stopMedia() { main.post { media?.let { runCatching { it.isActive = false; it.release() } }; media = null } }

    override fun onSession(active: Boolean) {
        if (active) startMedia() else stopMedia()
        sessionActive = active
        if (!active) { videoW = 0; videoH = 0 }
        val s = screen
        if (s != null) s.onSession(active) else if (active) openScreen()
    }

    override fun onVideoSize(w: Int, h: Int) { videoW = w; videoH = h; screen?.onVideoSize(w, h) }

    /** True when the user allowed "display over other apps" for the launcher (needed for the pop-up over any app). */
    fun canPopUp(): Boolean =
        android.os.Build.VERSION.SDK_INT < 23 || android.provider.Settings.canDrawOverlays(app)

    // The "Allow this device?" question as a pop-up over whatever is on the screen.
    private fun popUpApproval(name: String, model: String, id: String): Boolean {
        val answer = java.util.concurrent.atomic.AtomicInteger(0)
        val latch = java.util.concurrent.CountDownLatch(1)
        val who = if (name.isNotEmpty()) name else "A device"
        val isVideo = model == "video"
        val what = if (model.isNotEmpty() && !isVideo) "  ($model)" else ""
        var dialog: TvDialog? = null
        main.post {
            val d = TvDialog(app, if (isVideo) "Allow video?" else "Allow screen mirroring?",
                if (isVideo) "$who wants to play a video on this TV." else "$who$what wants to show its screen on this TV.", Glyph.PHONE, overlay = true)
            d.button("Allow", primary = true) { answer.set(1); latch.countDown() }
            d.button("Always allow") { answer.set(1); Prefs.addApproved(app, id); latch.countDown() }
            d.button("Deny") { latch.countDown() }
            d.onDismiss { latch.countDown() }
            dialog = d
            runCatching { d.show() }.onFailure { latch.countDown() }
        }
        val answered = latch.await(30, java.util.concurrent.TimeUnit.SECONDS)
        main.post { dialog?.dismiss() }
        return answered && answer.get() == 1
    }

    // Asks "Allow this device?" on the TV: on the AirPlay screen if it is open, otherwise as a pop-up over any app.
    override fun askApproval(name: String, model: String, id: String): Boolean {
        screen?.let { return it.askApproval(name, model, id) }
        if (canPopUp()) return popUpApproval(name, model, id)
        if (screen == null) {
            openScreen()
            var waited = 0
            while (screen == null && waited < 8000) { Thread.sleep(100); waited += 100 }
        }
        return screen?.askApproval(name, model, id) ?: false
    }
}
