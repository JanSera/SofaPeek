package com.example.keepaneyetv.overlay

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.content.ContextCompat
import com.example.keepaneyetv.R

/**
 * Event border (UI_SPEC 4.2). This view is as large as the card plus a transparent margin of
 * kae_event_ring_max on every side. The card sits in that margin; the ring is drawn in the margin.
 * Draws nothing while inactive.
 */
class PulseBorderView(context: Context) : View(context) {
    private val border = resources.getDimension(R.dimen.kae_event_border)
    private val ring = resources.getDimension(R.dimen.kae_event_ring)
    // Whole pixels: OverlayWindow reserves exactly this margin around the card.
    private val ringMax = resources.getDimensionPixelSize(R.dimen.kae_event_ring_max).toFloat()
    private val radius = resources.getDimension(R.dimen.kae_overlay_radius)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = ContextCompat.getColor(context, R.color.kae_event)
    }
    private val rect = RectF()
    private var active = false
    private var progress = 0f
    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = PULSE_MS
        interpolator = DecelerateInterpolator()
        repeatCount = ValueAnimator.INFINITE
        addUpdateListener {
            progress = it.animatedValue as Float
            invalidate()
        }
    }

    init {
        // The view only draws; the card behind it keeps the focus and the clicks.
        isClickable = false
        isFocusable = false
    }

    // Takes no size of its own: the host sizes it to the card plus the ring margin.
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(resolveSize(0, widthMeasureSpec), resolveSize(0, heightMeasureSpec))
    }

    fun setActive(on: Boolean) {
        if (on == active) return
        active = on
        sync()
        invalidate()
    }

    private fun sync() {
        val run = active && isAttachedToWindow
        if (run && !animator.isStarted) animator.start()
        if (!run && animator.isStarted) animator.cancel()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        sync()
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        if (!active) return
        paint.style = Paint.Style.STROKE
        // Pulse ring: grows from the card edge to ringMax and fades.
        val spread = ringMax * progress
        if (spread > 0f) {
            paint.alpha = (PULSE_ALPHA * (1f - progress) * 255f).toInt()
            drawEdge(canvas, spread, spread / 2f)
        }
        // Static soft ring.
        paint.alpha = (RING_ALPHA * 255f).toInt()
        drawEdge(canvas, ring, ring / 2f)
        // Border: inside the card edge.
        paint.alpha = 255
        drawEdge(canvas, border, -border / 2f)
    }

    // Strokes the card outline moved out by [offset]; offset 0 is the card edge.
    private fun drawEdge(canvas: Canvas, width: Float, offset: Float) {
        paint.strokeWidth = width
        rect.set(ringMax, ringMax, this.width - ringMax, this.height - ringMax)
        rect.inset(-offset, -offset)
        val r = (radius + offset).coerceAtLeast(0f)
        canvas.drawRoundRect(rect, r, r, paint)
    }

    private companion object {
        const val PULSE_MS = 1500L
        const val RING_ALPHA = 0.22f
        const val PULSE_ALPHA = 0.55f
    }
}
