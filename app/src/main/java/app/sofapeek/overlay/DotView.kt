package app.sofapeek.overlay

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.core.content.ContextCompat
import app.sofapeek.R
import app.sofapeek.player.ConnectionState

/** Dot mode circle with the eye icon. The eye color follows the connection state. */
class DotView(context: Context) : FrameLayout(context) {
    private val eye = ImageView(context).apply { setImageResource(R.drawable.ic_eye) }

    init {
        val stroke = resources.getDimensionPixelSize(R.dimen.peek_overlay_stroke)
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(ContextCompat.getColor(context, R.color.peek_overlay_card))
            setStroke(stroke, ContextCompat.getColor(context, R.color.peek_stroke_strong))
        }
        outlineProvider = ViewOutlineProvider.BACKGROUND
        clipToOutline = true
        val icon = resources.getDimensionPixelSize(R.dimen.peek_dot_icon_size)
        addView(eye, LayoutParams(icon, icon, Gravity.CENTER))
        render(ConnectionState.Connecting)
    }

    fun render(state: ConnectionState) {
        val color = when (state) {
            ConnectionState.Connecting -> R.color.peek_text_muted
            ConnectionState.Playing -> R.color.peek_accent
            is ConnectionState.Offline -> R.color.peek_offline
        }
        eye.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(context, color))
    }
}
