package com.example.keepaneyetv.player

/** Backoff for reconnect attempts. No retry limit. Not thread-safe: use from the main thread. */
class ReconnectPolicy(private val clock: () -> Long) {
    /** 1-based number of the attempt the last [nextDelayMs] scheduled; 0 before the first failure. */
    var attempt: Int = 0
        private set

    private var playingSinceMs: Long? = null

    fun onPlaying() {
        playingSinceMs = clock()
    }

    fun nextDelayMs(): Long {
        val since = playingSinceMs
        if (since != null && clock() - since >= STABLE_RESET_MS) attempt = 0
        playingSinceMs = null
        val delay = DELAYS_MS[minOf(attempt, DELAYS_MS.lastIndex)]
        attempt++
        return delay
    }

    companion object {
        const val STABLE_RESET_MS = 10_000L
        private val DELAYS_MS = longArrayOf(1000, 2000, 4000, 8000, 16000, 30000)
    }
}
