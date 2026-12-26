package com.melolina.app

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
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

    companion object {
        const val GREEN = 0xFF1DB954.toInt()
        const val CARD = 0xFF222222.toInt()
        const val CARD_STROKE = 0xFF333333.toInt()
        const val MUTED = 0xFF9A9A9A.toInt()
        const val CARD_RADIUS = 20
        const val CONTROL_RADIUS = 16
    }

    private lateinit var list: LinearLayout
    private lateinit var errorView: TextView

    private fun dp(v: Int) = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
    ).toInt()

    private fun label(text: String, size: Float = 18f, color: Int = Color.WHITE) = TextView(this).apply {
        this.text = text
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
    }

    private fun rounded(fill: Int, radius: Int, stroke: Int? = null, strokeWidth: Int = 1) =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(radius).toFloat()
            if (stroke != null) setStroke(dp(strokeWidth), stroke)
        }

    /** A rounded button with a ripple, replacing the default Material button look. */
    private fun roundedButton(
        label: String, fill: Int = 0xFF333333.toInt(), textColor: Int = Color.WHITE, onClick: () -> Unit
    ) = Button(this).apply {
        text = label
        isAllCaps = false
        setTextColor(textColor)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        setTypeface(null, Typeface.BOLD)
        minHeight = dp(56)
        minimumHeight = dp(56)
        setPadding(dp(24), 0, dp(24), 0)
        stateListAnimator = null
        background = RippleDrawable(
            ColorStateList.valueOf(0x33FFFFFF), rounded(fill, CONTROL_RADIUS), null
        )
        setOnClickListener { onClick() }
    }

    private fun card(vararg children: android.view.View) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(20), dp(20), dp(20))
        background = rounded(CARD, CARD_RADIUS, CARD_STROKE)
        children.forEach { addView(it) }
    }

    private fun LinearLayout.addCard(card: android.view.View) {
        addView(card, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(20) })
    }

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

    private fun hint(text: String) = label(text, 14f, MUTED).apply {
        setPadding(0, dp(4), 0, 0)
        setLineSpacing(0f, 1.15f)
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

        root.addCard(card(
            styledSwitch("Hide controls behind slider", hideControls) { hideControls = it },
            hint(
                "On: the playback controls only show up after sliding to unlock. " +
                    "Off: the controls are always shown and there is no slider."
            )
        ))

        root.addCard(card(
            styledSwitch("Require authentication", requireAuth) { requireAuth = it },
            hint(
                "On: after sliding to unlock, biometric authentication (or the device PIN) is " +
                    "required to show the controls. Only applies if the controls are hidden behind " +
                    "the slider. Needs Android 9 or newer."
            )
        ))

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
        val input = EditText(this).apply {
            hint = "Spotify playlist URI or share URL"
            setHintTextColor(0xFF777777.toInt())
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setSingleLine()
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(0xFF161616.toInt(), CONTROL_RADIUS, CARD_STROKE)
        }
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

        root.addView(label("Melolina Version ${BuildConfig.VERSION_NAME}", 14f, MUTED).apply {
            setPadding(dp(4), dp(8), 0, 0)
        })

        // Scrolling content with the Back button fixed at the bottom left.
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF161616.toInt())
            addView(ScrollView(this@SetupActivity).apply {
                isVerticalScrollBarEnabled = false
                addView(root, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            addView(roundedButton("←  Back") { finish() }, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { gravity = Gravity.START; setMargins(dp(24), dp(12), 0, dp(28)) })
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
                text = "${name ?: "(loading name…)"}\n$uri"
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
            if (playlists.size > 1) {
                row.addView(roundedButton("Remove") {
                    Settings.removePlaylist(this, uri); refresh()
                }.apply { minHeight = dp(44); minimumHeight = dp(44); setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f) })
            }
            list.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        }
    }
}
