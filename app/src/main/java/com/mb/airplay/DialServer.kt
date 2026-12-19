package com.mb.airplay

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import java.io.BufferedInputStream
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.MulticastSocket
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest

/**
 * "Cast to this TV" from the YouTube app, the way a Chromecast or a smart TV does it (the DIAL protocol).
 *  1. The phone shouts on the network "who can play YouTube?" (SSDP) and this TV answers with the address of its description.
 *  2. When the user picks the TV, the phone asks the TV to start the YouTube app, sending a pairing code.
 *  3. This server opens the TV's own YouTube app with that code; the phone and the app then pair and the video plays on the TV
 *     (with the TV app handling ads, like a Chromecast).
 */
class DialServer(private val ctx: Context, private val name: String, hw: ByteArray) {
    private val TAG = "DialServer"
    private val uuid: String = run {
        val h = MessageDigest.getInstance("SHA-1").digest(("dial-" + hw.joinToString("") { "%02x".format(it) }).toByteArray())
        String.format("%02x%02x%02x%02x-%02x%02x-%02x%02x-%02x%02x-%02x%02x%02x%02x%02x%02x", *h.take(16).map { it.toInt() and 255 }.toTypedArray())
    }
    @Volatile private var running = false
    @Volatile private var ytRunningUntil = 0L   // after the phone started YouTube here, report "running" so the phone finishes pairing and can control it
    private var http: ServerSocket? = null
    private var ssdp: MulticastSocket? = null
    private var ip = ""
    private var port = 0

    private fun localIp(): String? = runCatching {
        java.util.Collections.list(java.net.NetworkInterface.getNetworkInterfaces())
            .filter { it.isUp && !it.isLoopback }
            .flatMap { java.util.Collections.list(it.inetAddresses) }
            .firstOrNull { it is java.net.Inet4Address && it.isSiteLocalAddress }?.hostAddress
    }.getOrNull()

    fun start() {
        if (running) return
        ip = localIp() ?: run { Log.w(TAG, "no network address: DIAL not started"); return }
        running = true
        try {
            http = ServerSocket(0).also { port = it.localPort }
            Thread { acceptLoop() }.apply { isDaemon = true; start() }
            Thread { ssdpLoop() }.apply { isDaemon = true; start() }
            Log.i(TAG, "YouTube cast ready: http://$ip:$port/dd.xml as '$name'")
        } catch (e: Exception) { Log.w(TAG, "start failed: $e"); stop() }
    }

    fun stop() {
        running = false
        runCatching { http?.close() }; runCatching { ssdp?.close() }
        http = null; ssdp = null
    }

    // ---- SSDP: answer "who can play YouTube?" ----
    private val st = "urn:dial-multiscreen-org:service:dial:1"
    private fun ssdpReply(target: String) = ("HTTP/1.1 200 OK\r\nCACHE-CONTROL: max-age=1800\r\nEXT:\r\nLOCATION: http://$ip:$port/dd.xml\r\n" +
        "SERVER: Linux/4.9 UPnP/1.1 AirPlayTV/1.0\r\nST: $target\r\nUSN: uuid:$uuid::$st\r\n\r\n").toByteArray()

    private fun ssdpLoop() {
        try {
            val s = MulticastSocket(null)
            s.reuseAddress = true
            s.bind(java.net.InetSocketAddress(1900))
            s.joinGroup(InetAddress.getByName("239.255.255.250"))
            ssdp = s
            // Tell the network we are here.
            val note = ("NOTIFY * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nCACHE-CONTROL: max-age=1800\r\nLOCATION: http://$ip:$port/dd.xml\r\nNT: $st\r\nNTS: ssdp:alive\r\n" +
                "SERVER: Linux/4.9 UPnP/1.1 AirPlayTV/1.0\r\nUSN: uuid:$uuid::$st\r\n\r\n").toByteArray()
            runCatching { s.send(DatagramPacket(note, note.size, InetAddress.getByName("239.255.255.250"), 1900)) }
            val buf = ByteArray(2048)
            while (running) {
                val p = DatagramPacket(buf, buf.size)
                s.receive(p)
                val text = String(p.data, 0, p.length, Charsets.ISO_8859_1)
                if (!text.startsWith("M-SEARCH")) continue
                val target = Regex("(?im)^ST:\\s*(.+)$").find(text)?.groupValues?.get(1)?.trim() ?: continue
                if (target == st || target == "ssdp:all" || target == "upnp:rootdevice") {
                    val r = ssdpReply(if (target == "ssdp:all" || target == "upnp:rootdevice") st else target)
                    Log.i(TAG, "answering a search from ${p.address.hostAddress}")
                    s.send(DatagramPacket(r, r.size, p.address, p.port))
                }
            }
        } catch (e: Exception) { if (running) Log.w(TAG, "ssdp stopped: $e") }
    }

