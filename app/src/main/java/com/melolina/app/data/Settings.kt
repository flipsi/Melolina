package com.melolina.app.data

import android.content.Context

/** User-facing on/off and numeric options, as Context extension properties. */
object Settings {

    var Context.playImmediately: Boolean
        get() = prefs().getBoolean("playImmediately", false)
        set(v) = prefs().edit().putBoolean("playImmediately", v).apply()

    /** Hide the playback controls behind the slide-to-unlock control (default: on). */
    var Context.hideControls: Boolean
        get() = prefs().getBoolean("hideControls", true)
        set(v) = prefs().edit().putBoolean("hideControls", v).apply()

    var Context.requireAuth: Boolean
        get() = prefs().getBoolean("requireAuth", false)
        set(v) = prefs().edit().putBoolean("requireAuth", v).apply()

    const val DEFAULT_TILES_PER_ROW = 3
    const val MIN_TILES_PER_ROW = 1
    const val MAX_TILES_PER_ROW = 6

    var Context.tilesPerRow: Int
        get() = prefs().getInt("tilesPerRow", DEFAULT_TILES_PER_ROW)
            .coerceIn(MIN_TILES_PER_ROW, MAX_TILES_PER_ROW)
        set(v) = prefs().edit().putInt("tilesPerRow", v.coerceIn(MIN_TILES_PER_ROW, MAX_TILES_PER_ROW)).apply()
}
