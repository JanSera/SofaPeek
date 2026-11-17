package com.example.keepaneyetv.player

/**
 * Detects a video stream that stops delivering frames without an error.
 * Thread-safe: [onFrame] is called from the playback thread, the rest from the main thread.
 */
class StallWatchdog(
    private val clock: () -> Long,
    private val timeoutMs: Long = PlayerConstants.STALL_TIMEOUT_MS,
) {
    @Volatile
    private var lastFrameMs: Long = clock()

    fun onFrame() {
        lastFrameMs = clock()
    }

    fun reset() {
        lastFrameMs = clock()
    }

    fun isStalled(): Boolean = clock() - lastFrameMs >= timeoutMs
}
