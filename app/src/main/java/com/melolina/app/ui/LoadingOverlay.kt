package com.melolina.app.ui

import android.app.Activity
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import com.melolina.app.R

/** The app icon on the dark background, covering the activity until its content has loaded. */
class LoadingOverlay(private val activity: Activity) {
    private var overlay: View? = null

    fun show() {
        val view = FrameLayout(activity).apply {
            setBackgroundColor(activity.color(R.color.screen_background))
            isClickable = true // swallow touches while loading
            addView(ImageView(context).apply { setImageResource(R.mipmap.ic_launcher) },
                FrameLayout.LayoutParams(activity.dp(112), activity.dp(112), Gravity.CENTER))
        }
        activity.findViewById<ViewGroup>(android.R.id.content).addView(
            view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        overlay = view
    }

    fun hide() {
        val view = overlay ?: return
        overlay = null
        view.animate().alpha(0f).setDuration(250).withEndAction {
            (view.parent as? ViewGroup)?.removeView(view)
        }.start()
    }
}
