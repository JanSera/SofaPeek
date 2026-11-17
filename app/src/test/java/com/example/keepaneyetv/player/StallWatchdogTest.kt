package com.example.keepaneyetv.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StallWatchdogTest {
    private var now = 1_000L
    private val watchdog = StallWatchdog({ now }, timeoutMs = 5_000, firstFrameGraceMs = 20_000)

    @Test
    fun noStallBeforeGraceWithoutFrame() {
        now += 19_999
        assertFalse(watchdog.isStalled())
    }

    @Test
    fun stallAtGraceWithoutFrame() {
        now += 20_000
        assertTrue(watchdog.isStalled())
    }

    @Test
    fun afterFrameStallsTimeoutAfterLastFrame() {
        now += 10_000
        watchdog.onFrame()
        now += 4_999
        assertFalse(watchdog.isStalled())
        now += 1
        assertTrue(watchdog.isStalled())
    }

    @Test
    fun nextFrameRestartsTimeout() {
        watchdog.onFrame()
        now += 4_000
        watchdog.onFrame()
        now += 4_999
        assertFalse(watchdog.isStalled())
        now += 1
        assertTrue(watchdog.isStalled())
    }

    @Test
    fun resetRearmsGrace() {
        watchdog.onFrame()
        now += 5_000
        assertTrue(watchdog.isStalled())
        watchdog.reset()
        now += 19_999
        assertFalse(watchdog.isStalled())
        now += 1
        assertTrue(watchdog.isStalled())
    }
}