    // ---- a tiny web server: /dd.xml, /apps/YouTube ----
    private fun acceptLoop() {
        while (running) {
            val c = try { http?.accept() } catch (e: Exception) { null } ?: break
            Thread { runCatching { handle(c) }; runCatching { c.close() } }.apply { isDaemon = true; start() }
        }
    }

    private fun readLine(i: BufferedInputStream): String? {
        val sb = StringBuilder()
        while (true) {
            val b = i.read()
            if (b < 0) return if (sb.isEmpty()) null else sb.toString()
            if (b == '\n'.code) return sb.toString().trimEnd('\r')
            sb.append(b.toChar())
        }
    }

    private fun handle(c: Socket) {
        c.soTimeout = 5000
        val inp = BufferedInputStream(c.getInputStream())
        val first = readLine(inp) ?: return
        val parts = first.split(" ")
        if (parts.size < 2) return
        val method = parts[0]; val path = parts[1].substringBefore('?')
        var len = 0
        while (true) {
            val h = readLine(inp) ?: break
            if (h.isEmpty()) break
            if (h.startsWith("Content-Length:", true)) len = h.substringAfter(':').trim().toIntOrNull() ?: 0
        }
        val body = if (len > 0) { val b = ByteArray(len.coerceAtMost(4096)); var n = 0; while (n < b.size) { val r = inp.read(b, n, b.size - n); if (r < 0) break; n += r }; String(b, 0, n, Charsets.UTF_8) } else ""
        val out = c.getOutputStream()
        fun send(code: String, type: String?, text: String, extra: String = "") {
            val data = text.toByteArray()
            val head = "HTTP/1.1 $code\r\nAccess-Control-Allow-Origin: *\r\n" + (if (type != null) "Content-Type: $type\r\n" else "") + extra + "Content-Length: ${data.size}\r\nConnection: close\r\n\r\n"
            out.write(head.toByteArray()); out.write(data); out.flush()
        }
        Log.i(TAG, "$method $path")
        when {
            path == "/dd.xml" -> send("200 OK", "application/xml; charset=utf-8",
                "<?xml version=\"1.0\"?><root xmlns=\"urn:schemas-upnp-org:device-1-0\"><specVersion><major>1</major><minor>0</minor></specVersion>" +
                "<device><deviceType>urn:schemas-upnp-org:device:tvdevice:1</deviceType><friendlyName>${xml(name)}</friendlyName><manufacturer>Apple TV Home</manufacturer>" +
                "<modelName>AirPlay TV</modelName><UDN>uuid:$uuid</UDN></device></root>",
                "Application-URL: http://$ip:$port/apps/\r\n")
            path == "/apps/YouTube" && method == "GET" -> send("200 OK", "application/xml; charset=utf-8",
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?><service xmlns=\"urn:dial-multiscreen-org:schemas:dial\" dialVer=\"2.1\"><name>YouTube</name>" +
                "<options allowStop=\"true\"/><state>" + (if (System.currentTimeMillis() < ytRunningUntil) "running" else "stopped") + "</state><link rel=\"run\" href=\"run\"/></service>")
            path == "/apps/YouTube" && method == "POST" -> {
                launchYouTube(body)
                send("201 Created", null, "", "Location: http://$ip:$port/apps/YouTube/run\r\n")
            }
            path.startsWith("/apps/YouTube/run") -> { if (method == "DELETE") ytRunningUntil = 0L; send("200 OK", null, "") }
            else -> send("404 Not Found", null, "")
        }
    }

    private fun xml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    // Opens the TV's YouTube app with the pairing details the phone sent.
    private fun launchYouTube(body: String) {
        val safe = body.trim().filter { it.isLetterOrDigit() || it in "=&-_.%~+:/*" }
        ytRunningUntil = System.currentTimeMillis() + 60 * 60_000L
        Log.i(TAG, "opening the TV's YouTube app for a phone; the phone sent: " + safe.split("&").joinToString("&") { it.substringBefore("=") + "=" + (if (it.startsWith("pairingCode")) "…" else it.substringAfter("=", "").take(24)) })
        val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/tv?$safe")).setPackage("com.google.android.youtube.tv").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { ctx.startActivity(i) } catch (e: Exception) { Log.w(TAG, "could not open YouTube: $e") }
    }
}
