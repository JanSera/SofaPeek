package com.example.keepaneyetv.player

/**
 * Detects a video stream that stops delivering frames without an error.
 * Until the first frame after [reset] the longer [firstFrameGraceMs] applies.
 * Thread-safe: [onFrame] is called from the playback thread, the rest from the main thread.
 */
class StallWatchdog(
    private val clock: () -> Long,
    private val timeoutMs: Long = PlayerConstants.STALL_TIMEOUT_MS,
    private val firstFrameGraceMs: Long = PlayerConstants.FIRST_FRAME_GRACE_MS,
) {
    @Volatile
    private var lastFrameMs: Long = clock()

    @Volatile
    private var frameSeen = false

    fun onFrame() {
        lastFrameMs = clock()
        frameSeen = true
    }

    fun reset() {
        frameSeen = false
        lastFrameMs = clock()
    }

    fun isStalled(): Boolean {
        val limit = if (frameSeen) timeoutMs else firstFrameGraceMs
        return clock() - lastFrameMs >= limit
    }
}
