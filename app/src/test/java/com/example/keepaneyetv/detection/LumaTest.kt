package com.example.keepaneyetv.detection

import org.junit.Assert.assertEquals
import org.junit.Test

class LumaTest {
    @Test
    fun weightsGreenDouble() {
        val out = ByteArray(4)
        Luma.fromArgb(intArrayOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFF00FF00.toInt(), 0xFF640000.toInt()), out)
        assertEquals(0, out[0].toInt() and 0xFF)
        assertEquals(255, out[1].toInt() and 0xFF)
        assertEquals(127, out[2].toInt() and 0xFF)
        assertEquals(25, out[3].toInt() and 0xFF)
    }
}
