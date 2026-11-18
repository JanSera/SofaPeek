package com.example.keepaneyetv.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.SocketTimeoutException

class RtspProbeTest {
    private class FakeConnection(responses: String) : RtspConnection {
        override val input: InputStream = ByteArrayInputStream(responses.toByteArray())
        val sent = ByteArrayOutputStream()
        override val output: OutputStream = sent
        var closed = false
        override fun close() { closed = true }
    }

    private val logs = mutableListOf<String>()

    private fun probe(conn: RtspConnection) =
        RtspProbe(connect = { _, _, _ -> conn }, log = { logs += it }, cnonce = { "c0ffee" })

    private fun response(status: String, headers: List<String> = emptyList(), body: String = ""): String {
        val sb = StringBuilder("RTSP/1.0 $status\r\nCSeq: 1\r\n")
        headers.forEach { sb.append(it).append("\r\n") }
        if (body.isNotEmpty()) sb.append("Content-Type: application/sdp\r\nContent-Length: ${body.toByteArray().size}\r\n")
        sb.append("\r\n").append(body)
        return sb.toString()
    }

    private fun sdp(codec: String) = "v=0\r\no=- 0 0 IN IP4 0.0.0.0\r\ns=Session\r\nt=0 0\r\n" +
        "m=video 0 RTP/AVP 96\r\na=rtpmap:96 $codec/90000\r\na=control:track1\r\n" +
        "m=audio 0 RTP/AVP 97\r\na=rtpmap:97 MPEG4-GENERIC/16000/1\r\n"

    @Test
    fun found200WithH264() {
        val conn = FakeConnection(response("200 OK", body = sdp("H264")))
        val r = probe(conn).describe("10.0.0.5", 554, "/stream1", "admin", "pw")
        assertEquals(ProbeResult.Found(listOf("H264")), r)
        val req = conn.sent.toString()
        assertTrue(req.startsWith("DESCRIBE rtsp://10.0.0.5:554/stream1 RTSP/1.0\r\n"))
        assertTrue(req.contains("CSeq: 1\r\n"))
        assertTrue(req.contains("Accept: application/sdp\r\n"))
        assertFalse(req.contains("Authorization"))
        assertTrue(conn.closed)
    }

    @Test
    fun found200WithH265() {
        val conn = FakeConnection(response("200 OK", body = sdp("H265")))
        assertEquals(ProbeResult.Found(listOf("H265")), probe(conn).describe("10.0.0.5", 554, "stream1", "admin", "pw"))
    }

    @Test
    fun digest401Then200() {
        val challenge = "WWW-Authenticate: Digest realm=\"cam\", nonce=\"n1\""
        val conn = FakeConnection(
            response("401 Unauthorized", listOf("WWW-Authenticate: Basic realm=\"cam\"", challenge)) +
                response("200 OK", body = sdp("H264")),
        )
        val r = probe(conn).describe("10.0.0.5", 554, "/stream1", "admin", "pw")
        assertEquals(ProbeResult.Found(listOf("H264")), r)
        val req = conn.sent.toString()
        val second = req.substring(req.indexOf("DESCRIBE", 1))
        assertTrue(second.startsWith("DESCRIBE rtsp://10.0.0.5:554/stream1 RTSP/1.0\r\n"))
        assertTrue(second.contains("CSeq: 2\r\n"))
        // MD5(MD5(admin:cam:pw):n1:MD5(DESCRIBE:rtsp://10.0.0.5:554/stream1)).
        assertTrue(second.contains("Authorization: Digest username=\"admin\""))
        assertTrue(second.contains("response=\"67e6d04f3a2470dfdd81fa9e75e17493\""))
    }

    @Test
    fun basic401Then200() {
        val conn = FakeConnection(
            response("401 Unauthorized", listOf("WWW-Authenticate: Basic realm=\"cam\"")) +
                response("200 OK", body = sdp("H264")),
        )
        assertEquals(ProbeResult.Found(listOf("H264")), probe(conn).describe("10.0.0.5", 554, "/s", "admin", "pw"))
        assertTrue(conn.sent.toString().contains("Authorization: Basic YWRtaW46cHc=\r\n"))
    }

    @Test
    fun twice401IsUnauthorized() {
        val challenge = listOf("WWW-Authenticate: Digest realm=\"cam\", nonce=\"n1\"")
        val conn = FakeConnection(response("401 Unauthorized", challenge) + response("401 Unauthorized", challenge))
        assertEquals(ProbeResult.Unauthorized, probe(conn).describe("10.0.0.5", 554, "/stream1", "admin", "wrong"))
        assertEquals(2, Regex("DESCRIBE ").findAll(conn.sent.toString()).count())
    }

    @Test
    fun refusalAfterAuthRetryIsUnauthorized() {
        val challenge = listOf("WWW-Authenticate: Digest realm=\"cam\", nonce=\"n1\"")
        for (status in listOf("406 Not Acceptable", "403 Forbidden", "400 Bad Request")) {
            val conn = FakeConnection(response("401 Unauthorized", challenge) + response(status))
            assertEquals(status, ProbeResult.Unauthorized, probe(conn).describe("10.0.0.5", 554, "/stream1", "admin", "wrong"))
        }
    }

