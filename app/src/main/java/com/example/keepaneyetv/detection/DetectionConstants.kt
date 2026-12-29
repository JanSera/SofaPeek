package com.example.keepaneyetv.detection

data class SoundParams(
    val thresholdDbfs: Float,
    val minDurationMs: Long,
    val gapToleranceMs: Long,
    val retriggerMs: Long,
)

data class MotionParams(
    val pixelDelta: Int,
    val areaRatio: Float,
    val consecutiveFrames: Int,
    val lightingRatio: Float,
    val settleMs: Long,
)

object DetectionConstants {
    const val PULSE_HOLD_MS = 3000L
    const val AUDIO_ON_EVENT_HOLD_MS = 10000L
    const val DOT_EXPAND_HOLD_MS = 10000L

    const val SOUND_FLOOR_DBFS = -96f

    val SOUND_LOW = SoundParams(thresholdDbfs = -50f, minDurationMs = 1500, gapToleranceMs = 300, retriggerMs = 1000)
    val SOUND_MEDIUM = SoundParams(thresholdDbfs = -60f, minDurationMs = 1000, gapToleranceMs = 300, retriggerMs = 1000)
    val SOUND_HIGH = SoundParams(thresholdDbfs = -68f, minDurationMs = 700, gapToleranceMs = 300, retriggerMs = 1000)

    const val MOTION_SAMPLE_INTERVAL_MS = 250L
    const val MOTION_FRAME_WIDTH = 64
    const val MOTION_FRAME_HEIGHT = 36

    val MOTION_LOW = MotionParams(pixelDelta = 35, areaRatio = 0.04f, consecutiveFrames = 3, lightingRatio = 0.5f, settleMs = 2000)
    val MOTION_MEDIUM = MotionParams(pixelDelta = 25, areaRatio = 0.02f, consecutiveFrames = 2, lightingRatio = 0.5f, settleMs = 2000)
    val MOTION_HIGH = MotionParams(pixelDelta = 18, areaRatio = 0.01f, consecutiveFrames = 2, lightingRatio = 0.5f, settleMs = 2000)
}
