package com.example.keepaneyetv.overlay

import com.example.keepaneyetv.overlay.OverlayCorner.BOTTOM_LEFT
import com.example.keepaneyetv.overlay.OverlayCorner.BOTTOM_RIGHT
import com.example.keepaneyetv.overlay.OverlayCorner.TOP_LEFT
import com.example.keepaneyetv.overlay.OverlayCorner.TOP_RIGHT
import com.example.keepaneyetv.overlay.OverlaySize.L
import com.example.keepaneyetv.overlay.OverlaySize.M
import com.example.keepaneyetv.overlay.OverlaySize.S
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayLayoutTest {
    private fun check(
        w: Int, h: Int, d: Float, size: OverlaySize,
        tl: PxRect, tr: PxRect, bl: PxRect, br: PxRect,
    ) {
        assertEquals(tl, OverlayLayout.videoRect(w, h, d, TOP_LEFT, size))
        assertEquals(tr, OverlayLayout.videoRect(w, h, d, TOP_RIGHT, size))
        assertEquals(bl, OverlayLayout.videoRect(w, h, d, BOTTOM_LEFT, size))
        assertEquals(br, OverlayLayout.videoRect(w, h, d, BOTTOM_RIGHT, size))
    }

    @Test
    fun fullHdSmall() = check(
        1920, 1080, 2f, S,
        PxRect(96, 54, 480, 270), PxRect(1440, 54, 1824, 270),
        PxRect(96, 810, 480, 1026), PxRect(1440, 810, 1824, 1026),
    )

    @Test
    fun fullHdMedium() = check(
        1920, 1080, 2f, M,
        PxRect(96, 54, 672, 378), PxRect(1248, 54, 1824, 378),
        PxRect(96, 702, 672, 1026), PxRect(1248, 702, 1824, 1026),
    )

    @Test
    fun fullHdLarge() = check(
        1920, 1080, 2f, L,
        PxRect(96, 54, 864, 486), PxRect(1056, 54, 1824, 486),
        PxRect(96, 594, 864, 1026), PxRect(1056, 594, 1824, 1026),
    )

    @Test
    fun uhdSmall() = check(
        3840, 2160, 4f, S,
        PxRect(192, 108, 960, 540), PxRect(2880, 108, 3648, 540),
        PxRect(192, 1620, 960, 2052), PxRect(2880, 1620, 3648, 2052),
    )

    @Test
    fun uhdMedium() = check(
        3840, 2160, 4f, M,
        PxRect(192, 108, 1344, 756), PxRect(2496, 108, 3648, 756),
        PxRect(192, 1404, 1344, 2052), PxRect(2496, 1404, 3648, 2052),
    )

    @Test
    fun uhdLarge() = check(
        3840, 2160, 4f, L,
        PxRect(192, 108, 1728, 972), PxRect(2112, 108, 3648, 972),
        PxRect(192, 1188, 1728, 2052), PxRect(2112, 1188, 3648, 2052),
    )

    @Test
    fun oddScreenRoundsAndStaysInside() {
        // margins 63.998 -> 64 and 35.99 -> 36
        assertEquals(PxRect(64, 36, 576, 324), OverlayLayout.videoRect(1280, 720, 1.3333f, TOP_LEFT, L))
        assertEquals(PxRect(704, 396, 1216, 684), OverlayLayout.videoRect(1280, 720, 1.3333f, BOTTOM_RIGHT, L))
        for ((w, h, d) in listOf(Triple(1280, 720, 1.3333f), Triple(1366, 768, 1.4222f))) {
            for (c in OverlayCorner.entries) for (s in OverlaySize.entries) {
                val r = OverlayLayout.videoRect(w, h, d, c, s)
                assertTrue("$w $c $s $r", r.left >= 0 && r.top >= 0 && r.right <= w && r.bottom <= h)
            }
        }
    }

    @Test
    fun dotFourCorners() {
        assertEquals(PxRect(96, 54, 156, 114), OverlayLayout.dotRect(1920, 1080, 2f, TOP_LEFT))
        assertEquals(PxRect(1764, 54, 1824, 114), OverlayLayout.dotRect(1920, 1080, 2f, TOP_RIGHT))
        assertEquals(PxRect(96, 966, 156, 1026), OverlayLayout.dotRect(1920, 1080, 2f, BOTTOM_LEFT))
        assertEquals(PxRect(1764, 966, 1824, 1026), OverlayLayout.dotRect(1920, 1080, 2f, BOTTOM_RIGHT))
    }
}
