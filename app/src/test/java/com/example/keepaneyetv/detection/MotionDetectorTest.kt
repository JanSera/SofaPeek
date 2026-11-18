package com.example.keepaneyetv.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MotionDetectorTest {
    private val w = DetectionConstants.MOTION_FRAME_WIDTH
    private val h = DetectionConstants.MOTION_FRAME_HEIGHT
    private val params = DetectionConstants.MOTION_MEDIUM // 2 frames, delta 25, area 0.02, 2000 ms settle

    private fun flat(v: Int) = ByteArray(w * h) { v.toByte() }

    private fun withBlock(x: Int, y: Int, size: Int = 8, v: Int = 200): ByteArray {
        val f = flat(50)
        for (yy in y until y + size) for (xx in x until x + size) f[yy * w + xx] = v.toByte()
        return f
    }

    /** Stores the reference at t=0. Returns the first time after the settle time. */
    private fun settled(d: MotionDetector, frame: ByteArray): Long {
        assertFalse(d.onFrame(frame, 0))
        return params.settleMs
    }

    @Test
    fun identicalFramesNoTrigger() {
        val d = MotionDetector(params)
        var t = settled(d, flat(50))
        repeat(20) { assertFalse(d.onFrame(flat(50), t)); t += 250 }
        assertEquals(0f, d.lastChangedRatio, 0f)
    }

    @Test
    fun noiseWithinFivePlusMinusNoTrigger() {
        val d = MotionDetector(params)
        val rnd = Random(1)
        var t = settled(d, flat(100))
        repeat(40) {
            val f = ByteArray(w * h) { (100 + rnd.nextInt(-5, 6)).toByte() }
            assertFalse(d.onFrame(f, t)); t += 250
        }
    }

    @Test
    fun movingBlockTriggersOnSecondFrame() {
        val d = MotionDetector(params)
        var t = settled(d, withBlock(0, 0))
        assertFalse(d.onFrame(withBlock(10, 0), t)); t += 250
        assertTrue(d.onFrame(withBlock(20, 0), t))
        assertEquals(128f / (w * h), d.lastChangedRatio, 0.001f)
    }

    @Test
    fun fullFrameChangeIsLightingNotMotion() {
        val d = MotionDetector(params)
        var t = settled(d, flat(50))
        repeat(2) { assertFalse(d.onFrame(flat(200), t)); t += 250 }
    }

    @Test
    fun consecutiveFrameRule() {
        val d = MotionDetector(params)
        var t = settled(d, withBlock(0, 0))
        assertFalse(d.onFrame(withBlock(10, 0), t)); t += 250 // 1 changed frame
        assertFalse(d.onFrame(withBlock(10, 0), t)); t += 250 // still: counter resets
        assertFalse(d.onFrame(withBlock(20, 0), t)); t += 250 // 1 again
        assertTrue(d.onFrame(withBlock(30, 0), t)) // 2 in a row
    }

    @Test
    fun lowSensitivityNeedsThreeFrames() {
        val d = MotionDetector(DetectionConstants.MOTION_LOW)
        assertFalse(d.onFrame(withBlock(0, 0), 0))
        var t = 2000L
        assertFalse(d.onFrame(withBlock(10, 0), t)); t += 250
        assertFalse(d.onFrame(withBlock(20, 0), t)); t += 250
        assertTrue(d.onFrame(withBlock(30, 0), t))
    }

    @Test
    fun settleTimeAfterReset() {
        val d = MotionDetector(params)
        var t = settled(d, flat(50))
        d.reset()
        // First frame after reset is only the reference.
        assertFalse(d.onFrame(withBlock(0, 0), t))
        val resetAt = t
        t += 250
        // Within settle time nothing counts.
        assertFalse(d.onFrame(withBlock(10, 0), t)); t += 250
        assertFalse(d.onFrame(withBlock(20, 0), t))
        // After settle time motion counts again.
        t = resetAt + params.settleMs
        assertFalse(d.onFrame(withBlock(30, 0), t)); t += 250
        assertTrue(d.onFrame(withBlock(40, 0), t))
    }

    @Test
    fun settleTimeAfterLightingChange() {
        val d = MotionDetector(params)
        var t = settled(d, flat(50))
        assertFalse(d.onFrame(flat(200), t)) // lighting change
        val lightingAt = t
        t += 250
        assertFalse(d.onFrame(withBlock(0, 0), t)); t += 250
        assertFalse(d.onFrame(withBlock(10, 0), t))
        t = lightingAt + params.settleMs
        assertFalse(d.onFrame(withBlock(20, 0), t)); t += 250
        assertTrue(d.onFrame(withBlock(30, 0), t))
    }

    @Test
    fun lightingChangeResetsConsecutiveCounter() {
        val d = MotionDetector(params)
        var t = settled(d, flat(50))
        assertFalse(d.onFrame(withBlock(0, 0), t)) // changed frame, counts 1
        t += 250
        assertFalse(d.onFrame(flat(200), t)) // lighting change resets the counter
        val lightingAt = t
        t += 250
        assertFalse(d.onFrame(flat(200), t)) // within settle time, stored as reference
        t = lightingAt + params.settleMs
        val dark = flat(200)
        for (yy in 0 until 8) for (xx in 0 until 8) dark[yy * w + xx] = 0
        // One changed frame after the settle time: counts 1 again, no trigger.
        assertFalse(d.onFrame(dark, t))
    }
}
