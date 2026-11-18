package com.example.keepaneyetv.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RtspDigestTest {
    // RFC 2617 section 3.5.
    private val rfcHeader = "Digest realm=\"testrealm@host.com\", qop=\"auth,auth-int\", " +
        "nonce=\"dcd98b7102dd2f0e8b11d0f600bfb0c093\", opaque=\"5ccc069c403ebaf9f0171e9517f40e41\""

    @Test
    fun parsesRfcChallenge() {
        val c = RtspDigest.parseChallenge(rfcHeader)!!
        assertEquals("Digest", c.scheme)
        assertEquals("testrealm@host.com", c.realm)
        assertEquals("dcd98b7102dd2f0e8b11d0f600bfb0c093", c.nonce)
        assertEquals("5ccc069c403ebaf9f0171e9517f40e41", c.opaque)
        assertEquals("auth,auth-int", c.qop)
        assertNull(c.algorithm)
    }

    @Test
    fun rfc2617Section35Response() {
        val r = RtspDigest.response(
            user = "Mufasa",
            password = "Circle Of Life",
            realm = "testrealm@host.com",
            nonce = "dcd98b7102dd2f0e8b11d0f600bfb0c093",
            method = "GET",
            uri = "/dir/index.html",
            qop = "auth",
            nc = "00000001",
            cnonce = "0a4f113b",
        )
        assertEquals("6629fae49393a05397450978507c4ef1", r)
    }

    @Test
    fun rfc2617HeaderWithQopAuth() {
        val c = RtspDigest.parseChallenge(rfcHeader)!!
        val h = RtspDigest.digestHeader(c, "Mufasa", "Circle Of Life", "GET", "/dir/index.html", "0a4f113b")!!
        assertTrue(h.startsWith("Digest username=\"Mufasa\""))
        assertTrue(h.contains("response=\"6629fae49393a05397450978507c4ef1\""))
        assertTrue(h.contains("qop=auth, nc=00000001, cnonce=\"0a4f113b\""))
        assertTrue(h.contains("opaque=\"5ccc069c403ebaf9f0171e9517f40e41\""))
        assertTrue(h.contains("uri=\"/dir/index.html\""))
    }

    @Test
    fun responseWithoutQop() {
        // MD5(HA1:nonce:HA2) with the RFC 2617 section 3.5 values.
        val r = RtspDigest.response(
            "Mufasa", "Circle Of Life", "testrealm@host.com",
            "dcd98b7102dd2f0e8b11d0f600bfb0c093", "GET", "/dir/index.html",
        )
        assertEquals("670fd8c2df070c60b045671b8b24ff02", r)
    }

    @Test
    fun onlyMd5() {
        val c = RtspDigest.parseChallenge("Digest realm=\"cam\", nonce=\"n\", algorithm=SHA-256")!!
        assertNull(RtspDigest.digestHeader(c, "u", "p", "DESCRIBE", "rtsp://h/p", "c"))
        val md5 = RtspDigest.parseChallenge("Digest realm=\"cam\", nonce=\"n\", algorithm=MD5")!!
        assertTrue(RtspDigest.digestHeader(md5, "u", "p", "DESCRIBE", "rtsp://h/p", "c")!!.contains("algorithm=MD5"))
    }

    @Test
    fun basicHeader() {
        // RFC 2617 section 2 example.
        assertEquals("Basic QWxhZGRpbjpvcGVuIHNlc2FtZQ==", RtspDigest.basicHeader("Aladdin", "open sesame"))
        val c = RtspDigest.parseChallenge("Basic realm=\"cam\"")!!
        assertEquals("Basic", c.scheme)
        assertEquals("cam", c.realm)
    }
}
