package com.melolina.app

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView

/** Shown (only) as long as no playlist is configured; lets the user add the first one. */
class WelcomeActivity : Activity() {

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterFullscreen()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val input = playlistInput()
        val error = label("", 14f, 0xFFFF6B6B.toInt()).apply { setPadding(0, dp(8), 0, 0) }
        val start = roundedButton("Get started", GREEN, Color.BLACK) {
            val uri = Settings.parsePlaylist(input.text.toString())
            if (uri == null) {
                error.text = "Not a valid Spotify playlist URI or URL"
            } else {
                Settings.addPlaylist(this, uri)
                Settings.setActive(this, uri)
                finish() // back to the main screen, which now finds a playlist
            }
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(64), dp(24), dp(40))
            addView(ImageView(context).apply {
                setImageResource(R.mipmap.ic_launcher)
            }, LinearLayout.LayoutParams(dp(112), dp(112)))
            addView(label("Welcome to Melolina", 30f).apply {
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(0, dp(28), 0, dp(8))
            })
            addView(label("Pick the next song with ease, without interrupting the current one.", 16f, MUTED).apply {
                gravity = Gravity.CENTER
                setLineSpacing(0f, 1.15f)
                setPadding(dp(8), 0, dp(8), dp(32))
            })
            addCardTo(this, card(
                label("Add your first playlist", 22f).apply {
                    setTypeface(null, Typeface.BOLD)
                    setPadding(0, 0, 0, dp(12))
                },
                input,
                error,
                start.also { it.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) } },
                hint("In Spotify, open a playlist, tap \u22EF, then Share \u2192 Copy link, and paste it here. " +
                    "You can change or add playlists later in the setup.").apply { setPadding(0, dp(16), 0, 0) }
            ))
        }

        setContentView(ScrollView(this).apply {
            setBackgroundColor(SCREEN_BACKGROUND)
            isVerticalScrollBarEnabled = false
            addView(content, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        enterFullscreen()
    }

    /** There is nothing to go back to without a playlist: leave the app. */
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        finishAffinity()
    }
}
