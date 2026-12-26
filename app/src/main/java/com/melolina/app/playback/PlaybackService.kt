package com.melolina.app.playback

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import com.melolina.app.BuildConfig
import com.melolina.app.R
import com.melolina.app.data.Playlists
import com.melolina.app.data.Settings.playImmediately
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.client.Subscription
import com.spotify.protocol.types.PlayerState

/**
 * Owns the Spotify connection, so the next song is still enqueued while the screen is locked /
 * the activity is stopped. Runs as a foreground service; the next-song logic is in [NextSongQueue].
 */
class PlaybackService : Service() {

    interface Listener {
        fun onConnected()
        fun onStateChanged()
        fun onStatus(message: String)
    }

    inner class LocalBinder : Binder() {
        val service get() = this@PlaybackService
    }

    private val binder = LocalBinder()
    private val handler = Handler(Looper.getMainLooper())
    private var listener: Listener? = null
    private var bound = false

    var remote: SpotifyAppRemote? = null
        private set
    var state: PlayerState? = null
        private set
    var stateTime = 0L
        private set

    private var subscription: Subscription<PlayerState>? = null

    private val nextSong = NextSongQueue(
        handler,
        player = { remote?.playerApi },
        playerState = { state },
        onChanged = { listener?.onStateChanged() },
        onError = { listener?.onStatus(getString(R.string.status_enqueue_failed, it)) }
    )

    /** The song chosen as next, see [NextSongQueue.nextUri]. */
    val nextUri get() = nextSong.nextUri

    private val playlistUri get() = Playlists.active(this)

    override fun onCreate() {
        super.onCreate()
        PlaybackNotification.startForeground(this)
        connect()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_NOT_STICKY

    override fun onBind(intent: Intent?): IBinder {
        bound = true
        return binder
    }

    override fun onRebind(intent: Intent?) {
        bound = true
    }

    override fun onUnbind(intent: Intent?): Boolean {
        bound = false
        listener = null
        stopIfIdle()
        return true // call onRebind for later binds
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        subscription?.cancel()
        subscription = null
        remote?.let { SpotifyAppRemote.disconnect(it) }
        remote = null
        super.onDestroy()
    }

    fun setListener(l: Listener) {
        listener = l
        if (remote != null) l.onConnected()
    }

    private fun connect() {
        val params = ConnectionParams.Builder(BuildConfig.SPOTIFY_CLIENT_ID)
            .setRedirectUri("melolina://callback")
            .showAuthView(true)
            .build()
        SpotifyAppRemote.connect(this, params, object : Connector.ConnectionListener {
            override fun onConnected(appRemote: SpotifyAppRemote) {
                remote = appRemote
                subscription = appRemote.playerApi.subscribeToPlayerState().setEventCallback { s ->
                    state = s
                    stateTime = SystemClock.elapsedRealtime()
                    nextSong.onPlayerState(s)
                    listener?.onStateChanged()
                    stopIfIdle()
                }
                listener?.onConnected()
            }

            override fun onFailure(error: Throwable) {
                listener?.onStatus(getString(R.string.status_connection_failed, error.message))
                stopIfIdle()
            }
        })
    }

    /** Stops the service when nobody is looking and there's no held/enqueued next song to take care of. */
    private fun stopIfIdle() {
        if (!bound && nextSong.isIdle) stopSelf()
    }

    fun playTrack(index: Int, uri: String) {
        val api = remote?.playerApi ?: return
        val playing = state?.let { !it.isPaused } ?: false
        if (playing && !playImmediately) {
            // The SDK can't insert at the front of the queue, so remember the song
            // and enqueue it shortly before the current one ends.
            nextSong.hold(uri)
        } else {
            nextSong.clear()
            val playlist = playlistUri
            api.play(playlist).setResultCallback { api.skipToIndex(playlist, index) }
        }
    }

    fun skipToNext() = nextSong.skipToNext()

    fun togglePlayPause(isPlaylistTrack: Boolean) {
        val api = remote?.playerApi ?: return
        val s = state
        when {
            s != null && !s.isPaused -> api.pause()
            s != null && isPlaylistTrack -> api.resume()
            else -> api.play(playlistUri)
        }
    }
}
