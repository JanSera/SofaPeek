package com.example.keepaneyetv.overlay

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.example.keepaneyetv.R

/** Event pill at the top-right of the video (UI_SPEC 4.2). Hidden until [show] gets a source. */
class EventBadgeView(context: Context) : LinearLayout(context) {
    private val pillShape = GradientDrawable().apply {
        setColor(ContextCompat.getColor(context, R.color.kae_event))
    }
    private val icon = ImageView(context)
    private val label = TextView(context)

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val padH = resources.getDimensionPixelSize(R.dimen.kae_pill_padding_horizontal)
        val padV = resources.getDimensionPixelSize(R.dimen.kae_pill_padding_vertical)
        setPadding(padH, padV, padH, padV)
        background = pillShape
        val iconSize = resources.getDimensionPixelSize(R.dimen.kae_event_badge_icon_size)
        icon.setImageResource(R.drawable.ic_speaker_waves)
        icon.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.kae_on_event))
        addView(icon, LayoutParams(iconSize, iconSize).apply {
            marginEnd = resources.getDimensionPixelSize(R.dimen.kae_event_badge_gap)
        })
        label.apply {
            typeface = ResourcesCompat.getFont(context, R.font.inter_semibold)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.kae_event_badge_text_size))
            setTextColor(ContextCompat.getColor(context, R.color.kae_on_event))
            includeFontPadding = false
            maxLines = 1
        }
        addView(label, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        visibility = View.GONE
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        pillShape.cornerRadius = h / 2f
    }

    /** null hides the badge. */
    fun show(source: TriggerSource?) {
        if (source == null) {
            visibility = View.GONE
            return
        }
        when (source) {
            TriggerSource.SOUND -> {
                label.setText(R.string.overlay_event_sound)
                icon.visibility = View.VISIBLE
            }
            // No motion icon yet (M6 adds it).
            TriggerSource.MOTION -> {
                label.setText(R.string.overlay_event_motion)
                icon.visibility = View.GONE
            }
        }
        visibility = View.VISIBLE
    }
}
