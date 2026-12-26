package com.melolina.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import com.melolina.app.Settings.playImmediately
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.client.Subscription
import com.spotify.protocol.types.PlayerState

/**
 * Owns the Spotify connection and the "next song" bookkeeping, so the song is still enqueued
 * while the screen is locked / the activity is stopped. Runs as a foreground service.
 */
class PlaybackService : Service() {

    companion object {
        const val ENQUEUE_LEAD_MS = 2000L
        const val SKIP_DELAY_MS = 300L
        private const val CHANNEL_ID = "playback"
        private const val NOTIFICATION_ID = 1
    }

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
    // The song chosen as next (stays set after it was enqueued, until it starts playing).
    var nextUri: String? = null
        private set

    private var subscription: Subscription<PlayerState>? = null
    private var pendingNext: String? = null
    private var lastTrackUri: String? = null
    private var enqueueInFlight = false
    private var skipAfterEnqueue = false
    private val enqueuePending = Runnable {
        val uri = pendingNext ?: return@Runnable
        pendingNext = null
        enqueue(uri)
    }

    private val playlistUri get() = Settings.activePlaylist(this)

    override fun onCreate() {
        super.onCreate()
        startInForeground()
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

    private fun startInForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Playback", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL_ID)
        else Notification.Builder(this)
        val notification = builder
            .setSmallIcon(R.drawable.ic_play)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("Keeping the next song queued")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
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
                    updateNext(s)
                    scheduleEnqueue()
                    listener?.onStateChanged()
                    stopIfIdle()
                }
                listener?.onConnected()
            }

            override fun onFailure(error: Throwable) {
                listener?.onStatus("Connection failed: ${error.message}")
                stopIfIdle()
            }
        })
    }

    /** Stops the service when nobody is looking and there's no held/enqueued next song to take care of. */
    private fun stopIfIdle() {
        if (!bound && pendingNext == null && nextUri == null) stopSelf()
    }

    fun playTrack(index: Int, uri: String) {
        val api = remote?.playerApi ?: return
        val playing = state?.let { !it.isPaused } ?: false
        if (playing && !playImmediately) {
            // The SDK can't insert at the front of the queue, so remember the song
            // and enqueue it shortly before the current one ends.
            pendingNext = uri
            nextUri = uri
            scheduleEnqueue()
            listener?.onStateChanged()
        } else {
            pendingNext = null
            nextUri = null
            handler.removeCallbacks(enqueuePending)
            val playlist = playlistUri
            api.play(playlist).setResultCallback { api.skipToIndex(playlist, index) }
        }
    }

    fun skipToNext() {
        val api = remote?.playerApi ?: return
        val uri = pendingNext
        when {
            // An enqueue is running (timer fired just before): skip only once it succeeded.
            enqueueInFlight -> skipAfterEnqueue = true
            uri != null -> {
                // The held song isn't in Spotify's queue yet: enqueue it, skip after it succeeded.
                handler.removeCallbacks(enqueuePending)
                pendingNext = null
                skipAfterEnqueue = true
                enqueue(uri)
            }
            else -> api.skipNext()
        }
    }

    fun togglePlayPause(isPlaylistTrack: Boolean) {
        val api = remote?.playerApi ?: return
        val s = state
        when {
            s != null && !s.isPaused -> api.pause()
            s != null && isPlaylistTrack -> api.resume()
            else -> api.play(playlistUri)
        }
    }

    private fun enqueue(uri: String) {
        val api = remote?.playerApi ?: return
        enqueueInFlight = true
        api.queue(uri)
            .setResultCallback {
                if (skipAfterEnqueue) {
                    // Give Spotify a moment to register the queued song before skipping.
                    // enqueueInFlight stays set until then, so no other skip sneaks in.
                    handler.postDelayed({
                        enqueueInFlight = false
                        if (skipAfterEnqueue) {
                            skipAfterEnqueue = false
                            api.skipNext()
                        }
                    }, SKIP_DELAY_MS)
                } else {
                    enqueueInFlight = false
                }
            }
            .setErrorCallback {
                enqueueInFlight = false
                skipAfterEnqueue = false
                listener?.onStatus("Could not enqueue song: ${it.message}")
            }
    }

    private fun updateNext(s: PlayerState) {
        val uri = s.track?.uri
        if (uri != lastTrackUri) {
            lastTrackUri = uri
            if (uri == nextUri) nextUri = null // the next song has started
        }
    }

    private fun scheduleEnqueue() {
        handler.removeCallbacks(enqueuePending)
        val s = state ?: return
        if (pendingNext == null) return
        if (s.isPaused) return // rescheduled on the next state event
        val remaining = s.track.duration - s.playbackPosition
        handler.postDelayed(enqueuePending, maxOf(0L, remaining - ENQUEUE_LEAD_MS))
    }
}
