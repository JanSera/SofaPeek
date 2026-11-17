package com.example.keepaneyetv.detection

import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Test

class RmsTest {
    private fun dbfsOfSine(amplitude: Double): Float {
        val n = 4800
        var sum = 0.0
        for (i in 0 until n) {
            val s = Math.round(amplitude * sin(2 * PI * 440.0 * i / 48000.0)).toShort()
            sum += s * s.toDouble()
        }
        return Rms.dbfs(sum, n)
    }

    @Test fun fullScaleSineIsAboutMinus3() = assertEquals(-3.01f, dbfsOfSine(32767.0), 0.05f)

    @Test fun halfAmplitudeSineIsAboutMinus9() = assertEquals(-9.03f, dbfsOfSine(16384.0), 0.05f)

    @Test fun silenceIsFloor() = assertEquals(DetectionConstants.SOUND_FLOOR_DBFS, Rms.dbfs(0.0, 2400), 0f)

    @Test fun zeroCountIsFloor() = assertEquals(DetectionConstants.SOUND_FLOOR_DBFS, Rms.dbfs(123.0, 0), 0f)

    @Test fun veryQuietIsClampedToFloor() = assertEquals(DetectionConstants.SOUND_FLOOR_DBFS, Rms.dbfs(1e-6, 1), 0f)
}
