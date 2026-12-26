package com.melolina.app

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import com.melolina.app.Settings.hideControls
import com.melolina.app.Settings.playImmediately
import com.melolina.app.Settings.requireAuth
import com.melolina.app.Settings.tilesPerRow

class SetupActivity : Activity() {

    private lateinit var list: LinearLayout
    private lateinit var errorView: TextView

    private fun LinearLayout.addCard(card: View) = addCardTo(this, card)

    private fun styledSwitch(title: String, checked: Boolean, onChange: (Boolean) -> Unit) = Switch(this).apply {
        text = title
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
        isChecked = checked
        setPadding(0, dp(8), 0, dp(8))
        // Visible on the dark background: green when on, light grey when off.
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        thumbTintList = ColorStateList(states, intArrayOf(GREEN, 0xFFCCCCCC.toInt()))
        trackTintList = ColorStateList(states, intArrayOf(0x801DB954.toInt(), 0xFF666666.toInt()))
        setOnCheckedChangeListener { _, c -> onChange(c) }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterFullscreen()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(40), dp(24), dp(24))
        }

        root.addView(label("Setup", 30f).apply {
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(4), 0, 0, dp(24))
        })

        root.addCard(card(
            styledSwitch("Play immediately", playImmediately) { playImmediately = it },
            hint("Off: clicking a song while playing only enqueues it as the next song.")
        ))

        // Authentication only makes sense with the slider, so it is hidden while the slider is disabled.
        val authCard = card(
            styledSwitch("Require authentication", requireAuth) { requireAuth = it },
            hint(
                "On: after sliding to unlock, biometric authentication (or the device PIN) is " +
                    "required to show the controls. Needs Android 9 or newer."
            )
        )
        authCard.visibility = if (hideControls) View.VISIBLE else View.GONE

        root.addCard(card(
            styledSwitch("Hide controls behind slider", hideControls) {
                hideControls = it
                authCard.visibility = if (it) View.VISIBLE else View.GONE
            },
            hint(
                "On: the playback controls only show up after sliding to unlock. " +
                    "Off: the controls are always shown and there is no slider."
            )
        ))
        root.addCard(authCard)

        val count = label("$tilesPerRow", 24f).apply {
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        fun step(delta: Int) {
            tilesPerRow += delta
            count.text = "$tilesPerRow"
        }
        val stepper = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, 0)
            addView(roundedButton("−") { step(-1) }.apply { setPadding(dp(24), 0, dp(24), 0); setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f) })
            addView(count, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(roundedButton("+") { step(+1) }.apply { setPadding(dp(24), 0, dp(24), 0); setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f) })
        }
        root.addCard(card(
            label("Tiles per row", 19f),
            stepper,
            hint("Number of songs per row in the grid (${Settings.MIN_TILES_PER_ROW}–${Settings.MAX_TILES_PER_ROW}, default ${Settings.DEFAULT_TILES_PER_ROW}).")
        ))

        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val input = playlistInput()
        errorView = label("", 14f, 0xFFFF6B6B.toInt())
        val add = roundedButton("Add playlist", GREEN, Color.BLACK) {
            val uri = Settings.parsePlaylist(input.text.toString())
            when {
                uri == null -> errorView.text = "Not a valid Spotify playlist URI or URL"
                !Settings.addPlaylist(this, uri) -> errorView.text = "Playlist already added"
                else -> {
                    errorView.text = ""
                    input.text.clear()
                    refresh()
                }
            }
        }
        root.addCard(card(
            label("Playlists", 22f).apply {
                setTypeface(null, Typeface.BOLD)
                setPadding(0, 0, 0, dp(12))
            },
            list,
            input.also { it.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) } },
            errorView.apply { setPadding(0, dp(8), 0, 0) },
            add.also { it.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) } }
        ))

        root.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(4), dp(8), dp(4), 0)
            addView(label("Melolina. Made by Flipsi.", 14f, MUTED),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(label("Version ${BuildConfig.VERSION_NAME}", 14f, MUTED).apply { gravity = Gravity.END })
        })

        // Scrolling content with the Back button fixed at the bottom left.
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF161616.toInt())
            addView(ScrollView(this@SetupActivity).apply {
                isVerticalScrollBarEnabled = false
                addView(root, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            addView(ImageButton(this@SetupActivity).apply {
                setImageResource(R.drawable.ic_back)
                contentDescription = "Back"
                scaleType = ImageView.ScaleType.FIT_CENTER
                setColorFilter(Color.WHITE)
                setPadding(dp(16), dp(16), dp(16), dp(16))
                background = RippleDrawable(
                    ColorStateList.valueOf(0x33FFFFFF), rounded(0xFF333333.toInt(), CONTROL_RADIUS), null
                )
                setOnClickListener { finish() }
            }, LinearLayout.LayoutParams(dp(64), dp(56)).apply {
                gravity = Gravity.START; setMargins(dp(24), dp(12), 0, dp(28))
            })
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
            val isActive = uri == active
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = rounded(
                    0xFF1B1B1B.toInt(), CONTROL_RADIUS, if (isActive) GREEN else CARD_STROKE, if (isActive) 2 else 1
                )
            }
            row.addView(RadioButton(this).apply {
                val name = Settings.cachedName(this@SetupActivity, uri)
                // Playlist title in bold, the URI below it in regular weight.
                val title = name ?: "(loading name…)"
                text = SpannableString("$title\n$uri").apply {
                    setSpan(StyleSpan(Typeface.BOLD), 0, title.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                if (name == null) loadName(uri)
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                setLineSpacing(0f, 1.15f)
                isChecked = isActive
                buttonTintList = ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                    intArrayOf(GREEN, 0xFFCCCCCC.toInt())
                )
                setOnClickListener { Settings.setActive(this@SetupActivity, uri); refresh() }
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(ImageButton(this).apply {
                setImageResource(R.drawable.ic_delete)
                contentDescription = "Delete playlist"
                scaleType = ImageView.ScaleType.FIT_CENTER
                setColorFilter(0xFFDDDDDD.toInt())
                setPadding(dp(12), dp(12), dp(12), dp(12))
                background = RippleDrawable(
                    ColorStateList.valueOf(0x33FFFFFF), rounded(0xFF333333.toInt(), CONTROL_RADIUS), null
                )
                setOnClickListener {
                    Settings.removePlaylist(this@SetupActivity, uri)
                    // Without any playlist the main view shows the welcome screen again.
                    if (Settings.hasPlaylist(this@SetupActivity)) refresh() else finish()
                }
            }, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginStart = dp(8) })
            list.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        }
    }
}
