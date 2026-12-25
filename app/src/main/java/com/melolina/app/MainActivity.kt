package com.melolina.app

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.melolina.app.Settings.playImmediately
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.client.Subscription
import com.spotify.protocol.types.ListItem
import com.spotify.protocol.types.PlayerState

class MainActivity : Activity() {

    companion object {
        const val ACTIVE = 0xFF1DB954.toInt()
        const val INACTIVE = 0xFFFFFFFF.toInt()
        const val NEXT = 0xFFFFD60A.toInt()
        const val DIMMED = 0x80FFFFFF.toInt()
        const val ENQUEUE_LEAD_MS = 2000L
        const val SKIP_DELAY_MS = 300L
    }

    private var remote: SpotifyAppRemote? = null
    private var subscription: Subscription<PlayerState>? = null
    private var state: PlayerState? = null

    private val handler = Handler(Looper.getMainLooper())
    private var pendingNext: String? = null
    // The song chosen as next (stays set after it was enqueued, until it starts playing).
    private var nextUri: String? = null
    private var lastTrackUri: String? = null
    private val enqueuePending = Runnable {
        val uri = pendingNext ?: return@Runnable
        pendingNext = null
        enqueue(uri)
    }
    private var enqueueInFlight = false
    private var skipAfterEnqueue = false

    private val playlistUri get() = Settings.activePlaylist(this)

    private val tracks = mutableListOf<ListItem>()
    private val covers = HashMap<String, Bitmap>()
    private val adapter = TileAdapter()

    private lateinit var status: TextView
    private lateinit var progress: ProgressBar
    private var stateTime = 0L
    private val ticker = object : Runnable {
        override fun run() {
            updateProgress()
            if (state?.isPaused == false) handler.postDelayed(this, 250)
        }
    }
    private lateinit var repeat: ImageButton
    private lateinit var playPause: ImageButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        status = findViewById(R.id.status)
        progress = findViewById(R.id.progress)
        repeat = findViewById(R.id.repeatButton)
        playPause = findViewById(R.id.playPauseButton)

        val grid = findViewById<GridView>(R.id.tiles)
        grid.adapter = adapter
        grid.setOnItemClickListener { _, _, position, _ -> playTrack(position) }

