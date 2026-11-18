package com.example.keepaneyetv.detection

import android.graphics.Bitmap
import android.view.TextureView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Samples the video every [DetectionConstants.MOTION_SAMPLE_INTERVAL_MS] and feeds a [MotionDetector].
 * [sample] is called on the main thread (the detection tick). Buffers are reused. A sample is skipped while the
 * previous one still runs. [onMotion] is called on the main thread. After [close] it is never called again.
 */
class FrameSampler(
    private val view: TextureView,
    private val scope: CoroutineScope,
    params: MotionParams,
    private val onMotion: (ratio: Float) -> Unit,
) {
    private val detector = MotionDetector(params)
    private val bitmap = Bitmap.createBitmap(
        DetectionConstants.MOTION_FRAME_WIDTH,
        DetectionConstants.MOTION_FRAME_HEIGHT,
        Bitmap.Config.ARGB_8888,
    )
    private val pixels = IntArray(DetectionConstants.MOTION_FRAME_WIDTH * DetectionConstants.MOTION_FRAME_HEIGHT)
    private val luma = ByteArray(pixels.size)
    private var busy = false
    private var closed = false
    private var lastSampleMs = Long.MIN_VALUE
    // Read by the worker before the next frame; MotionDetector itself is only touched on the worker.
    @Volatile
    private var resetPending = true

    /** Changed-pixel ratio of the last compared frame, for the debug text. Main thread only. */
    var lastChangedRatio = 0f
        private set

    /** Call on every switch to Playing and when sampling starts again: the next frame is a new reference. */
    fun reset() {
        resetPending = true
    }

    fun close() {
        closed = true
    }

    fun sample(nowMs: Long) {
        if (busy || closed) return
        if (lastSampleMs != Long.MIN_VALUE && nowMs - lastSampleMs < DetectionConstants.MOTION_SAMPLE_INTERVAL_MS) return
        if (!view.isAvailable) return
        lastSampleMs = nowMs
        try {
            view.getBitmap(bitmap)
        } catch (e: IllegalStateException) {
            // The hardware rendering context could not be acquired: skip this sample.
            return
        }
        busy = true
        scope.launch(Dispatchers.Default) {
            bitmap.getPixels(
                pixels, 0, DetectionConstants.MOTION_FRAME_WIDTH, 0, 0,
                DetectionConstants.MOTION_FRAME_WIDTH, DetectionConstants.MOTION_FRAME_HEIGHT,
            )
            Luma.fromArgb(pixels, luma)
            if (resetPending) {
                resetPending = false
                detector.reset()
            }
            val hit = detector.onFrame(luma, nowMs)
            val ratio = detector.lastChangedRatio
            withContext(Dispatchers.Main) {
                busy = false
                lastChangedRatio = ratio
                if (hit && !closed) onMotion(ratio)
            }
        }
    }
}
