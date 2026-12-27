package com.melolina.app.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import com.melolina.app.R

// Shared look of the settings and welcome screens (dark, rounded, spacious).

fun Context.label(text: String, size: Float = 18f, color: Int = color(R.color.text_primary)) = TextView(this).apply {
    this.text = text
    setTextColor(color)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
}

fun Context.hint(text: String) = label(text, 14f, color(R.color.muted)).apply {
    setPadding(0, dp(4), 0, 0)
    setLineSpacing(0f, 1.15f)
}

fun Context.rounded(fill: Int, radius: Int, stroke: Int? = null, strokeWidth: Int = 1) =
    GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(radius).toFloat()
        if (stroke != null) setStroke(dp(strokeWidth), stroke)
    }

/** A rounded, filled background with a white ripple. */
fun Context.rippleBackground(fill: Int, radius: Int = Dimens.CONTROL_RADIUS) =
    RippleDrawable(ColorStateList.valueOf(color(R.color.ripple)), rounded(fill, radius), null)

/** A rounded button with a ripple, replacing the default Material button look. */
fun Context.roundedButton(
    label: String,
    fill: Int = color(R.color.control_fill),
    textColor: Int = color(R.color.text_primary),
    onClick: () -> Unit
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
    background = rippleBackground(fill)
    setOnClickListener { onClick() }
}

/** The green primary action button. */
fun Context.accentButton(label: String, onClick: () -> Unit) =
    roundedButton(label, color(R.color.green), color(R.color.on_accent), onClick)

/** A square-ish rounded icon button. [padding] is in dp. */
fun Context.iconButton(
    icon: Int, description: String, tint: Int, padding: Int, onClick: () -> Unit
) = ImageButton(this).apply {
    setImageResource(icon)
    contentDescription = description
    scaleType = ImageView.ScaleType.FIT_CENTER
    setColorFilter(tint)
    setPadding(dp(padding), dp(padding), dp(padding), dp(padding))
    background = rippleBackground(color(R.color.control_fill))
    setOnClickListener { onClick() }
}

/** A switch that is visible on the dark background: green when on, light grey when off. */
fun Context.toggle(title: String, checked: Boolean, onChange: (Boolean) -> Unit) = Switch(this).apply {
    text = title
    setTextColor(color(R.color.text_primary))
    setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
    isChecked = checked
    setPadding(0, dp(8), 0, dp(8))
    val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
    thumbTintList = ColorStateList(states, intArrayOf(color(R.color.green), color(R.color.control_off)))
    trackTintList = ColorStateList(states, intArrayOf(color(R.color.switch_track_on), color(R.color.switch_track_off)))
    setOnCheckedChangeListener { _, c -> onChange(c) }
}

fun Context.card(vararg children: View) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(dp(20), dp(20), dp(20), dp(20))
    background = rounded(color(R.color.card), Dimens.CARD_RADIUS, color(R.color.card_stroke))
    children.forEach { addView(it) }
}

fun Context.addCardTo(parent: LinearLayout, card: View) {
    parent.addView(card, LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = dp(20) })
}

/** The dark rounded input field used for playlist URIs. */
fun Context.playlistInput() = EditText(this).apply {
    hint = getString(R.string.playlist_input_hint)
    setHintTextColor(color(R.color.input_hint))
    setTextColor(color(R.color.text_primary))
    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
    setSingleLine()
    setPadding(dp(16), dp(14), dp(16), dp(14))
    background = rounded(color(R.color.screen_background), Dimens.CONTROL_RADIUS, color(R.color.card_stroke))
}
