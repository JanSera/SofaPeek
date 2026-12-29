package com.example.keepaneyetv.detection

/** Pure Kotlin. Call [onFrame] about every 250 ms; the clock is the [onFrame] argument. */
class MotionDetector(
    private val params: MotionParams,
    frameSize: Int = DetectionConstants.MOTION_FRAME_WIDTH * DetectionConstants.MOTION_FRAME_HEIGHT,
) {
    private val previous = ByteArray(frameSize)
    private var hasReference = false
    private var settleUntilMs = 0L
    private var consecutive = 0

    /** Changed-pixel ratio of the last compared frame, for the debug text. */
    var lastChangedRatio = 0f
        private set

    /** Returns true when motion is detected at [nowMs]. [luma] is copied, not kept, and must have the frame size. */
    fun onFrame(luma: ByteArray, nowMs: Long): Boolean {
        if (!hasReference) {
            store(luma)
            hasReference = true
            settleUntilMs = nowMs + params.settleMs
            return false
        }
        if (nowMs < settleUntilMs) {
            store(luma)
            return false
        }
        var changed = 0
        for (i in previous.indices) {
            val d = (luma[i].toInt() and 0xFF) - (previous[i].toInt() and 0xFF)
            if (d > params.pixelDelta || -d > params.pixelDelta) changed++
        }
        store(luma)
        val ratio = changed.toFloat() / previous.size
        lastChangedRatio = ratio
        if (ratio > params.lightingRatio) {
            consecutive = 0
            settleUntilMs = nowMs + params.settleMs
            return false
        }
        if (ratio > params.areaRatio) consecutive++ else consecutive = 0
        return consecutive >= params.consecutiveFrames
    }

    /** Call on (re)connect. The next frame becomes the new reference. */
    fun reset() {
        hasReference = false
        consecutive = 0
        lastChangedRatio = 0f
    }

    private fun store(luma: ByteArray) {
        System.arraycopy(luma, 0, previous, 0, previous.size)
    }
}
