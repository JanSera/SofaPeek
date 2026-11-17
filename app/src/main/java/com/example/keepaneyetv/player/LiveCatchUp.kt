package com.example.keepaneyetv.player

/** Picks the playback speed from the lag behind live. Plain Kotlin, no state. */
class LiveCatchUp(
    private val targetLagMs: Long,
    private val resumeLagMs: Long,
    private val catchUpSpeed: Float,
) {
    /** Catching up (currentSpeed > 1) continues until the lag is at or under the target. */
    fun speedFor(lagMs: Long, currentSpeed: Float): Float {
        val limit = if (currentSpeed > 1f) targetLagMs else resumeLagMs
        return if (lagMs > limit) catchUpSpeed else 1f
    }
}
