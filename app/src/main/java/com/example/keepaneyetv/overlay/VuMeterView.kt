package com.example.keepaneyetv.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import androidx.core.content.ContextCompat
import com.example.keepaneyetv.R
import kotlin.math.ceil

/** Placeholder: 10 inactive bars. The level API arrives in M5. */
class VuMeterView(context: Context) : View(context) {
    private val barWidth = resources.getDimension(R.dimen.kae_vu_bar_width)
    private val gap = resources.getDimension(R.dimen.kae_vu_bar_gap)
    private val maxHeight = resources.getDimension(R.dimen.kae_vu_bar_max_height)
    private val minHeight = resources.getDimension(R.dimen.kae_vu_bar_min_height)
    private val radius = resources.getDimension(R.dimen.kae_vu_bar_radius)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.kae_vu_inactive)
    }
    private val bar = RectF()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = BARS * barWidth + (BARS - 1) * gap
        setMeasuredDimension(ceil(w).toInt(), ceil(maxHeight).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val top = (height - minHeight) / 2f
        for (i in 0 until BARS) {
            val left = i * (barWidth + gap)
            bar.set(left, top, left + barWidth, top + minHeight)
            canvas.drawRoundRect(bar, radius, radius, paint)
        }
    }

    private companion object {
        const val BARS = 10
    }
}
