package com.example.keepaneyetv.camera

import java.security.MessageDigest
import java.util.Base64

/** One `WWW-Authenticate` challenge. [scheme] is `Digest` or `Basic` as sent by the camera. */
data class AuthChallenge(
    val scheme: String,
    val realm: String?,
    val nonce: String?,
    val opaque: String?,
    val qop: String?,
    val algorithm: String?,
)

/**
 * RTSP authentication headers: RFC 2617 Digest (MD5 only, with and without `qop=auth`) and Basic.
 * Plain Kotlin. The returned headers contain secrets: never log them.
 */
object RtspDigest {

    /** Parses one `WWW-Authenticate` value, e.g. `Digest realm="cam", nonce="abc", qop="auth"`. */
    fun parseChallenge(header: String): AuthChallenge? {
        val text = header.trim()
        val space = text.indexOf(' ')
        val scheme = (if (space < 0) text else text.substring(0, space)).trim()
        if (scheme.isEmpty()) return null
        val params = if (space < 0) emptyMap() else parseParams(text.substring(space + 1))
        return AuthChallenge(
            scheme = scheme,
            realm = params["realm"],
            nonce = params["nonce"],
            opaque = params["opaque"],
            qop = params["qop"],
            algorithm = params["algorithm"],
        )
    }

    /** `Basic base64(user:password)`. */
    fun basicHeader(user: String, password: String): String =
        "Basic " + Base64.getEncoder().encodeToString("$user:$password".toByteArray(Charsets.UTF_8))

    /** The Digest `response` value (RFC 2617 3.2.2.1). Without [qop] the RFC 2069 form is used. */
    fun response(
        user: String,
        password: String,
        realm: String,
        nonce: String,
        method: String,
        uri: String,
        qop: String? = null,
        nc: String = "00000001",
        cnonce: String = "",
    ): String {
        val ha1 = md5("$user:$realm:$password")
        val ha2 = md5("$method:$uri")
        return if (qop == null) md5("$ha1:$nonce:$ha2") else md5("$ha1:$nonce:$nc:$cnonce:$qop:$ha2")
    }

    /**
     * The `Authorization` value for a Digest challenge, or null when the challenge has no realm or
     * nonce, uses another algorithm than MD5, or offers a qop without `auth`.
     */
    fun digestHeader(
        challenge: AuthChallenge,
        user: String,
        password: String,
        method: String,
        uri: String,
        cnonce: String,
        nc: String = "00000001",
    ): String? {
        val realm = challenge.realm ?: return null
        val nonce = challenge.nonce ?: return null
        val algorithm = challenge.algorithm
        if (algorithm != null && !algorithm.equals("MD5", ignoreCase = true)) return null
        val qop = challenge.qop?.let { offered ->
            if (offered.split(',').none { it.trim().equals("auth", ignoreCase = true) }) return null
            "auth"
        }
        val resp = response(user, password, realm, nonce, method, uri, qop, nc, cnonce)
        val sb = StringBuilder("Digest ")
        sb.append("username=\"").append(user).append("\", ")
        sb.append("realm=\"").append(realm).append("\", ")
        sb.append("nonce=\"").append(nonce).append("\", ")
        sb.append("uri=\"").append(uri).append("\", ")
        sb.append("response=\"").append(resp).append('"')
        if (algorithm != null) sb.append(", algorithm=").append(algorithm)
        if (challenge.opaque != null) sb.append(", opaque=\"").append(challenge.opaque).append('"')
        if (qop != null) sb.append(", qop=").append(qop).append(", nc=").append(nc).append(", cnonce=\"").append(cnonce).append('"')
        return sb.toString()
    }

    fun md5(s: String): String =
        MessageDigest.getInstance("MD5").digest(s.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    /** `key=value` pairs separated by commas; values may be quoted (commas inside quotes are kept). */
    private fun parseParams(s: String): Map<String, String> {
        val out = mutableMapOf<String, String>()
        var i = 0
        while (i < s.length) {
            while (i < s.length && (s[i] == ',' || s[i].isWhitespace())) i++
            val eq = s.indexOf('=', i)
            if (eq < 0) break
            val key = s.substring(i, eq).trim().lowercase()
            i = eq + 1
            while (i < s.length && s[i].isWhitespace()) i++
            val value: String
            if (i < s.length && s[i] == '"') {
                val sb = StringBuilder()
                i++
                while (i < s.length && s[i] != '"') {
                    if (s[i] == '\\' && i + 1 < s.length) i++
                    sb.append(s[i])
                    i++
                }
                i++
                value = sb.toString()
            } else {
                val end = s.indexOf(',', i).let { if (it < 0) s.length else it }
                value = s.substring(i, end).trim()
                i = end
            }
            out[key] = value
        }
        return out
    }
}
