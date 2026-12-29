package com.example.keepaneyetv.overlay

import org.junit.Assert.assertEquals
import org.junit.Test

class VuMeterViewTest {
    @Test
    fun endpointsAndClamping() {
        assertEquals(0, VuMeterView.barsFor(-75f))
        assertEquals(0, VuMeterView.barsFor(-90f))
        assertEquals(0, VuMeterView.barsFor(Float.NEGATIVE_INFINITY))
        assertEquals(10, VuMeterView.barsFor(-15f))
        assertEquals(10, VuMeterView.barsFor(0f))
    }

    @Test
    fun linearInBetween() {
        assertEquals(5, VuMeterView.barsFor(-45f))
        assertEquals(1, VuMeterView.barsFor(-69f))
        assertEquals(9, VuMeterView.barsFor(-21f))
    }

    @Test
    fun nanIsZero() {
        assertEquals(0, VuMeterView.barsFor(Float.NaN))
    }
}
