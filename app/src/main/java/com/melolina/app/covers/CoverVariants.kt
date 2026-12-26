package com.melolina.app.covers

/**
 * Decides which song tiles need a variation of their cover: every song whose cover is used more
 * than once gets its own zoomed crop plus emoji badge (see [CoverBadge] for the drawing). Covers
 * used by a single song stay plain. Pure logic, no Android dependencies.
 */
object CoverVariants {

    /** [crop] counts songs per cover (1, 2, ...), [badge] counts all songs with a shared cover. */
    data class Variant(val crop: Int, val badge: Int)

    /**
     * Variant per track uri for every track whose cover is used more than once, the first one
     * included. Badges are numbered across the whole playlist, so no badge repeats (even for
     * different albums); the crop is numbered per cover.
     *
     * @param tracks pairs of (track uri, cover image uri or null)
     */
    fun compute(tracks: List<Pair<String, String?>>): Map<String, Variant> {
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
}
