package com.example.keepaneyetv.detection

/** Pure Kotlin. Call [onLevel] about every 50 ms; the clock is the [onLevel] argument. */
class SoundDetector(private val params: SoundParams) {
    private var soundStartMs = NONE
    private var lastAboveMs = NONE
    private var lastTriggerMs = NONE

    /** Returns true when a trigger fires at [nowMs]. */
    fun onLevel(dbfs: Float, nowMs: Long): Boolean {
        if (soundStartMs != NONE && nowMs - lastAboveMs > params.gapToleranceMs) reset()
        if (dbfs <= params.thresholdDbfs) return false
        if (soundStartMs == NONE) soundStartMs = nowMs
        lastAboveMs = nowMs
        if (nowMs - soundStartMs < params.minDurationMs) return false
        if (lastTriggerMs != NONE && nowMs - lastTriggerMs < params.retriggerMs) return false
        lastTriggerMs = nowMs
        return true
    }

    private fun reset() {
        soundStartMs = NONE
        lastAboveMs = NONE
        lastTriggerMs = NONE
    }

    private companion object {
        const val NONE = Long.MIN_VALUE
    }
}
