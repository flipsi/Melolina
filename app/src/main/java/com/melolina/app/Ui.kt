package com.melolina.app

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

// Shared look of the setup and welcome screens (dark, rounded, spacious).

const val GREEN = 0xFF1DB954.toInt()
const val CARD = 0xFF222222.toInt()
const val CARD_STROKE = 0xFF333333.toInt()
const val MUTED = 0xFF9A9A9A.toInt()
const val SCREEN_BACKGROUND = 0xFF161616.toInt()
const val CARD_RADIUS = 20
const val CONTROL_RADIUS = 16

fun Context.dp(v: Int) = TypedValue.applyDimension(
    TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
).toInt()

fun Context.label(text: String, size: Float = 18f, color: Int = Color.WHITE) = TextView(this).apply {
    this.text = text
    setTextColor(color)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
}

fun Context.hint(text: String) = label(text, 14f, MUTED).apply {
    setPadding(0, dp(4), 0, 0)
    setLineSpacing(0f, 1.15f)
}

fun Context.rounded(fill: Int, radius: Int, stroke: Int? = null, strokeWidth: Int = 1) =
    GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(radius).toFloat()
        if (stroke != null) setStroke(dp(strokeWidth), stroke)
    }

/** A rounded button with a ripple, replacing the default Material button look. */
fun Context.roundedButton(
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
    background = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), rounded(fill, CONTROL_RADIUS), null)
    setOnClickListener { onClick() }
}

fun Context.card(vararg children: View) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(dp(20), dp(20), dp(20), dp(20))
    background = rounded(CARD, CARD_RADIUS, CARD_STROKE)
    children.forEach { addView(it) }
}

fun Context.addCardTo(parent: LinearLayout, card: View) {
    parent.addView(card, LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = dp(20) })
}

/** The dark rounded input field used for playlist URIs. */
fun Context.playlistInput() = android.widget.EditText(this).apply {
    hint = "Spotify playlist URI or share URL"
    setHintTextColor(0xFF777777.toInt())
    setTextColor(Color.WHITE)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
    setSingleLine()
    setPadding(dp(16), dp(14), dp(16), dp(14))
    background = rounded(SCREEN_BACKGROUND, CONTROL_RADIUS, CARD_STROKE)
}
