package com.mb.tvlauncher

import android.Manifest
import android.annotation.SuppressLint
import android.annotation.TargetApi
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper

/**
 * Connects the G10 Bluetooth remote by itself (Settings > Bluetooth > Auto-connect G10 remote).
 * Works only on the TV box model it was made for; on every other TV nothing here runs and the switch is not shown.
 *
 * - A remote is already connected: nothing is searched and nothing is changed.
 * - The G10 is paired but not connected: waits quietly until the remote wakes up, without scanning.
 * - No G10 is paired: looks for one close to the TV for one minute, once per start of the launcher, only on the home screen.
 */
@SuppressLint("MissingPermission")   // ready() checks the Bluetooth permissions before anything else is called
@TargetApi(31)                       // isThisBox() lets only Android 12 and newer through
object G10Remote {
    private const val BOX_MODEL = "JAWWY-TV-2.0"
    private const val G10_NAME = "RemoteG10"
    // Remotes that count as "a remote is already connected" (the G10 and the one that came with the box).
    private val REMOTE_NAMES = setOf(G10_NAME, "JAWWY TV")
    private const val SEARCH_MS = 60_000L
    // Only a remote held near the TV is paired by itself, so a neighbour's G10 is not picked up through the wall.
    private const val NEAR_RSSI = -60

    private val handler = Handler(Looper.getMainLooper())
    private var gatt: BluetoothGatt? = null
    private var search: ScanCallback? = null
    private var searched = false
    private var listening = false

    // True only on the box model this feature was made for.
    fun isThisBox(): Boolean = Build.VERSION.SDK_INT >= 31 && Build.MODEL == BOX_MODEL

    // The switch has its own settings file, because the "home" file is different for every profile.
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("g10_remote", Context.MODE_PRIVATE)

    // Tells whether auto-connect is switched on (it is on until the user switches it off).
    fun isOn(c: Context): Boolean = prefs(c).getBoolean("auto", true)

    // Saves the switch and starts or stops right away. Switching it on also allows one new search.
    fun setOn(c: Context, on: Boolean) {
        prefs(c).edit().putBoolean("auto", on).apply()
        searched = false
        if (on) start(c) else { stopSearch(); stopWaiting() }
    }

    // Called when the home screen appears: listens for Bluetooth changes and connects the remote when that is needed.
    fun start(c: Context) {
        val app = c.applicationContext
        if (!isThisBox() || !isOn(app)) return
        listen(app)
        connect(app, mayPair = true)
    }

    // Stops looking for a new remote. Called when the home screen is left; waiting for a paired remote goes on.
    fun stopSearch() {
        val s = search ?: return
        search = null
        handler.removeCallbacks(endSearch)
        runCatching { BluetoothAdapter.getDefaultAdapter()?.bluetoothLeScanner?.stopScan(s) }
    }

    private val endSearch = Runnable { stopSearch() }

    // True when this is the right box, the switch and Bluetooth are on, and the user allowed Bluetooth access.
    private fun ready(app: Context): Boolean =
        isThisBox() && isOn(app) &&
            app.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED &&
            app.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
            BluetoothAdapter.getDefaultAdapter()?.isEnabled == true

    // All devices paired with the TV.
    private fun paired(): Set<BluetoothDevice> =
        runCatching { BluetoothAdapter.getDefaultAdapter()?.bondedDevices }.getOrNull().orEmpty()

    // Tells whether a paired device is connected now. Android has no public call for this, so it is reached by reflection.
    private fun connected(d: BluetoothDevice): Boolean =
        runCatching { BluetoothDevice::class.java.getMethod("isConnected").invoke(d) as Boolean }.getOrDefault(false)

    // Decides what to do: nothing when a remote is connected, wait for a paired G10, or look for a new one.
    private fun connect(app: Context, mayPair: Boolean) {
        if (!ready(app)) return
        val devices = paired()
        if (devices.any { it.name in REMOTE_NAMES && connected(it) }) { stopSearch(); return }
        val g10 = devices.firstOrNull { it.name == G10_NAME }
        if (g10 != null) { stopSearch(); waitFor(app, g10) } else if (mayPair) searchNearby(app)
    }

    // Asks Android to connect as soon as the paired remote wakes up (autoConnect = true waits without scanning).
    private fun waitFor(app: Context, d: BluetoothDevice) {
        if (gatt != null) return
        gatt = runCatching { d.connectGatt(app, true, link, BluetoothDevice.TRANSPORT_LE) }.getOrNull()
    }

    // Gives up waiting, or lets go of the link once Android's own remote service is using it.
    private fun stopWaiting() {
        handler.removeCallbacks(letGo)
        val g = gatt ?: return
        gatt = null
        runCatching { g.close() }
    }

    private val letGo = Runnable { stopWaiting() }

    // Hears when the remote connects or when the attempt fails. Android calls this on another thread.
    private val link = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            handler.post {
                if (g !== gatt) return@post
                handler.removeCallbacks(letGo)
                // Keep the link for a moment so Android can attach the buttons, then let go so the remote can sleep.
                if (newState == BluetoothProfile.STATE_CONNECTED) handler.postDelayed(letGo, 5_000) else stopWaiting()
            }
        }
    }

    // Looks for a G10 in pairing mode close to the TV, for one minute, and pairs with the first one found.
    private fun searchNearby(app: Context) {
        if (searched || search != null) return
        val scanner = BluetoothAdapter.getDefaultAdapter()?.bluetoothLeScanner ?: return
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                if (search !== this || result.rssi < NEAR_RSSI) return
                stopSearch()
                if (result.device.createBond()) LToast.show(app, "Pairing with the G10 remote")
            }

            override fun onScanFailed(errorCode: Int) { if (search === this) stopSearch() }
        }
        val filter = ScanFilter.Builder().setDeviceName(G10_NAME).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_BALANCED).build()
        if (runCatching { scanner.startScan(listOf(filter), settings, callback) }.isFailure) return
        searched = true
        search = callback
        handler.postDelayed(endSearch, SEARCH_MS)
    }

    // Reacts when a device disconnects, a pairing finishes, or Bluetooth is switched on or off.
    private fun listen(app: Context) {
        if (listening) return
        listening = true
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    BluetoothAdapter.ACTION_STATE_CHANGED ->
                        when (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1)) {
                            BluetoothAdapter.STATE_ON -> connect(app, mayPair = false)
                            BluetoothAdapter.STATE_TURNING_OFF, BluetoothAdapter.STATE_OFF -> { stopSearch(); stopWaiting() }
                        }
                    // Give Android a moment to finish its own work with the device first.
                    else -> handler.postDelayed({ connect(app, mayPair = false) }, 1_500)
                }
            }
        }
        app.registerReceiver(receiver, IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        })
    }
}
