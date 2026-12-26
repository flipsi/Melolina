package com.melolina.app.playback

import android.os.Handler
import com.spotify.android.appremote.api.PlayerApi
import com.spotify.protocol.types.PlayerState

/**
 * The "next song" logic. Spotify's queue can only append, so a song picked as next while another
 * one is playing is held back and enqueued shortly before the current song ends.
 */
class NextSongQueue(
    private val handler: Handler,
    private val player: () -> PlayerApi?,
    private val playerState: () -> PlayerState?,
    /** Called when [nextUri] changed because of a user action. */
    private val onChanged: () -> Unit,
    /** Called with the failure reason when a song could not be enqueued. */
    private val onError: (String?) -> Unit
) {
    companion object {
        const val ENQUEUE_LEAD_MS = 2000L
        const val SKIP_DELAY_MS = 300L
    }

    /** The song chosen as next (stays set after it was enqueued, until it starts playing). */
    var nextUri: String? = null
        private set

    private var pendingNext: String? = null
    private var lastTrackUri: String? = null
    private var enqueueInFlight = false
    private var skipAfterEnqueue = false
    private val enqueuePending = Runnable {
        val uri = pendingNext ?: return@Runnable
        pendingNext = null
        enqueue(uri)
    }

    /** True if there is no held or enqueued next song to take care of. */
    val isIdle get() = pendingNext == null && nextUri == null

    /** Holds [uri] as the next song, to be enqueued shortly before the current one ends. */
    fun hold(uri: String) {
        pendingNext = uri
        nextUri = uri
        scheduleEnqueue()
        onChanged()
    }

    /** Forgets the next song (the user starts a song right away). */
    fun clear() {
        pendingNext = null
        nextUri = null
        handler.removeCallbacks(enqueuePending)
    }

    /** Must be called for every player state event. */
    fun onPlayerState(s: PlayerState) {
        val uri = s.track?.uri
        if (uri != lastTrackUri) {
            lastTrackUri = uri
            if (uri == nextUri) nextUri = null // the next song has started
        }
        scheduleEnqueue()
    }

    fun skipToNext() {
        val api = player() ?: return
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

    private fun enqueue(uri: String) {
        val api = player() ?: return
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
                onError(it.message)
            }
    }

    private fun scheduleEnqueue() {
        handler.removeCallbacks(enqueuePending)
        val s = playerState() ?: return
        if (pendingNext == null) return
        if (s.isPaused) return // rescheduled on the next state event
        val remaining = s.track.duration - s.playbackPosition
        handler.postDelayed(enqueuePending, maxOf(0L, remaining - ENQUEUE_LEAD_MS))
    }
}
