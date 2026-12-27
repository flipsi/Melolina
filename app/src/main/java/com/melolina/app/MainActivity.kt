package com.melolina.app

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.GridView
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import com.melolina.app.data.Playlists
import com.melolina.app.data.Settings.hideControls
import com.melolina.app.data.Settings.requireAuth
import com.melolina.app.data.Settings.tilesPerRow
import com.melolina.app.playback.PlaybackService
import com.melolina.app.ui.BiometricUnlock
import com.melolina.app.ui.LoadingOverlay
import com.melolina.app.ui.SlideToUnlockView
import com.melolina.app.ui.TileAdapter
import com.melolina.app.ui.color
import com.melolina.app.ui.applyDisplaySettings
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.types.ListItem

/** The main screen: song grid, progress bar and the (optionally slide-to-unlock) playback controls. */
class MainActivity : Activity() {

    private var service: PlaybackService? = null
    private var bound = false
    private val state get() = service?.state
    private val remote get() = service?.remote

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            val svc = (binder as PlaybackService.LocalBinder).service
            service = svc
            svc.setListener(serviceListener)
        }

        override fun onServiceDisconnected(name: ComponentName) {
            service = null
        }
    }

    private val serviceListener = object : PlaybackService.Listener {
        override fun onConnected() {
            status.text = ""
            remote?.let { loadPlaylist(it) }
            onStateChanged()
        }

        override fun onStateChanged() {
            handler.removeCallbacks(ticker)
            ticker.run()
            render()
        }

        override fun onStatus(message: String) {
            status.text = message
            loadingOverlay.hide()
        }
    }

    private val handler = Handler(Looper.getMainLooper())

    private val playlistUri get() = Playlists.active(this)

    private val adapter = TileAdapter(this, object : TileAdapter.Host {
        override val currentUri get() = state?.track?.uri
        override val nextUri get() = service?.nextUri
        override val images get() = remote?.imagesApi
    })

    private val ticker = object : Runnable {
        override fun run() {
            updateProgress()
            if (state?.isPaused == false) handler.postDelayed(this, 250)
        }
    }

    // Shown on startup (app icon on the dark background) until the playlist has loaded.
    private val loadingOverlay = LoadingOverlay(this)
    private val biometricUnlock = BiometricUnlock(this)

    private lateinit var status: TextView
    private lateinit var progress: ProgressBar
    private lateinit var controls: View
    private lateinit var sliderContainer: View
    private lateinit var slider: SlideToUnlockView
    private lateinit var repeat: ImageButton
    private lateinit var playPause: ImageButton

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyDisplaySettings()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        applyDisplaySettings()
        loadingOverlay.show()
        status = findViewById(R.id.status)
        progress = findViewById(R.id.progress)
        controls = findViewById(R.id.controls)
        sliderContainer = findViewById(R.id.sliderContainer)
        slider = findViewById(R.id.unlockSlider)
        slider.onUnlock = { if (requireAuth) authenticate() else showControls() }
        repeat = findViewById(R.id.repeatButton)
        playPause = findViewById(R.id.playPauseButton)

        val grid = findViewById<GridView>(R.id.tiles)
        grid.adapter = adapter
        // Touching the song grid (tap or scroll) hides the controls behind the slider again.
        grid.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) lockControls()
            false // don't consume: clicks and scrolling still work
        }
        grid.setOnItemClickListener { _, _, position, _ -> playTrack(position) }

        findViewById<View>(R.id.settingsButton).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        repeat.setOnClickListener { remote?.playerApi?.toggleRepeat() }
        findViewById<View>(R.id.previousButton).setOnClickListener { remote?.playerApi?.skipPrevious() }
        findViewById<View>(R.id.nextButton).setOnClickListener { service?.skipToNext() }
        playPause.setOnClickListener { togglePlayPause() }
        render()
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 0)
        }
    }

    override fun onStart() {
        super.onStart()
        if (!Playlists.hasAny(this)) { // first start: the welcome screen asks for a playlist
            startActivity(Intent(this, WelcomeActivity::class.java))
            return
        }
        // The number of tiles per row may have changed in settings.
        findViewById<GridView>(R.id.tiles).numColumns = tilesPerRow
        adapter.notifyDataSetChanged()
        // Controls are hidden behind the slider again after every return to the app.
        lockControls()
        // Started (not just bound) so the service outlives the activity, e.g. when the screen locks.
        val intent = Intent(this, PlaybackService::class.java)
        startForegroundService(intent)
        bound = bindService(intent, connection, BIND_AUTO_CREATE)
    }

    override fun onStop() {
        super.onStop()
        handler.removeCallbacksAndMessages(null)
        if (bound) {
            unbindService(connection)
            bound = false
        }
        service = null
    }

    // --- Slide to unlock ---

    private fun lockControls() {
        slider.reset()
        if (!hideControls) { // no slider: the controls are always shown
            showControls()
            return
        }
        sliderContainer.visibility = View.VISIBLE
        controls.visibility = View.GONE
    }

    private fun showControls() {
        sliderContainer.visibility = View.GONE
        controls.visibility = View.VISIBLE
    }

    private fun authenticate() = biometricUnlock.authenticate(
        onSuccess = { showControls() },
        onFailure = {
            slider.reset()
            status.text = getString(R.string.status_auth_failed, it)
        }
    )

    // --- Playlist and playback ---

    private fun loadPlaylist(r: SpotifyAppRemote) {
        val uri = playlistUri
        val playlist = ListItem(uri, uri, null, "", "", false, true)
        r.contentApi.getChildrenOfItem(playlist, 200, 0)
            .setResultCallback { items ->
                adapter.setTracks(items.items.filter { it.playable })
                if (adapter.tracks.isEmpty()) status.text = getString(R.string.status_playlist_empty)
                loadingOverlay.hide()
            }
            .setErrorCallback {
                status.text = getString(R.string.status_playlist_failed, it.message)
                loadingOverlay.hide()
            }
    }

    private fun playTrack(index: Int) {
        service?.playTrack(index, adapter.tracks[index].uri)
    }

    private fun updateProgress() {
        val s = state
        val duration = s?.track?.duration ?: 0L
        if (s == null || duration <= 0) {
            progress.progress = 0
            return
        }
        var pos = s.playbackPosition
        if (!s.isPaused) pos += SystemClock.elapsedRealtime() - (service?.stateTime ?: 0L)
        progress.progress = (pos.coerceIn(0, duration) * progress.max / duration).toInt()
    }

    private fun togglePlayPause() {
        val uri = state?.track?.uri
        service?.togglePlayPause(adapter.tracks.any { it.uri == uri })
    }

    private fun render() {
        val s = state
        playPause.setImageResource(if (s == null || s.isPaused) R.drawable.ic_play else R.drawable.ic_pause)
        // repeat modes: 0 = off, 1 = track, 2 = context
        val mode = s?.playbackOptions?.repeatMode ?: 0
        repeat.setImageResource(if (mode == 1) R.drawable.ic_repeat_one else R.drawable.ic_repeat)
        repeat.setColorFilter(color(if (mode == 0) R.color.inactive else R.color.green))
        adapter.notifyDataSetChanged()
    }
}
