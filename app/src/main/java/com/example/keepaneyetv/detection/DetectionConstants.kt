package com.example.keepaneyetv.detection

data class SoundParams(
    val thresholdDbfs: Float,
    val minDurationMs: Long,
    val gapToleranceMs: Long,
    val retriggerMs: Long,
)

object DetectionConstants {
    const val PULSE_HOLD_MS = 3000L
    const val AUDIO_ON_EVENT_HOLD_MS = 10000L
    const val DOT_EXPAND_HOLD_MS = 10000L

    const val SOUND_FLOOR_DBFS = -96f

    val SOUND_LOW = SoundParams(thresholdDbfs = -24f, minDurationMs = 1500, gapToleranceMs = 300, retriggerMs = 1000)
    val SOUND_MEDIUM = SoundParams(thresholdDbfs = -30f, minDurationMs = 1000, gapToleranceMs = 300, retriggerMs = 1000)
    val SOUND_HIGH = SoundParams(thresholdDbfs = -36f, minDurationMs = 700, gapToleranceMs = 300, retriggerMs = 1000)
}
