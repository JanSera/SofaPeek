package com.example.keepaneyetv.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundDetectorTest {
    private val loud = -10f
    private val quiet = -60f
    private val step = 50L

    /** Feeds [level] every 50 ms from [from] up to and including [to]. Returns trigger times. */
    private fun feed(d: SoundDetector, level: Float, from: Long, to: Long): List<Long> {
        val hits = ArrayList<Long>()
        var t = from
        while (t <= to) {
            if (d.onLevel(level, t)) hits += t
            t += step
        }
        return hits
    }

    @Test fun silenceNeverTriggers() {
        assertTrue(feed(SoundDetector(DetectionConstants.SOUND_MEDIUM), quiet, 0, 10_000).isEmpty())
    }

    @Test fun shortClapDoesNotTrigger() {
        val d = SoundDetector(DetectionConstants.SOUND_MEDIUM)
        assertTrue(feed(d, loud, 0, 150).isEmpty())
        assertTrue(feed(d, quiet, 200, 5_000).isEmpty())
    }

    @Test fun sustainedSoundTriggersAfterMinDuration() {
        val d = SoundDetector(DetectionConstants.SOUND_MEDIUM)
        assertEquals(listOf(1000L), feed(d, loud, 0, 1_000))
    }

    @Test fun gapsWithinToleranceStillTrigger() {
        val d = SoundDetector(DetectionConstants.SOUND_MEDIUM)
        val hits = ArrayList<Long>()
        hits += feed(d, loud, 0, 450)
        hits += feed(d, quiet, 500, 700)   // 250 ms below, last above at 450 -> within 300
        hits += feed(d, loud, 750, 1_200)
        assertEquals(listOf(1000L), hits)
    }

    @Test fun gapLongerThanToleranceResets() {
        val d = SoundDetector(DetectionConstants.SOUND_MEDIUM)
        val hits = ArrayList<Long>()
        hits += feed(d, loud, 0, 800)
        hits += feed(d, quiet, 850, 1_300)  // gap > 300
        hits += feed(d, loud, 1_350, 2_300) // only 950 ms of new sound
        assertTrue(hits.isEmpty())
        hits += feed(d, loud, 2_350, 2_400)
        assertEquals(listOf(2_350L), hits)  // 1350 + 1000
    }

    @Test fun retriggersWhileSoundContinues() {
        val d = SoundDetector(DetectionConstants.SOUND_MEDIUM)
        assertEquals(listOf(1000L, 2000L, 3000L), feed(d, loud, 0, 3_000))
    }

    @Test fun levelAtThresholdDoesNotCount() {
        val d = SoundDetector(DetectionConstants.SOUND_MEDIUM)
        assertTrue(feed(d, DetectionConstants.SOUND_MEDIUM.thresholdDbfs, 0, 3_000).isEmpty())
    }

    @Test fun lowAndHighDiffer() {
        val level = -28f  // above medium and high thresholds, below low's -24
        assertTrue(feed(SoundDetector(DetectionConstants.SOUND_LOW), level, 0, 3_000).isEmpty())
        assertEquals(listOf(700L), feed(SoundDetector(DetectionConstants.SOUND_HIGH), level, 0, 700))
        assertFalse(feed(SoundDetector(DetectionConstants.SOUND_MEDIUM), level, 0, 1_000).isEmpty())
        // low triggers on louder sound, later than high
        assertEquals(listOf(1500L), feed(SoundDetector(DetectionConstants.SOUND_LOW), loud, 0, 1_500))
    }
}
