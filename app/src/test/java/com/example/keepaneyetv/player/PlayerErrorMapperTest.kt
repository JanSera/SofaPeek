package com.example.keepaneyetv.player

import androidx.media3.common.PlaybackException
import androidx.media3.exoplayer.rtsp.RtspMediaSource.RtspPlaybackException
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerErrorMapperTest {
    private val ioUnspecified = PlaybackException.ERROR_CODE_IO_UNSPECIFIED

    @Test fun rtsp401IsWrongCredentials() =
        assertEquals(CameraError.WrongCredentials,
            PlayerErrorMapper.map(ioUnspecified, RtspPlaybackException("DESCRIBE 401")))

    @Test fun rtsp404IsNotFound() =
        assertEquals(CameraError.NotFound,
            PlayerErrorMapper.map(ioUnspecified, RtspPlaybackException("DESCRIBE 404")))

    @Test fun rtsp403IsRefused() =
        assertEquals(CameraError.Refused,
            PlayerErrorMapper.map(ioUnspecified, RtspPlaybackException("DESCRIBE 403")))

    @Test fun rtsp406IsRefused() =
        assertEquals(CameraError.Refused,
            PlayerErrorMapper.map(ioUnspecified, RtspPlaybackException("DESCRIBE 406")))

    @Test fun rtsp400IsRefused() =
        assertEquals(CameraError.Refused,
            PlayerErrorMapper.map(ioUnspecified, RtspPlaybackException("SETUP 400")))

    @Test fun rtspOtherStatusIsUnknown() =
        assertEquals(CameraError.Unknown,
            PlayerErrorMapper.map(ioUnspecified, RtspPlaybackException("SETUP 500")))

    @Test fun connectException() =
        assertEquals(CameraError.Unreachable, PlayerErrorMapper.map(ioUnspecified, ConnectException("x")))

    @Test fun unknownHost() =
        assertEquals(CameraError.Unreachable, PlayerErrorMapper.map(ioUnspecified, UnknownHostException("x")))

    @Test fun noRouteToHost() =
        assertEquals(CameraError.Unreachable, PlayerErrorMapper.map(ioUnspecified, NoRouteToHostException("x")))

    @Test fun socketTimeout() =
        assertEquals(CameraError.Unreachable, PlayerErrorMapper.map(ioUnspecified, SocketTimeoutException("x")))

    @Test fun networkConnectionFailedCode() =
        assertEquals(CameraError.Unreachable,
            PlayerErrorMapper.map(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, null))

    @Test fun networkConnectionTimeoutCode() =
        assertEquals(CameraError.Unreachable,
            PlayerErrorMapper.map(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT, null))

    @Test fun decoderInitFailedCode() =
        assertEquals(CameraError.UnsupportedFormat,
            PlayerErrorMapper.map(PlaybackException.ERROR_CODE_DECODER_INIT_FAILED, null))

    @Test fun formatUnsupportedCode() =
        assertEquals(CameraError.UnsupportedFormat,
            PlayerErrorMapper.map(PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED, null))

    @Test fun unknownCodeAndNoCause() =
        assertEquals(CameraError.Unknown, PlayerErrorMapper.map(PlaybackException.ERROR_CODE_UNSPECIFIED, null))

    @Test fun nullCodeAndNullCause() =
        assertEquals(CameraError.Unknown, PlayerErrorMapper.map(null, null))

    @Test fun nestedCauseChain() {
        val e = IOException("a", RuntimeException("b", IllegalStateException("c", RtspPlaybackException("PLAY 401"))))
        assertEquals(CameraError.WrongCredentials, PlayerErrorMapper.map(ioUnspecified, e))
    }

    @Test fun nestedNetworkCause() {
        val e = RuntimeException("a", IOException("b", SocketTimeoutException("c")))
        assertEquals(CameraError.Unreachable, PlayerErrorMapper.map(ioUnspecified, e))
    }

    @Test fun cyclicChainTerminates() {
        val a = IOException("a")
        val b = IOException("b", a)
        a.initCause(b)
        assertEquals(CameraError.Unknown, PlayerErrorMapper.map(ioUnspecified, a))
    }

    @Test fun cyclicChainStillFindsMatch() {
        val a = IOException("a")
        val b = ConnectException("b")
        b.initCause(a)
        a.initCause(b)
        assertEquals(CameraError.Unreachable, PlayerErrorMapper.map(ioUnspecified, a))
    }

    @Test fun rtspMessageWithUrlLikeTextIsNotParsed() =
        assertEquals(CameraError.Unknown,
            PlayerErrorMapper.map(ioUnspecified, RtspPlaybackException("rtsp://u:p@h/x 401")))
}
