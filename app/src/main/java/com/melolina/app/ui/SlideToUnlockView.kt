package com.melolina.app.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import com.melolina.app.R
import kotlin.math.hypot

/**
 * A slide-to-unlock control. Unlike a SeekBar it can only be operated by grabbing the thumb and
 * dragging it all the way to the right; tapping somewhere on the track does nothing.
 */
class SlideToUnlockView(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    companion object {
        private const val UNLOCK_FRACTION = 0.95f
    }

    /** Called once the thumb was released at the right end. */
    var onUnlock: (() -> Unit)? = null

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    private val trackHeight = dp(64f)
    private val margin = dp(24f)
    private val thumbInset = dp(6f)

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.slider_track) }
    private val trackStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.slider_track_stroke)
        style = Paint.Style.STROKE
        strokeWidth = dp(1.5f)
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.slider_fill) }
    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.slider_thumb) }
    private val chevronPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.slider_chevron)
        style = Paint.Style.STROKE
        strokeWidth = dp(3f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val track = RectF()
    private val chevron = Path()

    /** 0 = thumb at the left end, 1 = at the right end. */
    private var fraction = 0f
    private var dragging = false
    private var grabOffset = 0f
    private var animator: ValueAnimator? = null

    private val thumbRadius get() = (trackHeight - 2 * thumbInset) / 2
    private val minCenter get() = margin + trackHeight / 2
    private val maxCenter get() = width - margin - trackHeight / 2
    private val thumbCenterX get() = minCenter + fraction * (maxCenter - minCenter)

    /** Moves the thumb back to the left end. */
    fun reset() {
        animator?.cancel()
        dragging = false
        fraction = 0f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val cy = height / 2f
        track.set(margin, cy - trackHeight / 2, width - margin, cy + trackHeight / 2)
        val r = trackHeight / 2
        canvas.drawRoundRect(track, r, r, trackPaint)
        canvas.drawRoundRect(track, r, r, trackStroke)

        val cx = thumbCenterX
        if (fraction > 0f) {
            track.set(margin, cy - trackHeight / 2, cx + thumbRadius + thumbInset, cy + trackHeight / 2)
            canvas.drawRoundRect(track, r, r, fillPaint)
        }
        canvas.drawCircle(cx, cy, thumbRadius, thumbPaint)

        // Chevron ">" inside the thumb
        val s = thumbRadius * 0.32f
        chevron.reset()
        chevron.moveTo(cx - s * 0.6f, cy - s)
        chevron.lineTo(cx + s * 0.6f, cy)
        chevron.lineTo(cx - s * 0.6f, cy + s)
        canvas.drawPath(chevron, chevronPaint)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (fraction >= 1f) return false
                animator?.cancel()
                val onThumb = hypot(e.x - thumbCenterX, e.y - height / 2f) <= thumbRadius * 1.4f
                if (!onThumb) return false // taps elsewhere on the track are ignored
                dragging = true
                grabOffset = e.x - thumbCenterX
                parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }
            MotionEvent.ACTION_MOVE -> if (dragging) {
                fraction = ((e.x - grabOffset - minCenter) / (maxCenter - minCenter)).coerceIn(0f, 1f)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (dragging) {
                dragging = false
                if (e.actionMasked == MotionEvent.ACTION_UP && fraction >= UNLOCK_FRACTION) {
                    fraction = 1f
                    invalidate()
                    onUnlock?.invoke()
                } else {
                    snapBack()
                }
                return true
            }
        }
        return super.onTouchEvent(e)
    }

    private fun snapBack() {
        animator = ValueAnimator.ofFloat(fraction, 0f).apply {
            duration = 150
            addUpdateListener { fraction = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }
}
