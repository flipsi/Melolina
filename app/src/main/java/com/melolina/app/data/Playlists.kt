package com.melolina.app.data

import android.content.Context
import org.json.JSONArray

/** The configured playlists (as Spotify URIs) and which one is active. */
object Playlists {
    private val PLAYLIST_REGEX = Regex("""playlist[:/]([A-Za-z0-9]{22})""")

    fun all(c: Context): List<String> {
        val json = c.prefs().getString("playlists", null) ?: return emptyList()
        val arr = JSONArray(json)
        return (0 until arr.length()).map { arr.getString(it) }
    }

    private fun save(c: Context, list: List<String>) =
        c.prefs().edit().putString("playlists", JSONArray(list).toString()).apply()

    /** True once the first playlist was configured (until then the welcome screen is shown). */
    fun hasAny(c: Context) = all(c).isNotEmpty()

    /** The active playlist, or an empty string if none is configured. */
    fun active(c: Context): String {
        val list = all(c)
        val active = c.prefs().getString("active", null)
        return if (active in list) active!! else list.firstOrNull() ?: ""
    }

    fun setActive(c: Context, uri: String) = c.prefs().edit().putString("active", uri).apply()

    /** Accepts a playlist URI or share URL; returns the normalized URI, or null if invalid. */
    fun parse(input: String): String? =
        PLAYLIST_REGEX.find(input.trim())?.let { "spotify:playlist:${it.groupValues[1]}" }

    /** Returns false if the playlist is already present. */
    fun add(c: Context, uri: String): Boolean {
        val list = all(c)
        if (uri in list) return false
        save(c, list + uri)
        return true
    }

    /** Removes a playlist. Removing the last one leaves none configured (welcome screen). */
    fun remove(c: Context, uri: String) {
        val list = all(c)
        val active = active(c)
        save(c, list - uri)
        if (active == uri) all(c).firstOrNull()?.let { setActive(c, it) }
    }
}
