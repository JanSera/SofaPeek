package com.example.keepaneyetv.camera

import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ProtocolException
import java.net.Socket
import java.net.SocketTimeoutException
import java.security.SecureRandom

sealed interface ProbeResult {
    /** 200 with an SDP. [codecs] are the encoding names of the video `a=rtpmap` lines, e.g. `H264`. */
    data class Found(val codecs: List<String>) : ProbeResult
    /** 401 twice, or 401 then another 4xx except 404 and 454 (the camera refused the credentials). */
    data object Unauthorized : ProbeResult
    /** 404 or 454 (also after the auth retry), and the other 4xx answers when no auth retry was made. */
    data object NotFound : ProbeResult
    /** Connect or read failure, timeout, or an answer that is not RTSP. */
    data object Unreachable : ProbeResult
    data class Error(val status: Int) : ProbeResult
}

/** A TCP connection for one probe. Reads time out after the timeout given to the connect function. */
interface RtspConnection : Closeable {
    val input: InputStream
    val output: OutputStream
}

/**
 * Sends one RTSP DESCRIBE to see whether a stream path exists (M3-T5b). Plain Kotlin.
 * On 401 it retries once on the same connection with Digest (preferred) or Basic; when the camera
 * closed that connection, it reconnects once for the retry. A 401 or any other 4xx except 404 and
 * 454 after that retry is `Unauthorized`. Some cameras answer 454 for an unknown path.
 * The request URI never has user info. [log] gets only host:port, the path and the status code;
 * never the request, the Authorization header or the password.
 */
