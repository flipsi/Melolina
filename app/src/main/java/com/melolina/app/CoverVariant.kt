package com.melolina.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect

/**
 * Makes tiles of songs that share an album cover tell apart: every song whose cover is used more
 * than once (variant 1, 2, ...) gets a different zoomed crop of the cover plus an emoji badge in
 * the bottom right corner. Covers used by a single song stay plain.
 */
object CoverVariant {
    private val EMOJIS = listOf(
        "⭐", "🚀", "🐶", "🌈", "🎈", "🍕", "🦖", "⚽", "🐱", "🍎", "🚗", "🌞", "🌙", "🐸", "🦄", "🍦",
        "🎸", "🐘", "🦁", "🐢", "🐠", "🦋", "🐝", "🍓", "🍌", "🍩", "🎂", "🚂", "✈️", "🚒", "⛵", "🏰",
        "🎨", "🥁", "🎺", "🌻", "🌲", "🍄", "🐞", "🐙", "🦊", "🐼", "🐧", "🐵", "🐷", "🐮", "🐴", "🐰",
        "🍉", "🍇", "🍪", "🧸", "🎁", "🔔", "💎", "🔥", "❄️", "⚡", "🌵", "🎃", "👑", "🪁", "🛸", "🤖"
    )
    // Used when a playlist has more shared-cover songs than emojis: same emoji, different disc.
    private val DISCS = listOf(0xFF000000.toInt(), 0xFF1B5E20.toInt(), 0xFF0D47A1.toInt(),
        0xFF880E4F.toInt(), 0xFFE65100.toInt(), 0xFF4A148C.toInt())

    /** [crop] counts songs per cover (1, 2, ...), [badge] counts all songs with a shared cover. */
    data class Variant(val crop: Int, val badge: Int)

    /**
     * Variant per track uri for every track whose cover is used more than once, the first one
     * included. Badges are numbered across the whole playlist, so no badge repeats (even for
     * different albums); the crop is numbered per cover.
     */
    fun variants(tracks: List<Pair<String, String?>>): Map<String, Variant> {
        val total = tracks.mapNotNull { it.second }.groupingBy { it }.eachCount()
        val seen = HashMap<String, Int>()
        val result = HashMap<String, Variant>()
        var badge = 0
        for ((uri, image) in tracks) {
            if (image == null || (total[image] ?: 0) < 2) continue
            val n = (seen[image] ?: 0) + 1
            seen[image] = n
            result[uri] = Variant(n, badge++)
        }
        return result
    }

    fun apply(src: Bitmap, v: Variant?): Bitmap {
        if (v == null) return src
        val size = minOf(src.width, src.height)
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // Zoom 1.7x into one of the four quadrants (cycling), so crops differ per variant.
        val crop = (size / 1.7f).toInt()
        val q = (v.crop - 1) % 4
        val left = if (q % 2 == 0) 0 else src.width - crop
        val top = if (q < 2) 0 else src.height - crop
        canvas.drawBitmap(src, Rect(left, top, left + crop, top + crop), Rect(0, 0, size, size),
            Paint(Paint.FILTER_BITMAP_FLAG))

        // Emoji badge on a dark disc.
        val radius = size * 0.17f
        val cx = size - radius - size * 0.05f
        val cy = size - radius - size * 0.05f
        canvas.drawCircle(cx, cy, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (DISCS[(v.badge / EMOJIS.size) % DISCS.size] and 0xFFFFFF) or (0xD0 shl 24) })
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = radius * 1.2f
            textAlign = Paint.Align.CENTER
        }
        val baseline = cy - (text.descent() + text.ascent()) / 2
        canvas.drawText(EMOJIS[v.badge % EMOJIS.size], cx, baseline, text)
        return out
    }
}
