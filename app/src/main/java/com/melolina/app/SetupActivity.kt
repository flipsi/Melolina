package com.melolina.app

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import com.melolina.app.Settings.playImmediately
import com.melolina.app.Settings.requireAuth

class SetupActivity : Activity() {

    private lateinit var list: LinearLayout
    private lateinit var errorView: TextView

    private fun dp(v: Int) = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
    ).toInt()

    private fun label(text: String, size: Float = 16f, color: Int = Color.WHITE) = TextView(this).apply {
        this.text = text
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterFullscreen()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(16))
        }

        root.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            addView(label("Setup", 22f))
        })

        root.addView(Switch(this).apply {
            text = "Play immediately"
            setTextColor(Color.WHITE)
            isChecked = playImmediately
            setPadding(0, dp(16), 0, dp(16))
            // Visible on the dark background: green when on, light grey when off.
            val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
            thumbTintList = ColorStateList(states, intArrayOf(0xFF1DB954.toInt(), 0xFFCCCCCC.toInt()))
            trackTintList = ColorStateList(states, intArrayOf(0x801DB954.toInt(), 0xFF666666.toInt()))
            setOnCheckedChangeListener { _, checked -> playImmediately = checked }
        })
        root.addView(label(
            "Off: clicking a song while playing only enqueues it as the next song.",
            12f, 0xFF9A9A9A.toInt()
        ))

        root.addView(Switch(this).apply {
            text = "Require authentication"
            setTextColor(Color.WHITE)
            isChecked = requireAuth
            setPadding(0, dp(16), 0, dp(16))
            val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
            thumbTintList = ColorStateList(states, intArrayOf(0xFF1DB954.toInt(), 0xFFCCCCCC.toInt()))
            trackTintList = ColorStateList(states, intArrayOf(0x801DB954.toInt(), 0xFF666666.toInt()))
            setOnCheckedChangeListener { _, checked -> requireAuth = checked }
        })
        root.addView(label(
            "On: after sliding to unlock, biometric authentication (or the device PIN) is required " +
                "to show the controls. Needs Android 9 or newer.",
            12f, 0xFF9A9A9A.toInt()
        ))

        root.addView(label("Playlists", 18f).apply { setPadding(0, dp(24), 0, dp(8)) })
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(list)

        val input = EditText(this).apply {
            hint = "Spotify playlist URI or share URL"
            setHintTextColor(0xFF777777.toInt())
            setTextColor(Color.WHITE)
            setSingleLine()
        }
        errorView = label("", 12f, 0xFFFF6B6B.toInt())
        root.addView(input)
        root.addView(errorView)
        root.addView(Button(this).apply {
            text = "Add playlist"
            setOnClickListener {
                val uri = Settings.parsePlaylist(input.text.toString())
                when {
                    uri == null -> errorView.text = "Not a valid Spotify playlist URI or URL"
                    !Settings.addPlaylist(this@SetupActivity, uri) -> errorView.text = "Playlist already added"
                    else -> {
                        errorView.text = ""
                        input.text.clear()
                        refresh()
                    }
                }
            }
        })

        root.addView(label("Version ${BuildConfig.VERSION_NAME}", 12f, 0xFF9A9A9A.toInt()).apply {
            setPadding(0, dp(32), 0, 0)
        })

        // Scrolling content with the Back button fixed at the bottom left.
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF161616.toInt())
            addView(ScrollView(this@SetupActivity).apply {
                addView(root, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            addView(Button(this@SetupActivity).apply {
                text = "← Back"
                setOnClickListener { finish() }
            }, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { gravity = android.view.Gravity.START; setMargins(dp(16), dp(8), 0, dp(16)) })
        })
        enterFullscreen()
        refresh()
    }

    private val loading = mutableSetOf<String>()

    private fun loadName(uri: String) {
        if (!loading.add(uri)) return
        Thread {
            val name = Settings.fetchName(this, uri)
            runOnUiThread {
                loading.remove(uri)
                if (name != null) refresh()
            }
        }.start()
    }

    private fun refresh() {
        list.removeAllViews()
        val playlists = Settings.playlists(this)
        val active = Settings.activePlaylist(this)
        for (uri in playlists) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
            }
            row.addView(RadioButton(this).apply {
                val name = Settings.cachedName(this@SetupActivity, uri)
                text = "${name ?: "(loading name…)"}\n$uri"
                if (name == null) loadName(uri)
                setTextColor(Color.WHITE)
                isChecked = uri == active
                buttonTintList = ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                    intArrayOf(0xFF1DB954.toInt(), 0xFFCCCCCC.toInt())
                )
                setOnClickListener { Settings.setActive(this@SetupActivity, uri); refresh() }
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            if (playlists.size > 1) {
                row.addView(Button(this).apply {
                    text = "Remove"
                    setOnClickListener { Settings.removePlaylist(this@SetupActivity, uri); refresh() }
                })
            }
            list.addView(row)
        }
    }
}
