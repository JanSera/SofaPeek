package com.example.keepaneyetv.player

import org.junit.Assert.assertEquals
import org.junit.Test

class ReconnectPolicyTest {
    private var now = 0L
    private val policy = ReconnectPolicy { now }

    @Test
    fun sequenceDoublesAndCapsAt30s() {
        val expected = listOf(1000L, 2000, 4000, 8000, 16000, 30000, 30000, 30000, 30000, 30000)
        val actual = expected.map { policy.nextDelayMs() }
        assertEquals(expected, actual)
    }

    @Test
    fun attemptNumbersAreOneBased() {
        assertEquals(0, policy.attempt)
        for (i in 1..10) {
            policy.nextDelayMs()
            assertEquals(i, policy.attempt)
        }
    }

    @Test
    fun resetsAfterExactly10sOfPlaying() {
        repeat(4) { policy.nextDelayMs() }
        policy.onPlaying()
        now += ReconnectPolicy.STABLE_RESET_MS
        assertEquals(1000L, policy.nextDelayMs())
        assertEquals(1, policy.attempt)
    }

    @Test
    fun noResetAt9999ms() {
        repeat(4) { policy.nextDelayMs() }
        policy.onPlaying()
        now += ReconnectPolicy.STABLE_RESET_MS - 1
        assertEquals(16000L, policy.nextDelayMs())
        assertEquals(5, policy.attempt)
    }

    @Test
    fun noResetWhenOnPlayingNeverCalled() {
        repeat(3) { policy.nextDelayMs() }
        now += 60_000
        assertEquals(8000L, policy.nextDelayMs())
    }

    @Test
    fun failureClearsPlayingMark() {
        policy.nextDelayMs()
        policy.onPlaying()
        now += 20_000
        assertEquals(1000L, policy.nextDelayMs())
        now += 20_000
        assertEquals(2000L, policy.nextDelayMs())
    }
}
