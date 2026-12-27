package com.melolina.app

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import com.melolina.app.data.Playlists
import com.melolina.app.ui.accentButton
import com.melolina.app.ui.addCardTo
import com.melolina.app.ui.card
import com.melolina.app.ui.color
import com.melolina.app.ui.dp
import com.melolina.app.ui.applyDisplaySettings
import com.melolina.app.ui.hint
import com.melolina.app.ui.label
import com.melolina.app.ui.playlistInput

/** Shown (only) as long as no playlist is configured; lets the user add the first one. */
class WelcomeActivity : Activity() {

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyDisplaySettings()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val input = playlistInput()
        val error = label("", 14f, color(R.color.error)).apply { setPadding(0, dp(8), 0, 0) }
        val start = accentButton(getString(R.string.welcome_get_started)) {
            val uri = Playlists.parse(input.text.toString())
            if (uri == null) {
                error.text = getString(R.string.error_invalid_playlist)
            } else {
                Playlists.add(this, uri)
                Playlists.setActive(this, uri)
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
            addView(label(getString(R.string.welcome_title), 30f).apply {
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(0, dp(28), 0, dp(8))
            })
            addView(label(getString(R.string.welcome_tagline), 16f, color(R.color.muted)).apply {
                gravity = Gravity.CENTER
                setLineSpacing(0f, 1.15f)
                setPadding(dp(8), 0, dp(8), dp(32))
            })
            addCardTo(this, card(
                label(getString(R.string.welcome_card_title), 22f).apply {
                    setTypeface(null, Typeface.BOLD)
                    setPadding(0, 0, 0, dp(12))
                },
                input,
                error,
                start.also { it.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) } },
                hint(getString(R.string.welcome_hint)).apply { setPadding(0, dp(16), 0, 0) }
            ))
        }

        setContentView(ScrollView(this).apply {
            setBackgroundColor(color(R.color.screen_background))
            isVerticalScrollBarEnabled = false
            addView(content, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        applyDisplaySettings()
    }

    /** There is nothing to go back to without a playlist: leave the app. */
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        finishAffinity()
    }
}