        findViewById<View>(R.id.setupButton).setOnClickListener {
            startActivity(Intent(this, SetupActivity::class.java))
        }
        repeat.setOnClickListener { remote?.playerApi?.toggleRepeat() }
        findViewById<View>(R.id.previousButton).setOnClickListener { remote?.playerApi?.skipPrevious() }
        findViewById<View>(R.id.nextButton).setOnClickListener { skipToNext() }
        playPause.setOnClickListener { togglePlayPause() }
        render()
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
                status.text = ""
                subscription = appRemote.playerApi.subscribeToPlayerState()
                    .setEventCallback { s ->
                        state = s
                        stateTime = SystemClock.elapsedRealtime()
                        handler.removeCallbacks(ticker)
                        ticker.run()
                        updateNext(s); render(); scheduleEnqueue() }
                loadPlaylist(appRemote)
            }

            override fun onFailure(error: Throwable) {
                status.text = "Connection failed: ${error.message}"
            }
        })
    }

    override fun onStop() {
        super.onStop()
        handler.removeCallbacksAndMessages(null)
        pendingNext = null
        nextUri = null
        lastTrackUri = null
        enqueueInFlight = false
        skipAfterEnqueue = false
        subscription?.cancel()
        subscription = null
        remote?.let { SpotifyAppRemote.disconnect(it) }
        remote = null
    }

    private fun loadPlaylist(r: SpotifyAppRemote) {
        val uri = playlistUri
        val playlist = ListItem(uri, uri, null, "", "", false, true)
        r.contentApi.getChildrenOfItem(playlist, 200, 0)
            .setResultCallback { items ->
                tracks.clear()
                nextUri = null
                tracks.addAll(items.items.filter { it.playable })
                adapter.notifyDataSetChanged()
                if (tracks.isEmpty()) status.text = "Playlist is empty"
            }
            .setErrorCallback { status.text = "Could not load playlist: ${it.message}" }
    }

    private fun playTrack(index: Int) {
        val api = remote?.playerApi ?: return
        val playing = state?.let { !it.isPaused } ?: false
        if (playing && !playImmediately) {
            // The SDK can't insert at the front of the queue, so remember the song
            // and enqueue it shortly before the current one ends.
            pendingNext = tracks[index].uri
            nextUri = pendingNext
            adapter.notifyDataSetChanged()
            scheduleEnqueue()
        } else {
            pendingNext = null
            nextUri = null
            handler.removeCallbacks(enqueuePending)
            val uri = playlistUri
            api.play(uri).setResultCallback { api.skipToIndex(uri, index) }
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
                status.text = "Could not enqueue song: ${it.message}"
            }
    }

    private fun skipToNext() {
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

    private fun updateProgress() {
        val s = state
        val duration = s?.track?.duration ?: 0L
        if (s == null || duration <= 0) {
            progress.progress = 0
            return
        }
        var pos = s.playbackPosition
        if (!s.isPaused) pos += SystemClock.elapsedRealtime() - stateTime
        progress.progress = (pos.coerceIn(0, duration) * progress.max / duration).toInt()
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

    private fun togglePlayPause() {
        val api = remote?.playerApi ?: return
        val s = state
        when {
            s != null && !s.isPaused -> api.pause()
            s != null && tracks.any { it.uri == s.track?.uri } -> api.resume()
            else -> api.play(playlistUri)
        }
    }

    private fun render() {
        val s = state
        playPause.setImageResource(if (s == null || s.isPaused) R.drawable.ic_play else R.drawable.ic_pause)
        // repeat modes: 0 = off, 1 = track, 2 = context
        val mode = s?.playbackOptions?.repeatMode ?: 0
        repeat.setImageResource(if (mode == 1) R.drawable.ic_repeat_one else R.drawable.ic_repeat)
        repeat.setColorFilter(if (mode == 0) INACTIVE else ACTIVE)
        adapter.notifyDataSetChanged()
    }

    private fun dp(v: Int) = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
    ).toInt()

    private inner class TileAdapter : BaseAdapter() {
        override fun getCount() = tracks.size
        override fun getItem(position: Int) = tracks[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val tile = convertView as? LinearLayout ?: LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                addView(ImageView(context).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setBackgroundColor(0xFF2A2A2A.toInt())
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0)
                })
                addView(TextView(context).apply {
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    setPadding(0, dp(6), 0, 0)
                })
                addView(TextView(context).apply {
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setTextColor(0xFF9A9A9A.toInt())
                })
            }
            val item = tracks[position]
            val cover = tile.getChildAt(0) as ImageView
            val title = tile.getChildAt(1) as TextView
            val subtitle = tile.getChildAt(2) as TextView

            // Square cover: height follows the grid column width.
            val width = (parent as GridView).columnWidth
            cover.layoutParams.height = if (width > 0) width else dp(160)

            val current = state?.track?.uri == item.uri
            title.text = item.title
            title.setTextColor(if (current) ACTIVE else Color.WHITE)
            title.setTypeface(null, if (current) Typeface.BOLD else Typeface.NORMAL)
            subtitle.text = item.subtitle

            val isNext = item.uri == nextUri
            tile.setPadding(dp(4), dp(4), dp(4), dp(4))
            tile.background = if (isNext) GradientDrawable().apply {
                setStroke(dp(3), NEXT)
                cornerRadius = dp(6).toFloat()
            } else null

            cover.tag = item.uri
            val cached = covers[item.uri]
            if (cached != null) {
                cover.setImageBitmap(cached)
            } else {
                cover.setImageBitmap(null)
                val uri = item.imageUri
                if (uri != null) {
                    remote?.imagesApi?.getImage(uri)?.setResultCallback { bmp ->
                        covers[item.uri] = bmp
                        if (cover.tag == item.uri) cover.setImageBitmap(bmp)
                    }
                }
            }
            return tile
        }
    }
}
