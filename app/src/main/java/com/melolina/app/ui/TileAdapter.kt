package com.melolina.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.melolina.app.R
import com.melolina.app.covers.CoverBadge
import com.melolina.app.covers.CoverVariants
import com.spotify.android.appremote.api.ImagesApi
import com.spotify.protocol.types.ListItem

/** Song tiles (cover, title, artist) of the grid on the main screen. */
class TileAdapter(private val context: Context, private val host: Host) : BaseAdapter() {

    /** What the tiles need to know about the player; asked afresh for every tile that is drawn. */
    interface Host {
        val currentUri: String?
        val nextUri: String?
        val images: ImagesApi?
    }

    private val _tracks = mutableListOf<ListItem>()
    val tracks: List<ListItem> get() = _tracks

    private val covers = HashMap<String, Bitmap>()
    private var variants = emptyMap<String, CoverVariants.Variant>()
    // Lazy: the adapter may be created before the activity is attached to its context.
    private val badge by lazy { CoverBadge(context.resources.getIntArray(R.array.badge_discs)) }

    /** Replaces the songs of the grid. */
    fun setTracks(items: List<ListItem>) {
        _tracks.clear()
        _tracks.addAll(items)
        variants = CoverVariants.compute(_tracks.map { it.uri to it.imageUri?.raw })
        covers.clear()
        notifyDataSetChanged()
    }

    override fun getCount() = _tracks.size
    override fun getItem(position: Int) = _tracks[position]
    override fun getItemId(position: Int) = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val tile = convertView as? LinearLayout ?: createTile()
        val item = _tracks[position]
        bindText(tile, item)
        bindHighlight(tile, item)
        bindCover(tile.getChildAt(0) as ImageView, item)
        return tile
    }

    private fun createTile() = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        addView(SquareImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(context.color(R.color.tile_placeholder))
            // Rounded cover corners
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(Dimens.TILE_COVER_RADIUS).toFloat())
                }
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        })
        addView(TextView(context).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(0, dp(6), 0, 0)
        })
        addView(TextView(context).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(context.color(R.color.muted))
        })
    }

    /** The playing song's title is green and bold. */
    private fun bindText(tile: LinearLayout, item: ListItem) {
        val title = tile.getChildAt(1) as TextView
        val subtitle = tile.getChildAt(2) as TextView
        val current = host.currentUri == item.uri
        title.text = item.title
        title.setTextColor(context.color(if (current) R.color.green else R.color.text_primary))
        title.setTypeface(null, if (current) Typeface.BOLD else Typeface.NORMAL)
        subtitle.text = item.subtitle
    }

    /** The song held as next gets a yellow border. */
    private fun bindHighlight(tile: LinearLayout, item: ListItem) {
        tile.setPadding(dp(6), dp(6), dp(6), dp(6))
        tile.background = if (item.uri == host.nextUri) GradientDrawable().apply {
            setStroke(dp(3), context.color(R.color.next_highlight))
            cornerRadius = dp(Dimens.TILE_HIGHLIGHT_RADIUS).toFloat()
        } else null
    }

    private fun bindCover(cover: ImageView, item: ListItem) {
        cover.tag = item.uri
        val cached = covers[item.uri]
        if (cached != null) {
            cover.setImageBitmap(cached)
            return
        }
        cover.setImageBitmap(null)
        val uri = item.imageUri ?: return
        host.images?.getImage(uri)?.setResultCallback { bmp ->
            val shown = badge.apply(bmp, variants[item.uri])
            covers[item.uri] = shown
            if (cover.tag == item.uri) cover.setImageBitmap(shown)
        }
    }

    private fun dp(v: Int) = context.dp(v)
}