class RtspProbe(
    private val connect: (host: String, port: Int, timeoutMs: Int) -> RtspConnection = ::socketConnection,
    private val log: (String) -> Unit = {},
    private val cnonce: () -> String = ::randomCnonce,
) {
    fun describe(host: String, port: Int, path: String, user: String?, password: String?, timeoutMs: Int = 2000): ProbeResult {
        val p = if (path.startsWith("/")) path else "/$path"
        val uri = "rtsp://$host:$port$p"
        val where = "$host:$port $p"
        return try {
            connect(host, port, timeoutMs).use { conn ->
                var resp = exchange(conn, uri, 1, null)
                val retried = resp.status == 401
                if (retried) {
                    val auth = authorization(resp, uri, user, password)
                    if (auth == null) {
                        log("probe $where status=401 no usable auth")
                        return ProbeResult.Unauthorized
                    }
                    resp = try {
                        exchange(conn, uri, 2, auth)
                    } catch (e: SocketTimeoutException) {
                        throw e
                    } catch (e: IOException) {
                        // The camera closed the connection after the 401: send the authorized request on a new one.
                        log("probe $where reconnect after 401")
                        connect(host, port, timeoutMs).use { exchange(it, uri, 2, auth) }
                    }
                }
                log("probe $where status=${resp.status}")
                when (resp.status) {
                    200 -> ProbeResult.Found(videoCodecs(resp.body))
                    401 -> ProbeResult.Unauthorized
                    404, 454 -> ProbeResult.NotFound
                    // After the auth retry, a refusal (403, 406, ...) means the credentials were refused.
                    in 400..499 -> if (retried) ProbeResult.Unauthorized else ProbeResult.NotFound
                    else -> ProbeResult.Error(resp.status)
                }
            }
        } catch (e: IOException) {
            // Never log the exception message.
            log("probe $where unreachable")
            ProbeResult.Unreachable
        }
    }

    private class Response(val status: Int, val headers: List<Pair<String, String>>, val body: String) {
        fun all(name: String): List<String> = headers.filter { it.first.equals(name, ignoreCase = true) }.map { it.second }
    }

    private fun exchange(conn: RtspConnection, uri: String, cseq: Int, auth: String?): Response {
        val req = StringBuilder()
            .append("DESCRIBE ").append(uri).append(" RTSP/1.0\r\n")
            .append("CSeq: ").append(cseq).append("\r\n")
            .append("Accept: application/sdp\r\n")
        if (auth != null) req.append("Authorization: ").append(auth).append("\r\n")
        req.append("\r\n")
        conn.output.write(req.toString().toByteArray(Charsets.UTF_8))
        conn.output.flush()
        return readResponse(conn.input)
    }

    private fun authorization(resp: Response, uri: String, user: String?, password: String?): String? {
        if (user.isNullOrEmpty()) return null
        val pw = password ?: ""
        val challenges = resp.all("WWW-Authenticate").mapNotNull { RtspDigest.parseChallenge(it) }
        challenges.filter { it.scheme.equals("Digest", ignoreCase = true) }.forEach { c ->
            RtspDigest.digestHeader(c, user, pw, "DESCRIBE", uri, cnonce())?.let { return it }
        }
        if (challenges.any { it.scheme.equals("Basic", ignoreCase = true) }) return RtspDigest.basicHeader(user, pw)
        return null
    }

    private fun readResponse(input: InputStream): Response {
        val head = readHead(input)
        val lines = head.split("\r\n", "\n").filter { it.isNotEmpty() }
        val statusLine = lines.firstOrNull() ?: throw ProtocolException("empty")
        val parts = statusLine.split(' ')
        if (parts.size < 2 || !parts[0].startsWith("RTSP/")) throw ProtocolException("not rtsp")
        val status = parts[1].toIntOrNull() ?: throw ProtocolException("bad status")
        val headers = lines.drop(1).mapNotNull { line ->
            val colon = line.indexOf(':')
            if (colon <= 0) null else line.substring(0, colon).trim() to line.substring(colon + 1).trim()
        }
        val length = headers.firstOrNull { it.first.equals("Content-Length", ignoreCase = true) }
            ?.second?.toIntOrNull()?.coerceIn(0, MAX_BODY) ?: 0
        val body = ByteArray(length)
        var read = 0
        while (read < length) {
            val n = input.read(body, read, length - read)
            if (n < 0) throw IOException("eof")
            read += n
        }
        return Response(status, headers, String(body, Charsets.UTF_8))
    }

    /** Reads up to and including the empty line after the headers. */
    private fun readHead(input: InputStream): String {
        val buf = ByteArrayOutputStream()
        var last4 = 0
        while (true) {
            val b = input.read()
            if (b < 0) throw IOException("eof")
            buf.write(b)
            last4 = (last4 shl 8) or b
            if (last4 == CRLFCRLF || (last4 and 0xFFFF) == LFLF) break
            if (buf.size() > MAX_HEAD) throw ProtocolException("head too long")
        }
        return buf.toString(Charsets.UTF_8.name())
    }

    companion object {
        private const val MAX_HEAD = 16 * 1024
        private const val MAX_BODY = 64 * 1024
        private const val CRLFCRLF = 0x0D0A0D0A
        private const val LFLF = 0x0A0A

        /** Encoding names of the `a=rtpmap` lines in the video media sections of an SDP. */
        fun videoCodecs(sdp: String): List<String> {
            val out = mutableListOf<String>()
            var video = false
            for (raw in sdp.lines()) {
                val line = raw.trim()
                if (line.startsWith("m=")) video = line.startsWith("m=video")
                if (video && line.startsWith("a=rtpmap:")) {
                    val enc = line.substringAfter(' ', "").substringBefore('/').trim().uppercase()
                    if (enc.isNotEmpty() && enc !in out) out += enc
                }
            }
            return out
        }

        private fun socketConnection(host: String, port: Int, timeoutMs: Int): RtspConnection {
            val socket = Socket()
            try {
                socket.connect(InetSocketAddress(host.removePrefix("[").removeSuffix("]"), port), timeoutMs)
                socket.soTimeout = timeoutMs
            } catch (e: IOException) {
                socket.close()
                throw e
            }
            return object : RtspConnection {
                override val input: InputStream = socket.getInputStream()
                override val output: OutputStream = socket.getOutputStream()
                override fun close() = socket.close()
            }
        }

        private fun randomCnonce(): String {
            val bytes = ByteArray(8)
            SecureRandom().nextBytes(bytes)
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
