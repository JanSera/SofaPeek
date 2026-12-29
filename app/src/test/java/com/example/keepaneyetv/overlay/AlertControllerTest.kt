package com.example.keepaneyetv.overlay

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertControllerTest {
    private val c = AlertController()

    private fun assertState(p: Boolean, a: Boolean, e: Boolean) {
        assertTrue(c.pulsing == p)
        assertTrue(c.audioOn == a)
        assertTrue(c.expanded == e)
    }

    @Test
    fun beforeAnyTriggerEverythingIsOff() {
        assertState(false, false, false)
        assertFalse(c.tick(0))
        assertFalse(c.tick(100_000))
        assertState(false, false, false)
    }

    @Test
    fun singleTriggerEachHoldExpiresAtItsOwnTime() {
        c.trigger(TriggerSource.SOUND, 1000)
        assertState(true, true, true)
        assertFalse(c.tick(3999))
        assertState(true, true, true)
        assertTrue(c.tick(4000))
        assertState(false, true, true)
        assertFalse(c.tick(10_999))
        assertTrue(c.tick(11_000))
        assertState(false, false, false)
        assertFalse(c.tick(20_000))
    }

    @Test
    fun repeatedTriggersExtendAllHolds() {
        c.trigger(TriggerSource.SOUND, 0)
        c.trigger(TriggerSource.SOUND, 2500)
        assertFalse(c.tick(5499))
        assertState(true, true, true)
        assertTrue(c.tick(5500))
        assertState(false, true, true)
        c.trigger(TriggerSource.SOUND, 9000)
        assertState(true, true, true)
        assertFalse(c.tick(12_000 - 1))
        assertTrue(c.tick(12_000))
        assertState(false, true, true)
        assertTrue(c.tick(19_000))
        assertState(false, false, false)
    }

    @Test
    fun tickReportsOnlyChanges() {
        c.trigger(TriggerSource.SOUND, 0)
        assertFalse(c.tick(1))
        assertFalse(c.tick(2))
        assertTrue(c.tick(3000))
        assertFalse(c.tick(3001))
    }

    @Test
    fun motionTriggerBehavesLikeSound() {
        c.trigger(TriggerSource.MOTION, 500)
        assertState(true, true, true)
        assertTrue(c.tick(3500))
        assertState(false, true, true)
        assertTrue(c.tick(10_500))
        assertState(false, false, false)
    }

    @Test
    fun clearDuringAnAlertTurnsEverythingOff() {
        c.trigger(TriggerSource.SOUND, 1000)
        assertTrue(c.clear())
        assertState(false, false, false)
        assertTrue(c.lastSource == null)
    }

    @Test
    fun clearWithNothingActiveChangesNothing() {
        assertFalse(c.clear())
        c.trigger(TriggerSource.SOUND, 0)
        c.tick(11_000)
        assertFalse(c.clear())
    }

    @Test
    fun tickAfterClearStaysOff() {
        c.trigger(TriggerSource.SOUND, 1000)
        c.clear()
        assertFalse(c.tick(1001))
        assertFalse(c.tick(5000))
        assertState(false, false, false)
    }

    @Test
    fun triggerAfterClearStartsFreshHolds() {
        c.trigger(TriggerSource.SOUND, 1000)
        c.clear()
        c.trigger(TriggerSource.MOTION, 2000)
        assertState(true, true, true)
        assertTrue(c.lastSource == TriggerSource.MOTION)
        assertFalse(c.tick(4999))
        assertTrue(c.tick(5000))
        assertState(false, true, true)
        assertTrue(c.tick(12_000))
        assertState(false, false, false)
    }

    @Test
    fun sourceThatStartedTheEventHoldsWhilePulsing() {
        c.trigger(TriggerSource.SOUND, 1000)
        c.trigger(TriggerSource.MOTION, 2000)
        assertTrue(c.lastSource == TriggerSource.SOUND)
        // The second trigger extended the pulse to 5000; still the first source.
        c.trigger(TriggerSource.MOTION, 4900)
        assertTrue(c.lastSource == TriggerSource.SOUND)
        // The pulse ended at 7900; the next trigger starts a new event with its own source.
        c.trigger(TriggerSource.MOTION, 8000)
        assertTrue(c.lastSource == TriggerSource.MOTION)
    }
}
