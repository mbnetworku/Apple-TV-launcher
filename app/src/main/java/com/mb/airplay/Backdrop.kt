package com.mb.airplay

import android.graphics.Bitmap

/**
 * A blurred picture of the screen that was showing before the AirPlay screen opened (set by the launcher).
 * The AirPlay screen draws it behind its glass cards so you can still see the launcher through them.
 * Without it (the separate AirPlay TV app) the screen is see-through and shows whatever is behind it.
 */
object Backdrop {
    @Volatile var shot: Bitmap? = null
}
