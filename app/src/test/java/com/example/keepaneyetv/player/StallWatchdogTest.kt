package com.example.keepaneyetv.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StallWatchdogTest {
    private var now = 1_000L
    private val watchdog = StallWatchdog({ now }, timeoutMs = 5_000)

    @Test
    fun notStalledBeforeTimeout() {
        now += 4_999
        assertFalse(watchdog.isStalled())
    }

    @Test
    fun stalledAfterTimeout() {
        now += 5_000
        assertTrue(watchdog.isStalled())
    }

    @Test
    fun onFrameResets() {
        now += 4_000
        watchdog.onFrame()
        now += 4_999
        assertFalse(watchdog.isStalled())
        now += 1
        assertTrue(watchdog.isStalled())
    }

    @Test
    fun resetResets() {
        now += 6_000
        assertTrue(watchdog.isStalled())
        watchdog.reset()
        assertFalse(watchdog.isStalled())
        now += 5_000
        assertTrue(watchdog.isStalled())
    }
}
