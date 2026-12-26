package com.melolina.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Settings {
    private val PLAYLIST_REGEX = Regex("""playlist[:/]([A-Za-z0-9]{22})""")

    private fun prefs(c: Context) = c.getSharedPreferences("melolina", Context.MODE_PRIVATE)

    var Context.playImmediately: Boolean
        get() = prefs(this).getBoolean("playImmediately", false)
        set(v) = prefs(this).edit().putBoolean("playImmediately", v).apply()

    /** Hide the playback controls behind the slide-to-unlock control (default: on). */
    var Context.hideControls: Boolean
        get() = prefs(this).getBoolean("hideControls", true)
        set(v) = prefs(this).edit().putBoolean("hideControls", v).apply()

    var Context.requireAuth: Boolean
        get() = prefs(this).getBoolean("requireAuth", false)
        set(v) = prefs(this).edit().putBoolean("requireAuth", v).apply()

    const val DEFAULT_TILES_PER_ROW = 3
    const val MIN_TILES_PER_ROW = 1
    const val MAX_TILES_PER_ROW = 6

    var Context.tilesPerRow: Int
        get() = prefs(this).getInt("tilesPerRow", DEFAULT_TILES_PER_ROW)
            .coerceIn(MIN_TILES_PER_ROW, MAX_TILES_PER_ROW)
        set(v) = prefs(this).edit().putInt("tilesPerRow", v.coerceIn(MIN_TILES_PER_ROW, MAX_TILES_PER_ROW)).apply()

    fun playlists(c: Context): List<String> {
        val json = prefs(c).getString("playlists", null) ?: return emptyList()
        val arr = JSONArray(json)
        return (0 until arr.length()).map { arr.getString(it) }
    }

    private fun savePlaylists(c: Context, list: List<String>) =
        prefs(c).edit().putString("playlists", JSONArray(list).toString()).apply()

    /** True once the first playlist was configured (until then the welcome screen is shown). */
    fun hasPlaylist(c: Context) = playlists(c).isNotEmpty()

    /** The active playlist, or an empty string if none is configured. */
    fun activePlaylist(c: Context): String {
        val list = playlists(c)
        val active = prefs(c).getString("active", null)
        return if (active in list) active!! else list.firstOrNull() ?: ""
    }

    fun setActive(c: Context, uri: String) = prefs(c).edit().putString("active", uri).apply()

    fun cachedName(c: Context, uri: String): String? = prefs(c).getString("name_$uri", null)

    /** Looks up the playlist name via Spotify's public oEmbed endpoint (no login needed). Blocking. */
    fun fetchName(c: Context, uri: String): String? = try {
        val id = uri.removePrefix("spotify:playlist:")
        val url = URL("https://open.spotify.com/oembed?url=https://open.spotify.com/playlist/$id")
        val conn = url.openConnection() as HttpURLConnection
        conn.connectTimeout = 5000
        conn.readTimeout = 5000
        val name = conn.inputStream.bufferedReader().use { JSONObject(it.readText()).optString("title") }
        conn.disconnect()
        name.takeIf { it.isNotBlank() }?.also { prefs(c).edit().putString("name_$uri", it).apply() }
    } catch (e: Exception) {
        null
    }

    /** Accepts a playlist URI or share URL; returns the normalized URI, or null if invalid. */
    fun parsePlaylist(input: String): String? =
        PLAYLIST_REGEX.find(input.trim())?.let { "spotify:playlist:${it.groupValues[1]}" }

    /** Returns false if the playlist is already present. */
    fun addPlaylist(c: Context, uri: String): Boolean {
        val list = playlists(c)
        if (uri in list) return false
        savePlaylists(c, list + uri)
        return true
    }

    /** Removes a playlist. Removing the last one leaves none configured (welcome screen). */
    fun removePlaylist(c: Context, uri: String) {
        val list = playlists(c)
        val active = activePlaylist(c)
        savePlaylists(c, list - uri)
        if (active == uri) playlists(c).firstOrNull()?.let { setActive(c, it) }
    }
}
