package com.example.keepaneyetv.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.example.keepaneyetv.R
import com.example.keepaneyetv.player.ConnectionState

/** Status pill: dot + camera name + state text. Created in code only. */
@SuppressLint("ViewConstructor")
class StatusBadgeView(context: Context, cameraName: String) : LinearLayout(context) {
    private val pillShape = GradientDrawable()
    private val dot = View(context)
    private val dotShape = GradientDrawable().apply { shape = GradientDrawable.OVAL }
    private val name = TextView(context)
    private val stateText = TextView(context)
    private var partsOn = true
    private var offline = false

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val padH = resources.getDimensionPixelSize(R.dimen.kae_pill_padding_horizontal)
        val padV = resources.getDimensionPixelSize(R.dimen.kae_pill_padding_vertical)
        setPadding(padH, padV, padH, padV)
        background = pillShape
        pillShape.setColor(ContextCompat.getColor(context, R.color.kae_overlay_pill))
        dot.background = dotShape
        val dotSize = resources.getDimensionPixelSize(R.dimen.kae_status_dot_size)
        addView(dot, LayoutParams(dotSize, dotSize))
        val gap = resources.getDimensionPixelSize(R.dimen.kae_pill_gap)
        name.apply {
            text = cameraName
            typeface = ResourcesCompat.getFont(context, R.font.inter_semibold)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.kae_overlay_name_text_size))
            setTextColor(ContextCompat.getColor(context, R.color.kae_text))
            includeFontPadding = false
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        addView(name, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { leftMargin = gap })
        stateText.apply {
            typeface = ResourcesCompat.getFont(context, R.font.inter)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.kae_overlay_caption_text_size))
            setTextColor(ContextCompat.getColor(context, R.color.kae_text_muted))
            includeFontPadding = false
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        addView(stateText, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { leftMargin = gap })
        render(ConnectionState.Connecting)
    }

    // The name gives way first: its max width is what is left after the dot and the state text.
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val avail = MeasureSpec.getSize(widthMeasureSpec)
        if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            if (name.maxWidth != Int.MAX_VALUE) name.maxWidth = Int.MAX_VALUE
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
            return
        }
        val unbounded = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        var used = paddingLeft + paddingRight
        if (dot.visibility != View.GONE) {
            used += dot.layoutParams.width + (dot.layoutParams as LayoutParams).let { it.leftMargin + it.rightMargin }
        }
        if (stateText.visibility != View.GONE) {
            stateText.measure(unbounded, unbounded)
            used += stateText.measuredWidth + (stateText.layoutParams as LayoutParams).let { it.leftMargin + it.rightMargin }
        }
        val nameMargin = (name.layoutParams as LayoutParams).let { it.leftMargin + it.rightMargin }
        // setMaxWidth calls requestLayout: only set it when it changes, or every measure schedules another pass.
        val nameMax = (avail - used - nameMargin).coerceAtLeast(0)
        if (name.maxWidth != nameMax) name.maxWidth = nameMax
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        pillShape.cornerRadius = h / 2f
    }

    /** Name off: dot + state. Status off: name only. Both off: the whole pill is hidden. */
    fun showParts(showName: Boolean, showStatus: Boolean) {
        name.visibility = if (showName) View.VISIBLE else View.GONE
        dot.visibility = if (showStatus) View.VISIBLE else View.GONE
        stateText.visibility = if (showStatus) View.VISIBLE else View.GONE
        // The name sits first in the pill when the dot is hidden: no leading gap then.
        (name.layoutParams as LayoutParams).leftMargin =
            if (showStatus) resources.getDimensionPixelSize(R.dimen.kae_pill_gap) else 0
        name.requestLayout()
        partsOn = showName || showStatus
        updateVisibility()
    }

    // The only place that sets the pill visibility: hidden while Offline and when both toggles are off.
    private fun updateVisibility() {
        visibility = if (partsOn && !offline) View.VISIBLE else View.GONE
    }

    fun render(state: ConnectionState) {
        offline = state is ConnectionState.Offline
        updateVisibility()
        val (color, label) = when (state) {
            ConnectionState.Connecting -> R.color.kae_text_muted to R.string.overlay_state_connecting
            ConnectionState.Playing -> R.color.kae_live to R.string.overlay_state_live
            is ConnectionState.Offline -> R.color.kae_offline to R.string.overlay_state_offline
        }
        dotShape.setColor(ContextCompat.getColor(context, color))
        stateText.setText(label)
    }
}
