package com.example.keepaneyetv.overlay

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.core.content.ContextCompat
import com.example.keepaneyetv.R
import com.example.keepaneyetv.player.ConnectionState
import kotlin.math.roundToInt

/** Dot mode circle with the eye icon (UI_SPEC 4.3). The eye color follows the connection state. */
class DotView(context: Context) : FrameLayout(context) {
    private val eye = ImageView(context).apply { setImageResource(R.drawable.ic_eye) }

    init {
        // Design 1 px border = 0.75 dp; at least one device pixel.
        val stroke = (resources.displayMetrics.density * 0.75f).roundToInt().coerceAtLeast(1)
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(ContextCompat.getColor(context, R.color.kae_overlay_card))
            setStroke(stroke, ContextCompat.getColor(context, R.color.kae_stroke_strong))
        }
        outlineProvider = ViewOutlineProvider.BACKGROUND
        clipToOutline = true
        val icon = resources.getDimensionPixelSize(R.dimen.kae_dot_icon_size)
        addView(eye, LayoutParams(icon, icon, Gravity.CENTER))
        render(ConnectionState.Connecting)
    }

    fun render(state: ConnectionState) {
        val color = when (state) {
            ConnectionState.Connecting -> R.color.kae_text_muted
            ConnectionState.Playing -> R.color.kae_accent
            is ConnectionState.Offline -> R.color.kae_offline
        }
        eye.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(context, color))
    }
}
