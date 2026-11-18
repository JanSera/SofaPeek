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
        PxRect(96, 54, 384, 216), PxRect(1536, 54, 1824, 216),
        PxRect(96, 864, 384, 1026), PxRect(1536, 864, 1824, 1026),
    )

    @Test
    fun fullHdMedium() = check(
        1920, 1080, 2f, M,
        PxRect(96, 54, 576, 324), PxRect(1344, 54, 1824, 324),
        PxRect(96, 756, 576, 1026), PxRect(1344, 756, 1824, 1026),
    )

    @Test
    fun fullHdLarge() = check(
        1920, 1080, 2f, L,
        PxRect(96, 54, 768, 432), PxRect(1152, 54, 1824, 432),
        PxRect(96, 648, 768, 1026), PxRect(1152, 648, 1824, 1026),
    )

    @Test
    fun uhdSmall() = check(
        3840, 2160, 4f, S,
        PxRect(192, 108, 768, 432), PxRect(3072, 108, 3648, 432),
        PxRect(192, 1728, 768, 2052), PxRect(3072, 1728, 3648, 2052),
    )

    @Test
    fun uhdMedium() = check(
        3840, 2160, 4f, M,
        PxRect(192, 108, 1152, 648), PxRect(2688, 108, 3648, 648),
        PxRect(192, 1512, 1152, 2052), PxRect(2688, 1512, 3648, 2052),
    )

    @Test
    fun uhdLarge() = check(
        3840, 2160, 4f, L,
        PxRect(192, 108, 1536, 864), PxRect(2304, 108, 3648, 864),
        PxRect(192, 1296, 1536, 2052), PxRect(2304, 1296, 3648, 2052),
    )

    @Test
    fun oddScreenRoundsAndStaysInside() {
        // margins 63.998 -> 64 and 35.99 -> 36
        assertEquals(PxRect(64, 36, 512, 288), OverlayLayout.videoRect(1280, 720, 1.3333f, TOP_LEFT, L))
        assertEquals(PxRect(768, 432, 1216, 684), OverlayLayout.videoRect(1280, 720, 1.3333f, BOTTOM_RIGHT, L))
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
