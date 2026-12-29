package com.example.keepaneyetv.overlay

import com.example.keepaneyetv.detection.DetectionConstants
import com.example.keepaneyetv.player.CameraError
import com.example.keepaneyetv.player.ConnectionState
import com.example.keepaneyetv.settings.AppSettings
import com.example.keepaneyetv.settings.AudioMode
import com.example.keepaneyetv.settings.Sensitivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetectionLoopTest {
    private var now = 100_000L
    private val calls = mutableListOf<String>()
    private val logs = mutableListOf<String>()
    private val loop = DetectionLoop(
        { now },
        object : DetectionLoop.Output {
            override fun setEvent(source: TriggerSource?) {
                calls += "event $source"
            }

            override fun setAudioCaption(on: Boolean) = Unit

            override fun setVolume(on: Boolean) {
                calls += "volume $on"
            }

            override fun expandDot() {
                calls += "expand"
            }

            override fun collapseDot() {
                calls += "collapse"
            }
        },
    ) { logs += it }

    private val offline = ConnectionState.Offline(CameraError.Unreachable, 1, 0L)

    private fun playing(settings: AppSettings = AppSettings()) {
        loop.configure(settings)
        loop.onState(ConnectionState.Playing)
    }

    // Ticks every 50 ms for durationMs at the given level.
    private fun run(durationMs: Long, level: Float = DetectionConstants.SOUND_FLOOR_DBFS) {
        val end = now + durationMs
        while (now < end) {
            now += 50
            loop.tick(level)
        }
    }

    private fun soundTriggers() = logs.count { it.startsWith("sound trigger") }

    @Test
    fun soundTriggersOnlyWhilePlaying() {
        loop.configure(AppSettings())
        run(3000, -20f)
        loop.onState(offline)
        run(3000, -20f)
        assertEquals(0, soundTriggers())
        assertTrue(calls.isEmpty())

        loop.onState(ConnectionState.Playing)
        run(1100, -20f)
        assertEquals(1, soundTriggers())
        assertEquals(listOf("event SOUND", "volume true"), calls)
    }

    @Test
    fun soundOffNeverTriggers() {
        playing(AppSettings(soundDetection = false))
        run(3000, -20f)
        assertTrue(calls.isEmpty())
    }

    @Test
    fun switchingSoundOffDropsTheSoundHeardSoFar() {
        playing()
        run(800, -20f)
        loop.configure(AppSettings(soundDetection = false))
        run(50, -20f)
        loop.configure(AppSettings())
        run(800, -20f)
        assertEquals(0, soundTriggers())
    }

    @Test
    fun motionNeedsPlayingAndMotionOn() {
        loop.configure(AppSettings())
        assertFalse(loop.motionActive)
        loop.onMotion(0.1f)

        loop.configure(AppSettings(motionDetection = false))
        loop.onState(ConnectionState.Playing)
        assertFalse(loop.motionActive)
        loop.onMotion(0.1f)
        run(50)
        assertTrue(calls.isEmpty())

        loop.configure(AppSettings())
        assertTrue(loop.motionActive)
        loop.onMotion(0.1f)
        run(50)
        assertEquals(listOf("event MOTION", "volume true"), calls)
    }

    @Test
    fun soundSensitivityChangeRestartsTheDetector() {
        playing()
        run(800, -20f)
        loop.configure(AppSettings(soundSensitivity = Sensitivity.HIGH))
        assertEquals(DetectionConstants.SOUND_HIGH.thresholdDbfs, loop.soundThresholdDbfs)
        // HIGH needs 700 ms: the 800 ms heard before the change do not count.
        run(600, -20f)
        assertEquals(0, soundTriggers())
        run(200, -20f)
        assertEquals(1, soundTriggers())
    }

    @Test
    fun otherSettingsKeepTheSoundDetector() {
        playing()
        run(800, -20f)
        loop.configure(AppSettings(showCameraName = false))
        run(300, -20f)
        assertEquals(1, soundTriggers())
    }

    @Test
    fun motionSensitivityChangeIsReported() {
        assertFalse(loop.configure(AppSettings()))
        assertTrue(loop.configure(AppSettings(motionSensitivity = Sensitivity.HIGH)))
        assertEquals(DetectionConstants.MOTION_HIGH, loop.motionParams)
        assertFalse(loop.configure(AppSettings(motionSensitivity = Sensitivity.HIGH)))
    }

    @Test
    fun eventAndAudioEndAfterTheirHoldTimes() {
        playing()
        loop.onMotion(0.1f)
        run(DetectionConstants.PULSE_HOLD_MS - 50)
        assertEquals(listOf("event MOTION", "volume true"), calls)
        run(50)
        assertEquals("event null", calls.last())
        run(DetectionConstants.AUDIO_ON_EVENT_HOLD_MS - DetectionConstants.PULSE_HOLD_MS - 50)
        assertTrue(loop.audioIsOn)
        run(50)
        assertEquals("volume false", calls.last())
        assertFalse(loop.audioIsOn)
    }

    @Test
    fun goingOfflineClearsTheAlert() {
        loop.setDot(true)
        playing()
        loop.onMotion(0.1f)
        run(50)
        calls.clear()
        loop.onState(offline)
        assertEquals(listOf("event null", "volume false", "collapse"), calls)
        assertTrue("alert cleared reason=offline" in logs)
    }

    @Test
    fun audioMutedStaysOffDuringAnEvent() {
        playing(AppSettings(audioMode = AudioMode.MUTED))
        loop.applyVolume()
        loop.onMotion(0.1f)
        run(50)
        assertFalse(loop.audioIsOn)
        assertEquals(listOf("event MOTION"), calls)
    }

    @Test
    fun audioOnStaysOnAfterAnEvent() {
        playing(AppSettings(audioMode = AudioMode.ON))
        loop.applyVolume()
        loop.onMotion(0.1f)
        run(DetectionConstants.AUDIO_ON_EVENT_HOLD_MS + 100)
        assertTrue(loop.audioIsOn)
        assertEquals(1, calls.count { it.startsWith("volume") })
        assertTrue("audio on reason=mode" in logs)
    }

    @Test
    fun audioOnEventFollowsTheEvent() {
        playing(AppSettings(audioMode = AudioMode.ON_EVENT))
        loop.applyVolume()
        assertFalse(loop.audioIsOn)
        loop.onMotion(0.1f)
        run(50)
        assertTrue(loop.audioIsOn)
        assertTrue("audio on reason=event" in logs)
    }

    @Test
    fun dotCollapsesAfterTheDelay() {
        playing()
        loop.setDot(true)
        run(OverlayConstants.DOT_SHRINK_DELAY_MS - 50)
        assertTrue(calls.isEmpty())
        run(50)
        assertEquals(listOf("collapse"), calls)
    }

    @Test
    fun dotExpandsForAnEventAndCollapsesAfterIt() {
        playing()
        loop.setDot(true)
        run(OverlayConstants.DOT_SHRINK_DELAY_MS)
        calls.clear()
        loop.onMotion(0.1f)
        run(50)
        assertEquals(listOf("event MOTION", "volume true", "expand"), calls)
        run(DetectionConstants.DOT_EXPAND_HOLD_MS)
        assertEquals("collapse", calls.last())
    }

    @Test
    fun eventBeforeTheShrinkKeepsTheWindowUntilItEnds() {
        playing()
        loop.setDot(true)
        loop.onMotion(0.1f)
        run(OverlayConstants.DOT_SHRINK_DELAY_MS)
        assertFalse("collapse" in calls)
        run(DetectionConstants.DOT_EXPAND_HOLD_MS)
        assertEquals(1, calls.count { it == "collapse" })
    }

    @Test
    fun dotTurnedOnDuringAnEventCollapsesAtItsEnd() {
        playing()
        loop.onMotion(0.1f)
        run(50)
        loop.setDot(true)
        run(OverlayConstants.DOT_SHRINK_DELAY_MS)
        assertFalse("collapse" in calls)
        run(DetectionConstants.DOT_EXPAND_HOLD_MS)
        assertEquals("collapse", calls.last())
    }

    @Test
    fun dotOffCancelsThePendingShrink() {
        playing()
        loop.setDot(true)
        run(1000)
        loop.setDot(false)
        run(OverlayConstants.DOT_SHRINK_DELAY_MS)
        assertEquals(listOf("expand"), calls)
    }

    @Test
    fun badgeKeepsTheSourceThatStartedTheEvent() {
        playing()
        loop.onMotion(0.1f)
        run(1100, -20f)
        assertEquals(1, soundTriggers())
        assertEquals(listOf("event MOTION"), calls.filter { it.startsWith("event") })
        // After the pulse ends the next event takes its own source.
        run(DetectionConstants.PULSE_HOLD_MS)
        run(1100, -20f)
        assertEquals("event SOUND", calls.last { it.startsWith("event") })
    }

    @Test
    fun motionLogIsThrottledToOncePerSecond() {
        playing()
        repeat(9) {
            loop.onMotion(0.1f)
            now += 250
        }
        assertEquals(3, logs.count { it == "motion trigger ratio=0.100" })
    }
}
