package com.example.keepaneyetv.player

import android.content.Context
import android.media.MediaCodecList
import android.util.Log
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Wraps ExoPlayer for one RTSP camera. Main thread only. The URL is never logged. */
@OptIn(UnstableApi::class)
class CameraPlayer(
    private val context: Context,
    private val textureView: TextureView,
    private val url: String,
    private val forceTcp: Boolean,
) {
    private val _state = MutableStateFlow<ConnectionState>(ConnectionState.Connecting)
    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    private var player: ExoPlayer? = null

    fun start() {
        if (player != null) return
        logDecoderInstances()
        _state.value = ConnectionState.Connecting
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                PlayerConstants.MIN_BUFFER_MS,
                PlayerConstants.MAX_BUFFER_MS,
                PlayerConstants.BUFFER_FOR_PLAYBACK_MS,
                PlayerConstants.BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS,
            )
            .build()
        val exo = ExoPlayer.Builder(context).setLoadControl(loadControl).build()
        exo.volume = 0f
        exo.setVideoTextureView(textureView)
        exo.addAnalyticsListener(object : AnalyticsListener {
            override fun onVideoDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long,
            ) {
                Log.i(TAG, "video decoder init: $decoderName ($initializationDurationMs ms)")
            }

            override fun onDroppedVideoFrames(
                eventTime: AnalyticsListener.EventTime,
                droppedFrames: Int,
                elapsedMs: Long,
            ) {
                Log.i(TAG, "dropped frames: $droppedFrames in $elapsedMs ms")
            }
        })
        exo.addListener(object : Player.Listener {
            override fun onRenderedFirstFrame() {
                _state.value = ConnectionState.Playing
            }

            override fun onPlayerError(error: PlaybackException) {
                // Only the error code name: the message may contain the URL.
                Log.e(TAG, "player error: ${error.errorCodeName}")
                _state.value = ConnectionState.Offline(
                    PlayerErrorMapper.map(error.errorCode, error.cause),
                    attempt = 0,
                    retryAtMs = null,
                )
            }
        })
        val source = RtspMediaSource.Factory()
            .setForceUseRtpTcp(forceTcp)
            .createMediaSource(MediaItem.fromUri(url))
        exo.setMediaSource(source)
        exo.prepare()
        exo.playWhenReady = true
        player = exo
    }

    fun release() {
        player?.release()
        player = null
    }

    private fun logDecoderInstances() {
        for (info in MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos) {
            if (info.isEncoder) continue
            for (type in info.supportedTypes) {
                if (type == "video/avc" || type == "video/hevc") {
                    val max = info.getCapabilitiesForType(type).maxSupportedInstances
                    Log.i(TAG, "decoder ${info.name} $type maxInstances=$max")
                }
            }
        }
    }

    private companion object {
        const val TAG = PlayerConstants.LOG_TAG
    }
}
