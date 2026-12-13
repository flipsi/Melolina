package com.melolina.app

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector
import com.spotify.android.appremote.api.SpotifyAppRemote

class MainActivity : Activity() {

    private var remote: SpotifyAppRemote? = null
    private lateinit var status: TextView

    // https://open.spotify.com/track/471SXWs7Ko4d2rkKOk7oPF
    private val trackUri = "spotify:track:471SXWs7Ko4d2rkKOk7oPF"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        status = findViewById(R.id.status)
        findViewById<Button>(R.id.playButton).setOnClickListener {
            remote?.playerApi?.play(trackUri) ?: run { status.text = "Not connected to Spotify" }
        }
        findViewById<Button>(R.id.stopButton).setOnClickListener {
            // App Remote has no hard "stop"; pause is the equivalent.
            remote?.playerApi?.pause()
        }
    }

    override fun onStart() {
        super.onStart()
        val params = ConnectionParams.Builder(BuildConfig.SPOTIFY_CLIENT_ID)
            .setRedirectUri("melolina://callback")
            .showAuthView(true)
            .build()
        SpotifyAppRemote.connect(this, params, object : Connector.ConnectionListener {
            override fun onConnected(appRemote: SpotifyAppRemote) {
                remote = appRemote
                status.text = "Connected to Spotify"
            }

            override fun onFailure(error: Throwable) {
                status.text = "Connection failed: ${error.message}"
            }
        })
    }

    override fun onStop() {
        super.onStop()
        remote?.let { SpotifyAppRemote.disconnect(it) }
        remote = null
    }
}
