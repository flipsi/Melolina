package com.melolina.app.data

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Playlist display names: looked up online once, then cached in the preferences. */
object PlaylistNames {

    fun cached(c: Context, uri: String): String? = c.prefs().getString("name_$uri", null)

    /** Looks up the playlist name via Spotify's public oEmbed endpoint (no login needed). Blocking. */
    fun fetch(c: Context, uri: String): String? = try {
        val id = uri.removePrefix("spotify:playlist:")
        val url = URL("https://open.spotify.com/oembed?url=https://open.spotify.com/playlist/$id")
        val conn = url.openConnection() as HttpURLConnection
        conn.connectTimeout = 5000
        conn.readTimeout = 5000
        val name = conn.inputStream.bufferedReader().use { JSONObject(it.readText()).optString("title") }
        conn.disconnect()
        name.takeIf { it.isNotBlank() }?.also { c.prefs().edit().putString("name_$uri", it).apply() }
    } catch (e: Exception) {
        null
    }
}
