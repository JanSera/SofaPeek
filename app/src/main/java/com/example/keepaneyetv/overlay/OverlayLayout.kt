package com.example.keepaneyetv.overlay

import kotlin.math.abs
import kotlin.math.roundToInt

enum class OverlayCorner { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

enum class OverlaySize { S, M, L }

data class PxRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

object OverlayLayout {
    private const val ASPECT_TOLERANCE = 0.01f

    /**
     * Video area of the overlay. The window's footer grows away from the corner,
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

    /**
     * Area of the picture inside a [frameW] x [frameH] frame: its own aspect ratio, centered. The whole frame
     * when the video size is unknown or the ratios differ by under 1% (rounding, not worth a 1 px bar).
     */
    fun fitVideo(frameW: Int, frameH: Int, videoW: Int, videoH: Int, pixelWidthHeightRatio: Float): PxRect {
        var w = frameW
        var h = frameH
        if (videoW > 0 && videoH > 0 && pixelWidthHeightRatio > 0f) {
            val video = videoW * pixelWidthHeightRatio / videoH
            val frame = frameW.toFloat() / frameH
            if (abs(video / frame - 1f) >= ASPECT_TOLERANCE) {
                if (video > frame) h = (frameW / video).roundToInt() else w = (frameH * video).roundToInt()
            }
        }
        val left = (frameW - w) / 2
        val top = (frameH - h) / 2
        return PxRect(left, top, left + w, top + h)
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
