package com.example.keepaneyetv.player

import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.rtsp.RtspMediaSource.RtspPlaybackException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Collections
import java.util.IdentityHashMap

/**
 * Maps a Media3 player error to a [CameraError]. Never returns or logs an exception message.
 *
 * Media3 1.11.1 sources checked (github.com/androidx/media, tag 1.11.1, libraries/):
 * - exoplayer_rtsp/.../RtspClient.java, handleRtspResponse(), lines 536-627: a 401 after the
 *   auth retry, and any other non-200 status (404 too), is reported as
 *   `RtspMediaSource.RtspPlaybackException(RtspMessageUtil.toMethodString(method) + " " + status)`,
 *   so the message is "<METHOD> <status>", e.g. "DESCRIBE 401".
 * - exoplayer_rtsp/.../RtspMediaSource.java, line 204: `RtspPlaybackException extends IOException`.
 * - common/.../PlaybackException.java, lines 116-338: the ERROR_CODE_* names used below.
 *
 * Media3 1.12.0-beta01: same message, checked in the bytecode of RtspClient$MessageListener.
 *
 * The status is only readable from that message. We parse it here and never expose it.
 * 401 is a wrong password, 404 a wrong path; any other 4xx (403, 406, ...) is [CameraError.Refused]:
 * some cameras answer a wrong password with 406.
 */
object PlayerErrorMapper {
    private val RTSP_STATUS = Regex("""^[A-Z_]+ (\d{3})$""")

    fun map(errorCode: Int?, cause: Throwable?): CameraError {
        val seen: MutableSet<Throwable> = Collections.newSetFromMap(IdentityHashMap())
        var t = cause
        while (t != null && seen.add(t)) {
            fromThrowable(t)?.let { return it }
            t = t.cause
        }
        return fromCode(errorCode)
    }

    @OptIn(UnstableApi::class) // RtspPlaybackException is @UnstableApi.
    private fun fromThrowable(t: Throwable): CameraError? = when {
        t is RtspPlaybackException -> rtspStatus(t.message)
        t is ConnectException || t is UnknownHostException || t is NoRouteToHostException ||
            t is SocketTimeoutException -> CameraError.Unreachable
        else -> null
    }

    private fun rtspStatus(message: String?): CameraError? {
        val status = message?.let { RTSP_STATUS.matchEntire(it) }?.groupValues?.get(1)?.toInt()
        return when (status) {
            401 -> CameraError.WrongCredentials
            404 -> CameraError.NotFound
            in 400..499 -> CameraError.Refused
            else -> null
        }
    }

    private fun fromCode(code: Int?): CameraError = when (code) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> CameraError.Unreachable
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED -> CameraError.UnsupportedFormat
        else -> CameraError.Unknown
    }
}
