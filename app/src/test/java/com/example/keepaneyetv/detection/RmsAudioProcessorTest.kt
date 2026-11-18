package com.example.keepaneyetv.detection

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RmsAudioProcessorTest {
    private var now = 1_000L

    private fun processor(): RmsAudioProcessor {
        val p = RmsAudioProcessor { now }
        p.configure(AudioFormat(8000, 1, C.ENCODING_PCM_16BIT))
        p.flush(AudioProcessor.StreamMetadata.DEFAULT)
        return p
    }

    /** 8000 Hz, 1 kHz sine, [ms] long, little-endian 16-bit. */
    private fun sine(amplitude: Int, ms: Int): ByteBuffer {
        val n = 8 * ms
        val b = ByteBuffer.allocate(n * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until n) b.putShort((amplitude * sin(2 * PI * 1000 * i / 8000)).roundToInt().toShort())
        b.flip()
        return b
    }

    private fun bytes(b: ByteBuffer): ByteArray = ByteArray(b.remaining()).also { b.duplicate().get(it) }

    @Test
    fun passesThroughUnchangedAndConsumesInput() {
        val p = processor()
        val input = sine(16384, 200)
        val expected = bytes(input)
        p.queueInput(input)
        assertFalse(input.hasRemaining())
        assertArrayEquals(expected, bytes(p.output))
    }

    @Test
    fun fullScaleSineIsAboutMinus3Dbfs() {
        val p = processor()
        p.queueInput(sine(32767, 200))
        assertEquals(-3.0f, p.levelDbfs(now), 0.2f)
    }

    @Test
    fun halfScaleSineIsAboutMinus9Dbfs() {
        val p = processor()
        p.queueInput(sine(16384, 200))
        assertEquals(-9.0f, p.levelDbfs(now), 0.2f)
    }

    @Test
    fun levelGoesStaleAfter500Ms() {
        val p = processor()
        p.queueInput(sine(16384, 200))
        now += RmsAudioProcessor.SOUND_LEVEL_STALE_MS
        assertTrue(p.levelDbfs(now) > -20f)
        now += 1
        assertEquals(DetectionConstants.SOUND_FLOOR_DBFS, p.levelDbfs(now), 0f)
    }

    @Test
    fun emptyInputIsIgnored() {
        val p = processor()
        p.queueInput(AudioProcessor.EMPTY_BUFFER)
        assertFalse(p.output.hasRemaining())
    }

    @Test
    fun non16BitIsInactive() {
        val p = RmsAudioProcessor { now }
        p.configure(AudioFormat(8000, 1, C.ENCODING_PCM_FLOAT))
        p.flush(AudioProcessor.StreamMetadata.DEFAULT)
        assertFalse(p.isActive)
    }

    @Test
    fun noBlockBeforeAnythingIsQueuedGivesFloor() {
        assertEquals(DetectionConstants.SOUND_FLOOR_DBFS, processor().levelDbfs(now), 0f)
    }
}
