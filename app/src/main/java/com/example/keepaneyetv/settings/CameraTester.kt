package com.example.keepaneyetv.settings

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import com.example.keepaneyetv.camera.RtspUrl
import com.example.keepaneyetv.player.CameraError
import com.example.keepaneyetv.player.PlayerConstants
import com.example.keepaneyetv.player.PlayerErrorMapper

sealed interface StreamStatus {
    data object NotTested : StreamStatus
    data object Waiting : StreamStatus
    data object Testing : StreamStatus
    data class Works(val width: Int, val height: Int, val codec: String) : StreamStatus
    data class Failed(val error: CameraError) : StreamStatus
}

data class TestResult(val main: StreamStatus, val sub: StreamStatus) {
    companion object {
        val Idle = TestResult(StreamStatus.NotTested, StreamStatus.NotTested)
    }
}

/**
 * Test connection (M3-T5): plays the main stream, then the sub stream, each in its own temporary
 * ExoPlayer, until the first frame, an error or [TIMEOUT_MS]. Never two players at once; the player
 * is released after each result. Main thread only. Logs only `withoutUserInfo()` and the error code name.
 */
@OptIn(UnstableApi::class)
class CameraTester(private val context: Context) {
    private val handler = Handler(Looper.getMainLooper())
    private var player: ExoPlayer? = null
    private var run = 0

    fun start(view: TextureView, main: RtspUrl, sub: RtspUrl?, onResult: (TestResult) -> Unit) {
        release()
        val id = run
        onResult(TestResult(StreamStatus.Testing, if (sub == null) StreamStatus.NotTested else StreamStatus.Waiting))
        play(view, main, id) { m ->
            if (m !is StreamStatus.Works || sub == null) {
                onResult(TestResult(m, StreamStatus.NotTested))
            } else {
                onResult(TestResult(m, StreamStatus.Testing))
                play(view, sub, id) { s -> onResult(TestResult(m, s)) }
            }
        }
    }

    /** Stops a running test. No result is reported for it. */
    fun release() {
        run++
        handler.removeCallbacksAndMessages(null)
        player?.release()
        player = null
    }

    private fun play(view: TextureView, url: RtspUrl, id: Int, done: (StreamStatus) -> Unit) {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                PlayerConstants.MIN_BUFFER_MS,
                PlayerConstants.MAX_BUFFER_MS,
                PlayerConstants.BUFFER_FOR_PLAYBACK_MS,
                PlayerConstants.BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS,
            )
            .build()
        val exo = ExoPlayer.Builder(context).setLoadControl(loadControl).build()
        player = exo
        exo.volume = 0f
        exo.setVideoTextureView(view)

        // Posted, so the player is never released inside its own callback.
        fun finish(status: StreamStatus) = handler.post {
            if (id != run || player !== exo) return@post
            handler.removeCallbacksAndMessages(null)
            exo.release()
            player = null
            done(status)
        }

        exo.addListener(object : Player.Listener {
            override fun onRenderedFirstFrame() {
                val f = exo.videoFormat
                Log.i(TAG, "test works: ${url.withoutUserInfo()}")
                finish(StreamStatus.Works(f?.width ?: 0, f?.height ?: 0, codecName(f?.sampleMimeType)))
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.w(TAG, "test failed: ${url.withoutUserInfo()} ${error.errorCodeName}")
                finish(StreamStatus.Failed(PlayerErrorMapper.map(error.errorCode, error.cause)))
            }
        })
        handler.postDelayed({
            Log.w(TAG, "test timeout: ${url.withoutUserInfo()}")
            finish(StreamStatus.Failed(CameraError.Unreachable))
        }, TIMEOUT_MS)

        Log.i(TAG, "test start: ${url.withoutUserInfo()}")
        exo.setMediaSource(
            RtspMediaSource.Factory()
                .setForceUseRtpTcp(PlayerConstants.FORCE_RTP_TCP)
                .createMediaSource(MediaItem.fromUri(url.toUrlString()))
        )
        exo.prepare()
        exo.playWhenReady = true
    }

    private companion object {
        const val TAG = PlayerConstants.LOG_TAG
        const val TIMEOUT_MS = 10_000L

        fun codecName(mime: String?): String = when (mime) {
            MimeTypes.VIDEO_H264 -> "H.264"
            MimeTypes.VIDEO_H265 -> "H.265"
            null -> ""
            else -> mime.substringAfter('/')
        }
    }
}
