package com.example.keepaneyetv.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RtspUrlTest {
    private fun ok(text: String): RtspUrl {
        val r = RtspUrl.parse(text)
        assertTrue("expected Ok for input, got $r", r is RtspUrlResult.Ok)
        return (r as RtspUrlResult.Ok).url
    }

    private fun err(text: String): RtspUrlError {
        val r = RtspUrl.parse(text)
        assertTrue("expected Invalid, got $r", r is RtspUrlResult.Invalid)
        return (r as RtspUrlResult.Invalid).reason
    }

    @Test
    fun passwordWithSpecialCharsRoundTrips() {
        for (pw in listOf("p@ss", "p:ss", "p/ss", "p%ss", "p#ss", "p?ss", "p ss", "@:/%#? žluťoučký")) {
            val url = RtspUrl("cam.local", 8554, "/live", "us er", pw)
            val back = ok(url.toUrlString())
            assertEquals(url, back)
        }
    }

    @Test
    fun alreadyEncodedInputIsDecoded() {
        val url = ok("rtsp://admin:p%40ss@192.168.1.10/live")
        assertEquals("p@ss", url.password)
    }

    @Test
    fun rawSpecialsInPassword() {
        val url = ok("rtsp://admin:p@ss/w:rd@192.168.1.10/live")
        assertEquals("admin", url.user)
        assertEquals("p@ss/w:rd", url.password)
        assertEquals("192.168.1.10", url.host)
        assertEquals(554, url.port)
        assertEquals("/live", url.path)
    }

    @Test
    fun atSignInQueryIsNotUserInfo() {
        val url = ok("rtsp://192.168.1.10/live?mail=a@b")
        assertNull(url.user)
        assertEquals("192.168.1.10", url.host)
        assertEquals("/live?mail=a@b", url.path)
    }

    @Test
    fun ipv4WithPortAndQuery() {
        val url = ok("rtsp://10.0.0.5:8554/stream?ch=1")
        assertEquals(RtspUrl("10.0.0.5", 8554, "/stream?ch=1", null, null), url)
    }

    @Test
    fun hostnameAndCaseInsensitiveScheme() {
        val url = ok("  RTSP://Camera.local/x  ")
        assertEquals("Camera.local", url.host)
        assertEquals("/x", url.path)
    }

    @Test
    fun missingPortIs554AndEmptyPathAllowed() {
        val url = ok("rtsp://192.168.1.10")
        assertEquals(554, url.port)
        assertEquals("", url.path)
        assertEquals("rtsp://192.168.1.10:554", url.toUrlString())
    }

    @Test
    fun badPorts() {
        assertEquals(RtspUrlError.BadPort, err("rtsp://h:0/x"))
        assertEquals(RtspUrlError.BadPort, err("rtsp://h:65536/x"))
        assertEquals(RtspUrlError.BadPort, err("rtsp://h:abc/x"))
        assertEquals(RtspUrlError.BadPort, err("rtsp://h:/x"))
    }

    @Test
    fun notRtsp() {
        assertEquals(RtspUrlError.NotRtsp, err("http://h/x"))
        assertEquals(RtspUrlError.NotRtsp, err("192.168.1.10/x"))
    }

    @Test
    fun missingHost() {
        assertEquals(RtspUrlError.MissingHost, err("rtsp://"))
        assertEquals(RtspUrlError.MissingHost, err("rtsp:///live"))
        assertEquals(RtspUrlError.MissingHost, err("rtsp://admin:pw@/live"))
    }

    @Test
    fun noCredentials() {
        val url = ok("rtsp://h:554/x")
        assertNull(url.user)
        assertNull(url.password)
        assertEquals("rtsp://h:554/x", url.toUrlString())
        assertEquals("rtsp://h:554/x", url.masked())
        assertEquals("rtsp://h:554/x", url.withoutUserInfo())
    }

    @Test
    fun userWithoutPassword() {
        val url = ok("rtsp://admin@h/x")
        assertEquals("admin", url.user)
        assertNull(url.password)
        assertEquals("rtsp://admin@h:554/x", url.toUrlString())
        assertEquals("rtsp://admin@h:554/x", url.masked())
    }

    @Test
    fun maskedAndToStringNeverShowPassword() {
        val url = RtspUrl("h", 554, "/x", "admin", "s3cr@t")
        assertEquals("rtsp://admin:\u2022\u2022\u2022@h:554/x", url.masked())
        assertEquals(url.masked(), url.toString())
        assertFalse(url.masked().contains("s3cr"))
        assertFalse(url.toString().contains("s3cr"))
        assertFalse(url.withoutUserInfo().contains("s3cr"))
        assertEquals("rtsp://h:554/x", url.withoutUserInfo())
    }

    @Test
    fun toUrlStringEncodesEverythingButUnreserved() {
        val url = RtspUrl("h", 554, "/x", "a-b.c_d~e", "p@:/ž")
        assertEquals("rtsp://a-b.c_d~e:p%40%3A%2F%C5%BE@h:554/x", url.toUrlString())
    }

    @Test
    fun ofValidates() {
        assertTrue(RtspUrl.of("h", 554, "/x", null, null) is RtspUrlResult.Ok)
        assertEquals(RtspUrlResult.Invalid(RtspUrlError.MissingHost), RtspUrl.of(" ", 554, "/x", null, null))
        assertEquals(RtspUrlResult.Invalid(RtspUrlError.BadPort), RtspUrl.of("h", 0, "/x", null, null))
        assertEquals(RtspUrlResult.Invalid(RtspUrlError.BadPort), RtspUrl.of("h", 65536, "/x", null, null))
        val url = (RtspUrl.of("h", 554, "x", "", "pw") as RtspUrlResult.Ok).url
        assertEquals("/x", url.path)
        assertNull(url.user)
        assertNull(url.password)
    }

    @Test
    fun ipv6InBrackets() {
        val url = ok("rtsp://[fe80::1]:8554/x")
        assertEquals("[fe80::1]", url.host)
        assertEquals(8554, url.port)
        assertEquals("rtsp://[fe80::1]:8554/x", url.toUrlString())
        assertEquals(554, ok("rtsp://[fe80::1]/x").port)
    }

    @Test
    fun malformed() {
        assertEquals(RtspUrlError.Malformed, err("rtsp://[fe80::1/x"))
        assertEquals(RtspUrlError.Malformed, err("rtsp://ho st/x"))
    }
}
