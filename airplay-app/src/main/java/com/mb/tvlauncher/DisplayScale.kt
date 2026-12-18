package com.mb.tvlauncher

import android.content.Context
import android.content.res.Configuration

// Makes the screen look the same on 720p, 1080p and 4K TVs.
// Every size in the launcher is in "dp". Some TV boxes keep the same density when the picture
// switches to 4K, which would make everything half as big. So the density is worked out here
// from the real screen height: the screen is always treated as 540 dp high (1080p: density 320,
// 4K: density 640). Called from attachBaseContext of each screen.
object DisplayScale {
    fun wrap(base: Context): Context {
        val dm = base.resources.displayMetrics
        val shortSide = minOf(dm.widthPixels, dm.heightPixels)
        if (shortSide <= 0) return base
        val dpi = (shortSide * 160f / 540f).toInt().coerceIn(120, 960)
        val config = Configuration(base.resources.configuration)
        if (config.densityDpi == dpi) return base
        config.densityDpi = dpi
        return base.createConfigurationContext(config)
    }
}
