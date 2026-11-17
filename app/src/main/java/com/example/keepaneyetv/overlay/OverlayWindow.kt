package com.example.keepaneyetv.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.TextureView
import android.view.WindowManager

class OverlayWindow(private val context: Context) {
    val textureView = TextureView(context)
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private var added = false

    fun show() {
        if (added) return
        val metrics = context.resources.displayMetrics
        val width = (metrics.widthPixels * WIDTH_FRACTION).toInt()
        val params = WindowManager.LayoutParams(
            width,
            width * 9 / 16,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = (MARGIN_X_DP * metrics.density).toInt()
            y = (MARGIN_Y_DP * metrics.density).toInt()
        }
        windowManager.addView(textureView, params)
        added = true
    }

    fun hide() {
        if (!added) return
        windowManager.removeView(textureView)
        added = false
    }

    private companion object {
        const val WIDTH_FRACTION = 0.30f
        const val MARGIN_X_DP = 48
        const val MARGIN_Y_DP = 27
    }
}
