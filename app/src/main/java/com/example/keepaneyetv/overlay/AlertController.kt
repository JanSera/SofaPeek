package com.example.keepaneyetv.overlay

import com.example.keepaneyetv.detection.DetectionConstants

enum class TriggerSource { SOUND, MOTION }

class AlertController {
    var pulsing: Boolean = false
        private set
    var audioOn: Boolean = false
        private set
    var expanded: Boolean = false
        private set

    /** Source that started the current event, or null before the first one. */
    var lastSource: TriggerSource? = null
        private set

    private var hasTrigger = false
    private var lastTriggerMs = 0L

    fun trigger(source: TriggerSource, nowMs: Long) {
        // The source that started the event holds until the pulse ends.
        val pulsingNow = hasTrigger && nowMs - lastTriggerMs < DetectionConstants.PULSE_HOLD_MS
        if (!pulsingNow) lastSource = source
        hasTrigger = true
        lastTriggerMs = nowMs
        update(nowMs)
    }

    /** Ends all holds at once. Returns true when any output changed. A later trigger works as usual. */
    fun clear(): Boolean {
        val changed = pulsing || audioOn || expanded
        hasTrigger = false
        lastSource = null
        pulsing = false
        audioOn = false
        expanded = false
        return changed
    }

    /** Returns true when any output changed. */
    fun tick(nowMs: Long): Boolean = update(nowMs)

    private fun update(nowMs: Long): Boolean {
        val elapsed = nowMs - lastTriggerMs
        val p = hasTrigger && elapsed < DetectionConstants.PULSE_HOLD_MS
        val a = hasTrigger && elapsed < DetectionConstants.AUDIO_ON_EVENT_HOLD_MS
        val e = hasTrigger && elapsed < DetectionConstants.DOT_EXPAND_HOLD_MS
        val changed = p != pulsing || a != audioOn || e != expanded
        pulsing = p
        audioOn = a
        expanded = e
        return changed
    }
}
