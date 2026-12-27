package com.melolina.app

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.ScrollView
import android.widget.TextView
import com.melolina.app.data.PlaylistNames
import com.melolina.app.data.Playlists
import com.melolina.app.data.Settings
import com.melolina.app.data.Settings.fullscreen
import com.melolina.app.data.Settings.hideControls
import com.melolina.app.data.Settings.keepScreenOn
import com.melolina.app.data.Settings.playImmediately
import com.melolina.app.data.Settings.requireAuth
import com.melolina.app.data.Settings.tilesPerRow
import com.melolina.app.ui.Dimens
import com.melolina.app.ui.accentButton
import com.melolina.app.ui.addCardTo
import com.melolina.app.ui.card
import com.melolina.app.ui.color
import com.melolina.app.ui.dp
import com.melolina.app.ui.applyDisplaySettings
import com.melolina.app.ui.hint
import com.melolina.app.ui.iconButton
import com.melolina.app.ui.label
import com.melolina.app.ui.playlistInput
import com.melolina.app.ui.rounded
import com.melolina.app.ui.roundedButton
import com.melolina.app.ui.toggle

/** Options, tiles per row and playlist management. */
class SettingsActivity : Activity() {

    private lateinit var playlistList: LinearLayout
    private lateinit var errorView: TextView
    private val loadingNames = mutableSetOf<String>()

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyDisplaySettings()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(40), dp(24), dp(24))
        }

        root.addView(label(getString(R.string.settings_title), 30f).apply {
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(4), 0, 0, dp(24))
        })
        addCardTo(root, fullscreenCard())
        addCardTo(root, keepScreenOnCard())
        addCardTo(root, playImmediatelyCard())
        // Authentication only makes sense with the slider, so it is hidden while the slider is disabled.
        val authCard = requireAuthCard()
        authCard.visibility = if (hideControls) View.VISIBLE else View.GONE
        addCardTo(root, hideControlsCard(authCard))
        addCardTo(root, authCard)
        addCardTo(root, tilesPerRowCard())
        addCardTo(root, playlistsCard())
        root.addView(footer())

        // Scrolling content with the Back button fixed at the bottom left.
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(color(R.color.screen_background))
            addView(ScrollView(this@SettingsActivity).apply {
                isVerticalScrollBarEnabled = false
                addView(root, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            addView(iconButton(R.drawable.ic_back, getString(R.string.settings_back), color(R.color.text_primary), 16) { finish() },
                LinearLayout.LayoutParams(dp(64), dp(56)).apply {
                    gravity = Gravity.START; setMargins(dp(24), dp(12), 0, dp(28))
                })
        })
        applyDisplaySettings()
        refreshPlaylists()
    }

    // --- Cards ---

    private fun fullscreenCard() = card(
        toggle(getString(R.string.settings_fullscreen), fullscreen) { fullscreen = it; applyDisplaySettings() },
        hint(getString(R.string.settings_fullscreen_hint))
    )

    private fun keepScreenOnCard() = card(
        toggle(getString(R.string.settings_keep_screen_on), keepScreenOn) { keepScreenOn = it; applyDisplaySettings() },
        hint(getString(R.string.settings_keep_screen_on_hint))
    )

    private fun playImmediatelyCard() = card(
        toggle(getString(R.string.settings_play_immediately), playImmediately) { playImmediately = it },
        hint(getString(R.string.settings_play_immediately_hint))
    )

    private fun hideControlsCard(authCard: View) = card(
        toggle(getString(R.string.settings_hide_controls), hideControls) {
            hideControls = it
            authCard.visibility = if (it) View.VISIBLE else View.GONE
        },
        hint(getString(R.string.settings_hide_controls_hint))
    )

    private fun requireAuthCard() = card(
        toggle(getString(R.string.settings_require_auth), requireAuth) { requireAuth = it },
        hint(getString(R.string.settings_require_auth_hint))
    )

    private fun tilesPerRowCard(): View {
        val count = label("$tilesPerRow", 24f).apply {
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        fun step(delta: Int) {
            tilesPerRow += delta
            count.text = "$tilesPerRow"
        }
        fun stepButton(text: String, delta: Int) = roundedButton(text) { step(delta) }.apply {
            setPadding(dp(24), 0, dp(24), 0)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
        }
        val stepper = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, 0)
            addView(stepButton(getString(R.string.settings_decrease), -1))
            addView(count, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(stepButton(getString(R.string.settings_increase), +1))
        }
        return card(
            label(getString(R.string.settings_tiles_per_row), 19f),
            stepper,
            hint(getString(R.string.settings_tiles_per_row_hint, Settings.MIN_TILES_PER_ROW, Settings.MAX_TILES_PER_ROW, Settings.DEFAULT_TILES_PER_ROW))
        )
    }

    private fun playlistsCard(): View {
        playlistList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val input = playlistInput()
        errorView = label("", 14f, color(R.color.error))
        val add = accentButton(getString(R.string.settings_add_playlist)) {
            val uri = Playlists.parse(input.text.toString())
            when {
                uri == null -> errorView.text = getString(R.string.error_invalid_playlist)
                !Playlists.add(this, uri) -> errorView.text = getString(R.string.settings_playlist_exists)
                else -> {
                    errorView.text = ""
                    input.text.clear()
                    refreshPlaylists()
                }
            }
        }
        return card(
            label(getString(R.string.settings_playlists), 22f).apply {
                setTypeface(null, Typeface.BOLD)
                setPadding(0, 0, 0, dp(12))
            },
            playlistList,
            input.also { it.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) } },
            errorView.apply { setPadding(0, dp(8), 0, 0) },
            add.also { it.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) } }
        )
    }

    private fun footer() = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(dp(4), dp(8), dp(4), 0)
        addView(label(getString(R.string.settings_footer_author), 14f, color(R.color.muted)),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        addView(label(getString(R.string.settings_footer_version, BuildConfig.VERSION_NAME), 14f, color(R.color.muted)).apply { gravity = Gravity.END })
    }

    // --- Playlist list ---

    private fun loadName(uri: String) {
        if (!loadingNames.add(uri)) return
        Thread {
            val name = PlaylistNames.fetch(this, uri)
            runOnUiThread {
                loadingNames.remove(uri)
                if (name != null) refreshPlaylists()
            }
        }.start()
    }

    private fun refreshPlaylists() {
        playlistList.removeAllViews()
        val active = Playlists.active(this)
        for (uri in Playlists.all(this)) {
            playlistList.addView(playlistRow(uri, uri == active), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        }
    }

    private fun playlistRow(uri: String, isActive: Boolean) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12), dp(10), dp(12), dp(10))
        background = rounded(
            color(R.color.row_background), Dimens.CONTROL_RADIUS,
            color(if (isActive) R.color.green else R.color.card_stroke), if (isActive) 2 else 1
        )
        addView(playlistRadio(uri, isActive), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        addView(iconButton(R.drawable.ic_delete, getString(R.string.settings_delete_playlist), color(R.color.icon_light), 12) {
            Playlists.remove(this@SettingsActivity, uri)
            // Without any playlist the main view shows the welcome screen again.
            if (Playlists.hasAny(this@SettingsActivity)) refreshPlaylists() else finish()
        }, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginStart = dp(8) })
    }

    private fun playlistRadio(uri: String, isActive: Boolean) = RadioButton(this).apply {
        val name = PlaylistNames.cached(this@SettingsActivity, uri)
        // Playlist title in bold, the URI below it in regular weight.
        val title = name ?: getString(R.string.settings_playlist_loading_name)
        text = SpannableString("$title\n$uri").apply {
            setSpan(StyleSpan(Typeface.BOLD), 0, title.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        if (name == null) loadName(uri)
        setTextColor(color(R.color.text_primary))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        setLineSpacing(0f, 1.15f)
        isChecked = isActive
        buttonTintList = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(color(R.color.green), color(R.color.control_off))
        )
        setOnClickListener { Playlists.setActive(this@SettingsActivity, uri); refreshPlaylists() }
    }
}
