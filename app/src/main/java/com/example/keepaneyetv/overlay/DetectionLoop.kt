package com.example.keepaneyetv.overlay

import com.example.keepaneyetv.detection.DetectionConstants
import com.example.keepaneyetv.detection.MotionParams
import com.example.keepaneyetv.detection.SoundDetector
import com.example.keepaneyetv.detection.SoundParams
import com.example.keepaneyetv.player.ConnectionState
import com.example.keepaneyetv.settings.AppSettings
import com.example.keepaneyetv.settings.AudioMode
import com.example.keepaneyetv.settings.Sensitivity
import java.util.Locale

/**
 * Turns sound levels and motion hits into the alert outputs: event visuals, audio and the dot. [tick] is called
 * about every 50 ms. Main thread only.
 */
class DetectionLoop(
    private val clock: () -> Long,
    private val output: Output,
    private val log: (String) -> Unit,
) {
    interface Output {
        /** The active event source, or null for no event. */
        fun setEvent(source: TriggerSource?)
        fun setAudioCaption(on: Boolean)
        fun setVolume(on: Boolean)
        fun expandDot()
        fun collapseDot()
    }

    private val alert = AlertController()
    private var soundDetector: SoundDetector? = null
    private var soundParams = DetectionConstants.SOUND_MEDIUM
    private var audioMode = AudioMode.ON_EVENT
    private var dot = false
    private var collapsed = false
    private var shrinkAtMs: Long? = null
    private var lastMotionLogMs: Long? = null
    private var seenPulsing = false
    private var seenAudio = false
    private var seenExpanded = false
    private var seenSource: TriggerSource? = null

    var playing = false
        private set
    var soundOn = true
        private set
    var motionOn = true
        private set
    var motionParams = DetectionConstants.MOTION_MEDIUM
        private set
    var audioIsOn = false
        private set
    val soundThresholdDbfs: Float get() = soundParams.thresholdDbfs

    /** Motion is sampled only while playing with motion detection on. */
    val motionActive: Boolean get() = playing && motionOn

    /** Takes the detection and audio settings. Returns true when the motion parameters changed. */
    fun configure(settings: AppSettings): Boolean {
        val newSoundParams = soundParamsFor(settings.soundSensitivity)
        if (newSoundParams != soundParams) soundDetector = null
        soundParams = newSoundParams
        val newMotionParams = motionParamsFor(settings.motionSensitivity)
        val motionChanged = newMotionParams != motionParams
        motionParams = newMotionParams
        soundOn = settings.soundDetection
        motionOn = settings.motionDetection
        audioMode = settings.audioMode
        return motionChanged
    }

    /** The alert ends when the camera goes offline. */
    fun onState(state: ConnectionState) {
        playing = state == ConnectionState.Playing
        if (state is ConnectionState.Offline && alert.clear()) {
            log("alert cleared reason=offline")
            applyAlert()
        }
    }

    fun tick(soundLevelDbfs: Float) {
        val now = clock()
        if (playing && soundOn) {
            val detector = soundDetector ?: SoundDetector(soundParams).also { soundDetector = it }
            if (detector.onLevel(soundLevelDbfs, now)) {
                log("sound trigger dbfs=${"%.1f".format(Locale.ROOT, soundLevelDbfs)}")
                alert.trigger(TriggerSource.SOUND, now)
            }
        } else {
            soundDetector = null
        }
        alert.tick(now)
        applyAlert()
        val shrinkAt = shrinkAtMs
        if (shrinkAt != null && now >= shrinkAt) {
            shrinkAtMs = null
            // An event that started meanwhile keeps the window open; its end collapses it.
            if (!alert.expanded) collapse()
        }
    }

    fun onMotion(ratio: Float) {
        // A sample can finish after Offline or after motion was turned off.
        if (!motionActive) return
        val now = clock()
        val last = lastMotionLogMs
        if (last == null || now - last >= MOTION_LOG_INTERVAL_MS) {
            lastMotionLogMs = now
            log("motion trigger ratio=${"%.3f".format(Locale.ROOT, ratio)}")
        }
        alert.trigger(TriggerSource.MOTION, now)
    }

    // true: collapse to the dot after DOT_SHRINK_DELAY_MS (not during an event: its end collapses). false: cancel a
    // pending shrink and expand.
    fun setDot(on: Boolean) {
        dot = on
        shrinkAtMs = null
        if (!on) {
            expand()
        } else if (!collapsed && !alert.expanded) {
            shrinkAtMs = clock() + OverlayConstants.DOT_SHRINK_DELAY_MS
        }
    }

    // Volume only, never audio focus. MUTED off, ON on, ON_EVENT on while the event audio hold lasts.
    fun applyVolume() {
        val on = when (audioMode) {
            AudioMode.MUTED -> false
            AudioMode.ON -> true
            AudioMode.ON_EVENT -> alert.audioOn
        }
        output.setAudioCaption(audioMode == AudioMode.ON_EVENT && alert.audioOn)
        if (on == audioIsOn) return
        audioIsOn = on
        output.setVolume(on)
        log("audio ${if (on) "on" else "off"} reason=${if (audioMode == AudioMode.ON_EVENT) "event" else "mode"}")
    }

    // Reacts to changes of the alert outputs only. Does nothing when nothing changed.
    private fun applyAlert() {
        val source = if (alert.pulsing) alert.lastSource else null
        if (alert.pulsing != seenPulsing || source != seenSource) {
            seenPulsing = alert.pulsing
            seenSource = source
            output.setEvent(source)
        }
        if (alert.audioOn != seenAudio) {
            seenAudio = alert.audioOn
            applyVolume()
        }
        if (alert.expanded != seenExpanded) {
            seenExpanded = alert.expanded
            if (dot) {
                if (alert.expanded) {
                    if (collapsed || shrinkAtMs != null) {
                        shrinkAtMs = null
                        expand()
                        log("dot expand event")
                    }
                } else {
                    shrinkAtMs = null
                    collapse()
                    log("dot collapse")
                }
            }
        }
    }

    private fun expand() {
        collapsed = false
        output.expandDot()
    }

    private fun collapse() {
        collapsed = true
        output.collapseDot()
    }

    private fun soundParamsFor(sensitivity: Sensitivity): SoundParams = when (sensitivity) {
        Sensitivity.LOW -> DetectionConstants.SOUND_LOW
        Sensitivity.MEDIUM -> DetectionConstants.SOUND_MEDIUM
        Sensitivity.HIGH -> DetectionConstants.SOUND_HIGH
    }

    private fun motionParamsFor(sensitivity: Sensitivity): MotionParams = when (sensitivity) {
        Sensitivity.LOW -> DetectionConstants.MOTION_LOW
        Sensitivity.MEDIUM -> DetectionConstants.MOTION_MEDIUM
        Sensitivity.HIGH -> DetectionConstants.MOTION_HIGH
    }

    private companion object {
        const val MOTION_LOG_INTERVAL_MS = 1000L
    }
}
