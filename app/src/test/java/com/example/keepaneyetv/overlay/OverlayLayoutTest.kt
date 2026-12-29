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

    private fun fit(videoW: Int, videoH: Int, ratio: Float = 1f) = OverlayLayout.fitVideo(480, 270, videoW, videoH, ratio)

    private val full = PxRect(0, 0, 480, 270)

    @Test
    fun sixteenByNineFillsTheFrame() {
        assertEquals(full, fit(1920, 1080))
        assertEquals(full, fit(640, 360))
        // A frame height rounded down to whole pixels leaves no 1 px bars.
        assertEquals(PxRect(0, 0, 478, 268), OverlayLayout.fitVideo(478, 268, 1920, 1080, 1f))
    }

    @Test
    fun fourByThreeIsPillarboxed() = assertEquals(PxRect(60, 0, 420, 270), fit(640, 480))

    @Test
    fun portraitIsPillarboxed() = assertEquals(PxRect(164, 0, 316, 270), fit(1080, 1920))

    @Test
    fun widerThanFrameIsLetterboxed() = assertEquals(PxRect(0, 67, 480, 202), fit(1280, 360))

    @Test
    fun pixelRatioIsApplied() {
        // Anamorphic 16:9 and the same pixels with square pixels (11:9).
        assertEquals(full, fit(704, 576, 16f / 11f))
        assertEquals(PxRect(75, 0, 405, 270), fit(704, 576))
    }

    @Test
    fun unknownSizeFillsTheFrame() {
        assertEquals(full, fit(0, 0))
        assertEquals(full, fit(640, 0))
        assertEquals(full, fit(0, 480))
        assertEquals(full, fit(640, 480, 0f))
    }
}
