package com.melolina.app

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.melolina.app.Settings.hideControls
import com.melolina.app.Settings.requireAuth
import com.melolina.app.Settings.tilesPerRow
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.types.ListItem
import com.spotify.protocol.types.PlayerState

class MainActivity : Activity() {

    companion object {
        const val ACTIVE = 0xFF1DB954.toInt()
        const val INACTIVE = 0xFF8A8A8A.toInt()
        const val NEXT = 0xFFFFD60A.toInt()
        const val DIMMED = 0x80FFFFFF.toInt()
    }

    private var service: PlaybackService? = null
    private var bound = false
    private var authenticating = false
    private val state get() = service?.state
    private val nextUri get() = service?.nextUri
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
            hideLoadingOverlay()
        }
    }

    private val handler = Handler(Looper.getMainLooper())

    private val playlistUri get() = Settings.activePlaylist(this)

    private val tracks = mutableListOf<ListItem>()
    private val covers = HashMap<String, Bitmap>()
    private var coverVariants = emptyMap<String, CoverVariant.Variant>()
    private val adapter = TileAdapter()

    private lateinit var status: TextView
    private lateinit var progress: ProgressBar
    private val ticker = object : Runnable {
        override fun run() {
            updateProgress()
            if (state?.isPaused == false) handler.postDelayed(this, 250)
        }
    }
    // Shown on startup (app icon on the dark background) until the playlist has loaded.
    private var loadingOverlay: View? = null
    private lateinit var controls: View
    private lateinit var sliderContainer: View
    private lateinit var slider: SlideToUnlockView
    private lateinit var repeat: ImageButton
    private lateinit var playPause: ImageButton

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterFullscreen()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        enterFullscreen()
        showLoadingOverlay()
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

        findViewById<View>(R.id.setupButton).setOnClickListener {
            startActivity(Intent(this, SetupActivity::class.java))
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
        if (!Settings.hasPlaylist(this)) { // first start: the welcome screen asks for a playlist
            startActivity(Intent(this, WelcomeActivity::class.java))
            return
        }
        // The number of tiles per row may have changed in setup.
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

    private fun showLoadingOverlay() {
        val overlay = FrameLayout(this).apply {
            setBackgroundColor(0xFF161616.toInt())
            isClickable = true // swallow touches while loading
            addView(ImageView(context).apply { setImageResource(R.mipmap.ic_launcher) },
                FrameLayout.LayoutParams(dp(112), dp(112), Gravity.CENTER))
        }
        findViewById<ViewGroup>(android.R.id.content).addView(
            overlay, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        loadingOverlay = overlay
    }

    private fun hideLoadingOverlay() {
        val overlay = loadingOverlay ?: return
        loadingOverlay = null
        overlay.animate().alpha(0f).setDuration(250).withEndAction {
            (overlay.parent as? ViewGroup)?.removeView(overlay)
        }.start()
    }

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

    private fun authenticate() {
        if (Build.VERSION.SDK_INT < 28) { // no BiometricPrompt available
            showControls()
            return
        }
        if (authenticating) return
        authenticating = true
        val cancel = CancellationSignal()
        val builder = BiometricPrompt.Builder(this)
            .setTitle("Unlock controls")
        if (Build.VERSION.SDK_INT >= 30) {
            builder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
        } else {
            builder.setNegativeButton("Cancel", mainExecutor) { _, _ -> }
        }
        builder.build().authenticate(cancel, mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                authenticating = false
                showControls()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                authenticating = false
                slider.reset()
                status.text = "Authentication failed: $errString"
            }
        })
    }

    private fun loadPlaylist(r: SpotifyAppRemote) {
        val uri = playlistUri
        val playlist = ListItem(uri, uri, null, "", "", false, true)
        r.contentApi.getChildrenOfItem(playlist, 200, 0)
            .setResultCallback { items ->
                tracks.clear()
                tracks.addAll(items.items.filter { it.playable })
                coverVariants = CoverVariant.variants(tracks.map { it.uri to it.imageUri?.raw })
                covers.clear()
                adapter.notifyDataSetChanged()
                if (tracks.isEmpty()) status.text = "Playlist is empty"
                hideLoadingOverlay()
            }
            .setErrorCallback {
                status.text = "Could not load playlist: ${it.message}"
                hideLoadingOverlay()
            }
    }

    private fun playTrack(index: Int) {
        service?.playTrack(index, tracks[index].uri)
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
        service?.togglePlayPause(tracks.any { it.uri == uri })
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
                addView(SquareImageView(context).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setBackgroundColor(0xFF2A2A2A.toInt())
                    // Rounded cover corners
                    clipToOutline = true
                    outlineProvider = object : android.view.ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: android.graphics.Outline) {
                            outline.setRoundRect(0, 0, view.width, view.height, dp(12).toFloat())
                        }
                    }
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                    )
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

            val current = state?.track?.uri == item.uri
            title.text = item.title
            title.setTextColor(if (current) ACTIVE else Color.WHITE)
            title.setTypeface(null, if (current) Typeface.BOLD else Typeface.NORMAL)
            subtitle.text = item.subtitle

            val isNext = item.uri == nextUri
            tile.setPadding(dp(6), dp(6), dp(6), dp(6))
            tile.background = if (isNext) GradientDrawable().apply {
                setStroke(dp(3), NEXT)
                cornerRadius = dp(18).toFloat()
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
                        val shown = CoverVariant.apply(bmp, coverVariants[item.uri])
                        covers[item.uri] = shown
                        if (cover.tag == item.uri) cover.setImageBitmap(shown)
                    }
                }
            }
            return tile
        }
    }
}
