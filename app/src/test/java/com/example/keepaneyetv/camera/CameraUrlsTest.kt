package com.example.keepaneyetv.camera

import com.example.keepaneyetv.settings.StreamQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraUrlsTest {
    private val main = "rtsp://192.0.2.10:8554/Streaming/Channels/101"
    private val sub = "rtsp://192.0.2.10:8554/Streaming/Channels/102"

    // Fake cipher: "enc:x" decrypts to "x", anything else fails.
    private val decrypt: (String) -> String? = { if (it.startsWith("enc:")) it.removePrefix("enc:") else null }

    private fun config(subUrl: String? = sub, user: String? = "viewer", blob: String? = "enc:secret") =
        CameraConfig(name = "Garden", mainUrl = main, subUrl = subUrl, user = user, encryptedPassword = blob)

    private fun urls(result: CameraUrls.Result): CameraUrls.Urls {
        assertTrue("expected Urls, got $result", result is CameraUrls.Urls)
        return result as CameraUrls.Urls
    }

    @Test
    fun lowUsesSubWithoutFallback() {
        val u = urls(CameraUrls.build(config(), StreamQuality.LOW, decrypt))
        assertEquals("rtsp://viewer:secret@192.0.2.10:8554/Streaming/Channels/102", u.primary)
        assertEquals("sub", u.primaryLabel)
        assertEquals(null, u.fallback)
        assertEquals(null, u.fallbackLabel)
    }

    @Test
    fun lowWithoutSubUsesMain() {
        val u = urls(CameraUrls.build(config(subUrl = null), StreamQuality.LOW, decrypt))
        assertEquals("rtsp://viewer:secret@192.0.2.10:8554/Streaming/Channels/101", u.primary)
        assertEquals("main", u.primaryLabel)
        assertEquals(null, u.fallback)
    }

    @Test
    fun blankSubCountsAsNoSub() {
        val u = urls(CameraUrls.build(config(subUrl = " "), StreamQuality.LOW, decrypt))
        assertEquals("main", u.primaryLabel)
        assertEquals(null, u.fallback)
    }

    @Test
    fun highUsesMainWithSubAsFallback() {
        val u = urls(CameraUrls.build(config(), StreamQuality.HIGH, decrypt))
        assertEquals("rtsp://viewer:secret@192.0.2.10:8554/Streaming/Channels/101", u.primary)
        assertEquals("main", u.primaryLabel)
        assertEquals("rtsp://viewer:secret@192.0.2.10:8554/Streaming/Channels/102", u.fallback)
        assertEquals("sub", u.fallbackLabel)
    }

    @Test
    fun highWithoutSubHasNoFallback() {
        val u = urls(CameraUrls.build(config(subUrl = null), StreamQuality.HIGH, decrypt))
        assertEquals("main", u.primaryLabel)
        assertEquals(null, u.fallback)
        assertEquals(null, u.fallbackLabel)
    }

    @Test
    fun passwordIsPercentEncoded() {
        val u = urls(CameraUrls.build(config(blob = "enc:p@ss:w/rd"), StreamQuality.LOW, decrypt))
        assertEquals("rtsp://viewer:p%40ss%3Aw%2Frd@192.0.2.10:8554/Streaming/Channels/102", u.primary)
        val back = (RtspUrl.parse(u.primary) as RtspUrlResult.Ok).url
        assertEquals("p@ss:w/rd", back.password)
    }

    @Test
    fun noPasswordGivesUserOnly() {
        val u = urls(CameraUrls.build(config(blob = null), StreamQuality.LOW, decrypt))
        assertEquals("rtsp://viewer@192.0.2.10:8554/Streaming/Channels/102", u.primary)
    }

    @Test
    fun noUserGivesNoUserInfo() {
        val u = urls(CameraUrls.build(config(user = null, blob = null), StreamQuality.LOW, decrypt))
        assertEquals(sub, u.primary)
    }

    @Test
    fun undecryptablePasswordIsReported() {
        assertEquals(
            CameraUrls.PasswordUnreadable,
            CameraUrls.build(config(blob = "broken"), StreamQuality.HIGH, decrypt),
        )
    }

    @Test
    fun badStoredUrlIsReported() {
        val bad = config().copy(mainUrl = "http://192.0.2.10/x")
        assertEquals(CameraUrls.InvalidUrl, CameraUrls.build(bad, StreamQuality.HIGH, decrypt))
    }

    @Test
    fun toStringHidesThePassword() {
        val u = urls(CameraUrls.build(config(), StreamQuality.HIGH, decrypt))
        assertFalse(u.toString().contains("secret"))
        assertFalse(u.toString().contains("@"))
    }
}