    @Test
    fun notFoundAfterAuthRetryStaysNotFound() {
        val challenge = listOf("WWW-Authenticate: Digest realm=\"cam\", nonce=\"n1\"")
        val conn = FakeConnection(response("401 Unauthorized", challenge) + response("404 Not Found"))
        assertEquals(ProbeResult.NotFound, probe(conn).describe("10.0.0.5", 554, "/x", "admin", "pw"))
    }

    @Test
    fun notFound404AndOther4xx() {
        assertEquals(ProbeResult.NotFound, probe(FakeConnection(response("404 Not Found"))).describe("h", 554, "/x", "u", "p"))
        assertEquals(ProbeResult.NotFound, probe(FakeConnection(response("406 Not Acceptable"))).describe("h", 554, "/x", "u", "p"))
        assertEquals(ProbeResult.Error(500), probe(FakeConnection(response("500 Internal Server Error"))).describe("h", 554, "/x", "u", "p"))
    }

    @Test
    fun status454IsNotFoundAlsoAfterAuthRetry() {
        assertEquals(ProbeResult.NotFound, probe(FakeConnection(response("454 Session Not Found"))).describe("h", 554, "/x", "u", "p"))
        val challenge = listOf("WWW-Authenticate: Digest realm=\"cam\", nonce=\"n1\"")
        val conn = FakeConnection(response("401 Unauthorized", challenge) + response("454 Session Not Found"))
        assertEquals(ProbeResult.NotFound, probe(conn).describe("h", 554, "/x", "admin", "pw"))
    }

    @Test
    fun reconnectsOnceWhenCameraClosesAfter401() {
        val challenge = listOf("WWW-Authenticate: Digest realm=\"cam\", nonce=\"n1\"")
        // The first connection ends after the 401 (EOF on the next read).
        val first = FakeConnection(response("401 Unauthorized", challenge))
        val second = FakeConnection(response("200 OK", body = sdp("H264")))
        val conns = ArrayDeque(listOf(first, second))
        var connects = 0
        val p = RtspProbe(connect = { _, _, _ -> connects++; conns.removeFirst() }, log = { logs += it }, cnonce = { "c0ffee" })
        assertEquals(ProbeResult.Found(listOf("H264")), p.describe("10.0.0.5", 554, "/stream1", "admin", "pw"))
        assertEquals(2, connects)
        val retry = second.sent.toString()
        assertTrue(retry.startsWith("DESCRIBE rtsp://10.0.0.5:554/stream1 RTSP/1.0\r\n"))
        assertTrue(retry.contains("CSeq: 2\r\n"))
        assertTrue(retry.contains("response=\"67e6d04f3a2470dfdd81fa9e75e17493\""))
        assertTrue(first.closed && second.closed)
        assertTrue(logs.none { it.contains("pw") || it.contains("Authorization") || it.contains("@") })
    }

    @Test
    fun secondCloseAfterReconnectIsUnreachable() {
        val challenge = listOf("WWW-Authenticate: Digest realm=\"cam\", nonce=\"n1\"")
        var connects = 0
        // Both connections close: the first after the 401, the new one at once. No third connect.
        val p = RtspProbe(connect = { _, _, _ -> FakeConnection(if (connects++ == 0) response("401 Unauthorized", challenge) else "") })
        assertEquals(ProbeResult.Unreachable, p.describe("10.0.0.5", 554, "/stream1", "admin", "pw"))
        assertEquals(2, connects)
    }

    @Test
    fun readTimeoutAfter401DoesNotReconnect() {
        val challenge = response("401 Unauthorized", listOf("WWW-Authenticate: Digest realm=\"cam\", nonce=\"n1\""))
        var connects = 0
        val conn = object : RtspConnection {
            private val head = ByteArrayInputStream(challenge.toByteArray())
            override val input: InputStream = object : InputStream() {
                override fun read(): Int = head.read().takeIf { it >= 0 } ?: throw SocketTimeoutException()
            }
            override val output: OutputStream = ByteArrayOutputStream()
            override fun close() {}
        }
        val p = RtspProbe(connect = { _, _, _ -> connects++; conn })
        assertEquals(ProbeResult.Unreachable, p.describe("10.0.0.5", 554, "/stream1", "admin", "pw"))
        assertEquals(1, connects)
    }

    @Test
    fun readTimeoutIsUnreachable() {
        val conn = object : RtspConnection {
            override val input: InputStream = object : InputStream() {
                override fun read(): Int = throw SocketTimeoutException()
            }
            override val output: OutputStream = ByteArrayOutputStream()
            override fun close() {}
        }
        assertEquals(ProbeResult.Unreachable, probe(conn).describe("10.0.0.5", 554, "/stream1", "admin", "pw"))
    }

    @Test
    fun connectFailureIsUnreachable() {
        val p = RtspProbe(connect = { _, _, _ -> throw IOException("refused") }, log = { logs += it })
        assertEquals(ProbeResult.Unreachable, p.describe("10.0.0.5", 554, "/stream1", "admin", "pw"))
    }

    @Test
    fun logsOnlyHostPortPathAndStatus() {
        val challenge = "WWW-Authenticate: Digest realm=\"cam\", nonce=\"n1\""
        val conn = FakeConnection(response("401 Unauthorized", listOf(challenge)) + response("200 OK", body = sdp("H264")))
        probe(conn).describe("10.0.0.5", 554, "/stream1", "admin", "secretpw")
        assertEquals(listOf("probe 10.0.0.5:554 /stream1 status=200"), logs)
        assertTrue(logs.none { it.contains("secretpw") || it.contains("Authorization") || it.contains("@") })
    }
}
