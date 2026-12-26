package com.melolina.app.covers

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect

/** Draws a [CoverVariants.Variant] onto a cover: a zoomed crop plus an emoji badge on a disc. */
class CoverBadge(
    /** Disc colors (opaque RGB). The next color is used once all emojis were used. */
    private val discColors: IntArray
) {
    companion object {
        private const val ZOOM = 1.7f
        private const val DISC_ALPHA = 0xD0
        private val EMOJIS = listOf(
            "⭐", "🚀", "🐶", "🌈", "🎈", "🍕", "🦖", "⚽", "🐱", "🍎", "🚗", "🌞", "🌙", "🐸", "🦄", "🍦",
            "🎸", "🐘", "🦁", "🐢", "🐠", "🦋", "🐝", "🍓", "🍌", "🍩", "🎂", "🚂", "✈️", "🚒", "⛵", "🏰",
            "🎨", "🥁", "🎺", "🌻", "🌲", "🍄", "🐞", "🐙", "🦊", "🐼", "🐧", "🐵", "🐷", "🐮", "🐴", "🐰",
            "🍉", "🍇", "🍪", "🧸", "🎁", "🔔", "💎", "🔥", "❄️", "⚡", "🌵", "🎃", "👑", "🪁", "🛸", "🤖"
        )
    }

    /** Returns [src] itself when [v] is null (plain cover), otherwise a new bitmap. */
    fun apply(src: Bitmap, v: CoverVariants.Variant?): Bitmap {
        if (v == null) return src
        val size = minOf(src.width, src.height)
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // Zoom into one of the four quadrants (cycling), so crops differ per variant.
        val crop = (size / ZOOM).toInt()
        val q = (v.crop - 1) % 4
        val left = if (q % 2 == 0) 0 else src.width - crop
        val top = if (q < 2) 0 else src.height - crop
        canvas.drawBitmap(src, Rect(left, top, left + crop, top + crop), Rect(0, 0, size, size),
            Paint(Paint.FILTER_BITMAP_FLAG))

        // Emoji badge on a dark disc.
        val radius = size * 0.17f
        val cx = size - radius - size * 0.05f
        val cy = size - radius - size * 0.05f
        val disc = discColors[(v.badge / EMOJIS.size) % discColors.size]
        canvas.drawCircle(cx, cy, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = (disc and 0xFFFFFF) or (DISC_ALPHA shl 24)
        })
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = radius * 1.2f
            textAlign = Paint.Align.CENTER
        }
        val baseline = cy - (text.descent() + text.ascent()) / 2
        canvas.drawText(EMOJIS[v.badge % EMOJIS.size], cx, baseline, text)
        return out
    }
}
