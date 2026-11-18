package com.example.keepaneyetv.overlay

import kotlin.math.roundToInt

enum class OverlayCorner { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

enum class OverlaySize { S, M, L }

data class PxRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

object OverlayLayout {
    /**
     * Video area of the overlay. The window's footer grows away from the corner (board M4-a),
     * so callers use the rect size plus the corner margins, not the rect top for bottom corners.
     */
    fun videoRect(
        screenW: Int,
        screenH: Int,
        density: Float,
        corner: OverlayCorner,
        size: OverlaySize,
    ): PxRect {
        val fraction = when (size) {
            OverlaySize.S -> OverlayConstants.SIZE_FRACTION_S
            OverlaySize.M -> OverlayConstants.SIZE_FRACTION_M
            OverlaySize.L -> OverlayConstants.SIZE_FRACTION_L
        }
        val w = (screenW * fraction).roundToInt()
        val h = (w * 9 / 16f).roundToInt()
        return place(screenW, screenH, density, corner, w, h)
    }

    fun dotRect(screenW: Int, screenH: Int, density: Float, corner: OverlayCorner): PxRect {
        val s = (OverlayConstants.DOT_SIZE_DP * density).roundToInt()
        return place(screenW, screenH, density, corner, s, s)
    }

    private fun place(
        screenW: Int,
        screenH: Int,
        density: Float,
        corner: OverlayCorner,
        w: Int,
        h: Int,
    ): PxRect {
        val mx = (OverlayConstants.MARGIN_X_DP * density).roundToInt()
        val my = (OverlayConstants.MARGIN_Y_DP * density).roundToInt()
        val left = when (corner) {
            OverlayCorner.TOP_LEFT, OverlayCorner.BOTTOM_LEFT -> mx
            else -> screenW - mx - w
        }
        val top = when (corner) {
            OverlayCorner.TOP_LEFT, OverlayCorner.TOP_RIGHT -> my
            else -> screenH - my - h
        }
        return PxRect(left, top, left + w, top + h)
    }
}
