package com.example.keepaneyetv.camera

sealed interface RtspUrlResult {
    data class Ok(val url: RtspUrl) : RtspUrlResult
    data class Invalid(val reason: RtspUrlError) : RtspUrlResult
}

enum class RtspUrlError { NotRtsp, MissingHost, BadPort, Malformed }

/**
 * An RTSP URL split into fields. Plain Kotlin, no Android types.
 *
 * `toString()` returns [masked], so an accidental log line never shows the password.
 */
data class RtspUrl(
    val host: String,
    val port: Int = DEFAULT_PORT,
    val path: String,
    val user: String?,
    val password: String?,
) {
    /** Full URL for the player. User and password are percent-encoded. Contains the password. */
    fun toUrlString(): String {
        val info = if (user.isNullOrEmpty()) "" else {
            val pw = if (password.isNullOrEmpty()) "" else ":" + encode(password)
            encode(user) + pw + "@"
        }
        return "rtsp://$info$host:$port${urlPath()}"
    }

    /** `rtsp://host:port/path`, for logs and storage. */
    fun withoutUserInfo(): String = "rtsp://$host:$port${urlPath()}"

    /** For the UI: the password is replaced by three bullets (U+2022). */
    fun masked(): String = when {
        user.isNullOrEmpty() -> withoutUserInfo()
        password.isNullOrEmpty() -> "rtsp://$user@$host:$port${urlPath()}"
        else -> "rtsp://$user:•••@$host:$port${urlPath()}"
    }

    override fun toString(): String = masked()

    /** [path] as URL text: a `@` before the query is written `%40`, else [parse] would read user info. */
    private fun urlPath(): String {
        val queryStart = queryStart(path)
        return path.substring(0, queryStart).replace("@", "%40") + path.substring(queryStart)
    }

    companion object {
        const val DEFAULT_PORT = 554

        /**
         * Parses an RTSP URL. Own parser, because `java.net.URI` rejects a raw `@` in passwords.
         *
         * User info rule: the user info ends at the LAST `@` in the text after `rtsp://`
         * and before the first `?` (so a `@` in a query is not taken as user info). The user
         * ends at the first `:`. So a password may hold a raw `@`, `:` or `/`:
         * `rtsp://admin:p@ss/w:rd@192.168.1.10/live` gives user `admin`, password `p@ss/w:rd`,
         * host `192.168.1.10`, path `/live`. User and password are percent-decoded
         * (`p%40ss` gives `p@ss`); a `%` not followed by two hex digits stays as it is.
         * In the path before the query only `%40` is decoded (to `@`); the URL builders write it back.
         *
         * Host may be IPv4, a hostname, or IPv6 in brackets (`[fe80::1]:554`, brackets kept
         * in [host]). A missing port gives 554. A path without a leading `/` (query only)
         * gets one.
         */
        fun parse(text: String): RtspUrlResult {
            val t = text.trim()
            val schemeEnd = t.indexOf("://")
            if (schemeEnd < 0 || !t.substring(0, schemeEnd).equals("rtsp", ignoreCase = true)) {
                return invalid(RtspUrlError.NotRtsp)
            }
            val rest = t.substring(schemeEnd + 3)
            val at = rest.substring(0, queryStart(rest)).lastIndexOf('@')

            var user: String? = null
            var password: String? = null
            val hostPart: String
            if (at >= 0) {
                val info = rest.substring(0, at)
                val colon = info.indexOf(':')
                user = decode(if (colon < 0) info else info.substring(0, colon))
                password = if (colon < 0) null else decode(info.substring(colon + 1))
                hostPart = rest.substring(at + 1)
            } else {
                hostPart = rest
            }

            val pathStart = hostPart.indexOfFirst { it == '/' || it == '?' }.let { if (it < 0) hostPart.length else it }
            val hostPort = hostPart.substring(0, pathStart)
            val rawPath = hostPart.substring(pathStart)
            val path = rawPath.substring(0, queryStart(rawPath)).replace("%40", "@") + rawPath.substring(queryStart(rawPath))

            val host: String
            val portText: String?
            if (hostPort.startsWith("[")) {
                val close = hostPort.indexOf(']')
                if (close < 0) return invalid(RtspUrlError.Malformed)
                host = hostPort.substring(0, close + 1)
                val after = hostPort.substring(close + 1)
                portText = when {
                    after.isEmpty() -> null
                    after.startsWith(":") -> after.substring(1)
                    else -> return invalid(RtspUrlError.Malformed)
                }
            } else {
                val colon = hostPort.indexOf(':')
                host = if (colon < 0) hostPort else hostPort.substring(0, colon)
                portText = if (colon < 0) null else hostPort.substring(colon + 1)
            }

            val port = if (portText == null) DEFAULT_PORT else {
                if (portText.isEmpty() || !portText.all { it in '0'..'9' } || portText.length > 5) {
                    return invalid(RtspUrlError.BadPort)
                }
                portText.toInt()
            }
            return of(host, port, path, user, password)
        }

        /** Builds from separate fields. Same validation as [parse]. */
        fun of(host: String, port: Int, path: String, user: String?, password: String?): RtspUrlResult {
            val h = host.trim()
            if (h.isEmpty()) return invalid(RtspUrlError.MissingHost)
            if (port !in 1..65535) return invalid(RtspUrlError.BadPort)
            if (h.any { it.isWhitespace() || it == '@' || it == '/' || it == '?' || it == '#' }) {
                return invalid(RtspUrlError.Malformed)
            }
            if (h.startsWith("[") != h.endsWith("]")) return invalid(RtspUrlError.Malformed)
            if (!h.startsWith("[") && h.contains(':')) return invalid(RtspUrlError.Malformed)
            val p = when {
                path.isEmpty() || path.startsWith("/") -> path
                else -> "/$path"
            }
            val u = user?.takeIf { it.isNotEmpty() }
            val pw = if (u == null) null else password?.takeIf { it.isNotEmpty() }
            return RtspUrlResult.Ok(RtspUrl(h, port, p, u, pw))
        }

        /** Index of the first `?`, or the length when there is none. */
        private fun queryStart(s: String): Int = s.indexOf('?').let { if (it < 0) s.length else it }

        private fun invalid(reason: RtspUrlError) = RtspUrlResult.Invalid(reason)

        private fun isUnreserved(b: Int): Boolean =
            b in 'A'.code..'Z'.code || b in 'a'.code..'z'.code || b in '0'.code..'9'.code ||
                b == '-'.code || b == '.'.code || b == '_'.code || b == '~'.code

        private fun encode(s: String): String {
            val sb = StringBuilder()
            for (byte in s.toByteArray(Charsets.UTF_8)) {
                val b = byte.toInt() and 0xFF
                if (isUnreserved(b)) {
                    sb.append(b.toChar())
                } else {
                    sb.append('%')
                    sb.append("0123456789ABCDEF"[b shr 4])
                    sb.append("0123456789ABCDEF"[b and 0xF])
                }
            }
            return sb.toString()
        }

        private fun decode(s: String): String {
            if (!s.contains('%')) return s
            val out = java.io.ByteArrayOutputStream()
            var i = 0
            while (i < s.length) {
                val c = s[i]
                if (c == '%' && i + 2 < s.length) {
                    val h = Character.digit(s[i + 1], 16)
                    val l = Character.digit(s[i + 2], 16)
                    if (h >= 0 && l >= 0) {
                        out.write(h * 16 + l)
                        i += 3
                        continue
                    }
                }
                out.write(c.toString().toByteArray(Charsets.UTF_8))
                i++
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }
}
