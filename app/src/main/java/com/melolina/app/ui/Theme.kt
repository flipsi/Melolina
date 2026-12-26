package com.melolina.app.ui

import android.content.Context
import android.util.TypedValue

/** Shared sizes (in dp). Colors live in res/values/colors.xml. */
object Dimens {
    const val CARD_RADIUS = 20
    const val CONTROL_RADIUS = 16
    const val TILE_COVER_RADIUS = 12
    const val TILE_HIGHLIGHT_RADIUS = 18
}

fun Context.color(id: Int) = getColor(id)

fun Context.dp(v: Int) = TypedValue.applyDimension(
    TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
).toInt()
