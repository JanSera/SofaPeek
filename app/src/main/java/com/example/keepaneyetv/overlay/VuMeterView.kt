package com.example.keepaneyetv.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import androidx.core.content.ContextCompat
import com.example.keepaneyetv.R
import kotlin.math.ceil
import kotlin.math.roundToInt

/** VU meter: 10 bars, bottom-aligned, lit from the left by the sound level (UI_SPEC 4.1, 4.2). */
class VuMeterView(context: Context) : View(context) {
    private val barWidth = resources.getDimension(R.dimen.kae_vu_bar_width)
    private val gap = resources.getDimension(R.dimen.kae_vu_bar_gap)
    private val maxHeight = resources.getDimension(R.dimen.kae_vu_bar_max_height)
    private val minHeight = resources.getDimension(R.dimen.kae_vu_bar_min_height)
    private val radius = resources.getDimension(R.dimen.kae_vu_bar_radius)
    private val accent = ContextCompat.getColor(context, R.color.kae_accent)
    private val eventColor = ContextCompat.getColor(context, R.color.kae_event)
    private val inactive = ContextCompat.getColor(context, R.color.kae_vu_inactive)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bar = RectF()
    private var lit = 0
    private var event = false

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = BARS * barWidth + (BARS - 1) * gap
        setMeasuredDimension(ceil(w).toInt(), ceil(maxHeight).toInt())
    }

    /** Called about 15 times per second. Redraws only when the number of lit bars changes. */
    fun setLevel(dbfs: Float) {
        val count = barsFor(dbfs)
        if (count == lit) return
        lit = count
        invalidate()
    }

    fun setEvent(on: Boolean) {
        if (on == event) return
        event = on
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val bottom = height - (height - maxHeight) / 2f
        val litColor = if (event) eventColor else accent
        for (i in 0 until BARS) {
            val isLit = i < lit
            // Lit bars grow from the min to the max height along the meter; unlit bars stay at the min height.
            val h = if (isLit) minHeight + (maxHeight - minHeight) * i / (BARS - 1) else minHeight
            val left = i * (barWidth + gap)
            bar.set(left, bottom - h, left + barWidth, bottom)
            paint.color = if (isLit) litColor else inactive
            canvas.drawRoundRect(bar, radius, radius, paint)
        }
    }

    companion object {
        const val BARS = 10
        const val VU_MIN_DBFS = -75f
        const val VU_MAX_DBFS = -15f

        /** Linear map: [VU_MIN_DBFS] or lower gives 0 bars, [VU_MAX_DBFS] or higher gives [BARS]. */
        fun barsFor(dbfs: Float): Int {
            if (dbfs.isNaN()) return 0
            val fraction = (dbfs - VU_MIN_DBFS) / (VU_MAX_DBFS - VU_MIN_DBFS)
            return (fraction.coerceIn(0f, 1f) * BARS).roundToInt()
        }
    }
}
