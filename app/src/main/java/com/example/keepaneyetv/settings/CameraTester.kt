package com.example.keepaneyetv.settings

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import com.example.keepaneyetv.camera.CameraUrls
import com.example.keepaneyetv.camera.RtspUrl
import com.example.keepaneyetv.player.CameraError
import com.example.keepaneyetv.player.PlayerConstants
import com.example.keepaneyetv.player.PlayerErrorMapper

sealed interface StreamStatus {
    data object NotTested : StreamStatus
    data object Waiting : StreamStatus
    /** [step] counts [CameraTester.MESSAGE_STEP_MS] periods since the stream test started. */
    data class Testing(val step: Int = 0) : StreamStatus
    data class Works(val width: Int, val height: Int, val codec: String) : StreamStatus
    data class Failed(val error: CameraError) : StreamStatus

    /** The camera described a video track, but no frame came within [CameraTester.TEST_TIMEOUT_MS]. */
    data object NoPicture : StreamStatus
}

data class TestResult(val main: StreamStatus, val sub: StreamStatus) {
    companion object {
        val Idle = TestResult(StreamStatus.NotTested, StreamStatus.NotTested)
    }
}

/**
 * Test connection: plays the main stream, then the sub stream, each in its own temporary
 * ExoPlayer, until the first frame, an error or [TEST_TIMEOUT_MS]. While waiting, the status steps
 * every [MESSAGE_STEP_MS] (the preview text changes). Never two players at once; the player
 * is released after each result. Main thread only. Logs only the stream
 * label (main or sub) and the result, never the URL: a path can hold a password on some cameras.
 */
@OptIn(UnstableApi::class)
class CameraTester(private val context: Context) {
    private val handler = Handler(Looper.getMainLooper())
    private var player: ExoPlayer? = null
    private var run = 0

    fun start(view: TextureView, main: RtspUrl, sub: RtspUrl?, onResult: (TestResult) -> Unit) {
        release()
        val id = run
        val waiting = if (sub == null) StreamStatus.NotTested else StreamStatus.Waiting
        onResult(TestResult(StreamStatus.Testing(), waiting))
        play(view, main, CameraUrls.MAIN, id, onStep = { onResult(TestResult(StreamStatus.Testing(it), waiting)) }) { m ->
            if (m !is StreamStatus.Works || sub == null) {
                onResult(TestResult(m, StreamStatus.NotTested))
            } else {
                onResult(TestResult(m, StreamStatus.Testing()))
                play(view, sub, CameraUrls.SUB, id, onStep = { onResult(TestResult(m, StreamStatus.Testing(it))) }) { s ->
                    onResult(TestResult(m, s))
                }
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

    private fun play(
        view: TextureView,
        url: RtspUrl,
        label: String,
        id: Int,
        onStep: (Int) -> Unit,
        done: (StreamStatus) -> Unit,
    ) {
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

        // Set once the camera has described a video track (DESCRIBE/SETUP answered).
        var hasVideoTrack = false
        exo.addListener(object : Player.Listener {
            override fun onTracksChanged(tracks: Tracks) {
                if (tracks.containsType(C.TRACK_TYPE_VIDEO)) hasVideoTrack = true
            }

            override fun onRenderedFirstFrame() {
                val f = exo.videoFormat
                Log.i(TAG, "test works: $label")
                finish(StreamStatus.Works(f?.width ?: 0, f?.height ?: 0, codecName(f?.sampleMimeType)))
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.w(TAG, "test failed: $label ${error.errorCodeName}")
                finish(StreamStatus.Failed(PlayerErrorMapper.map(error.errorCode, error.cause)))
            }
        })
        for (step in 1 until (TEST_TIMEOUT_MS / MESSAGE_STEP_MS).toInt()) {
            handler.postDelayed({ if (id == run && player === exo) onStep(step) }, step * MESSAGE_STEP_MS)
        }
        handler.postDelayed({
            Log.w(TAG, "test timeout: $label videoTrack=$hasVideoTrack")
            finish(if (hasVideoTrack) StreamStatus.NoPicture else StreamStatus.Failed(CameraError.Unreachable))
        }, TEST_TIMEOUT_MS)

        Log.i(TAG, "test start: $label")
        exo.setMediaSource(
            RtspMediaSource.Factory()
                .setForceUseRtpTcp(PlayerConstants.FORCE_RTP_TCP)
                .createMediaSource(MediaItem.fromUri(url.toUrlString()))
        )
        exo.prepare()
        exo.playWhenReady = true
    }

    companion object {
        const val TEST_TIMEOUT_MS = 30_000L
        const val MESSAGE_STEP_MS = 5_000L
        private const val TAG = PlayerConstants.LOG_TAG

        private fun codecName(mime: String?): String = when (mime) {
            MimeTypes.VIDEO_H264 -> "H.264"
            MimeTypes.VIDEO_H265 -> "H.265"
            null -> ""
            else -> mime.substringAfter('/')
        }
    }
}
