package com.example.keepaneyetv.player

import org.junit.Assert.assertEquals
import org.junit.Test

class LiveCatchUpTest {
    private val catchUp = LiveCatchUp(targetLagMs = 500, resumeLagMs = 1_500, catchUpSpeed = 2f)

    @Test
    fun largeLagStartsCatchUp() = assertEquals(2f, catchUp.speedFor(10_000, 1f))

    @Test
    fun smallLagStaysAtNormalSpeed() = assertEquals(1f, catchUp.speedFor(1_000, 1f))

    @Test
    fun catchUpContinuesAboveTarget() = assertEquals(2f, catchUp.speedFor(800, 2f))

    @Test
    fun catchUpStopsAtTarget() = assertEquals(1f, catchUp.speedFor(500, 2f))
}
