package com.example.keepaneyetv.player

import android.content.Context
import android.media.MediaCodecList
import android.net.ConnectivityManager
import android.net.Network
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.TextureView
import androidx.annotation.OptIn
import com.example.keepaneyetv.BuildConfig
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.video.VideoFrameMetadataListener
import com.example.keepaneyetv.detection.DetectionConstants
import com.example.keepaneyetv.detection.RmsAudioProcessor
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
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
    private val fallbackUrl: String? = null,
    private val label: String = "main",
    private val fallbackLabel: String = "sub",
) {
    // Switches once to the fallback URL and stays there for the life of this player.
    private var currentUrl = url
    private var currentLabel = label
    private var usingFallback = false

    private val _state = MutableStateFlow<ConnectionState>(ConnectionState.Connecting)
    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private val policy = ReconnectPolicy { SystemClock.elapsedRealtime() }
    private val watchdog = StallWatchdog({ SystemClock.elapsedRealtime() })
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private var player: ExoPlayer? = null
    private var rms: RmsAudioProcessor? = null

    /** Volume 0..1 for the camera audio. Main thread. Applied to the current player and to every new one. */
    var volume: Float = 0f
        set(value) {
            field = value
            player?.volume = value
        }

    /** Latest sound level in dBFS of the current player, or the floor when there is none. */
    val soundLevelDbfs: Float
        get() = rms?.levelDbfs(SystemClock.elapsedRealtime()) ?: DetectionConstants.SOUND_FLOOR_DBFS

    /**
     * State of one ExoPlayer instance. Playback-thread callbacks capture their own Attempt and
     * stop acting once it is inactive, so a released player cannot touch the next one.
     */
    private class Attempt {
        @Volatile
        var active = true
        val framesSinceFirst = AtomicLong()
        val awaitSecondFrame = AtomicBoolean(false)
        val awaitKeyframePts = AtomicBoolean(true)

        @Volatile
        var keyframePtsUs = -1L

        @Volatile
        var firstFrameAtMs = 0L

        // Main thread only: onRenderedFirstFrame fires again after the keyframe seek.
        var firstFrameHandled = false
        var frameListener: VideoFrameMetadataListener? = null
    }

    private var attempt: Attempt? = null

    /** Called on the main thread with the size of the decoded picture; 0 x 0 when unknown. */
    var onVideoSize: ((width: Int, height: Int, pixelWidthHeightRatio: Float) -> Unit)? = null
    private val liveCatchUp = LiveCatchUp(
        PlayerConstants.LIVE_TARGET_LAG_MS,
        PlayerConstants.LIVE_RESUME_LAG_MS,
        PlayerConstants.CATCH_UP_SPEED,
    )
    private var started = false
    private var released = false
    private var retryPending = false
    private var networkCallbackRegistered = false

    private val retryRunnable = Runnable {
        retryPending = false
        Log.i(TAG, "retry attempt=${policy.attempt}")
        startAttempt()
    }

    private val stallCheck = object : Runnable {
        override fun run() {
            if (released || _state.value != ConnectionState.Playing) return
            if (watchdog.isStalled()) {
                Log.w(TAG, "stall framesSinceFirst=${attempt?.framesSinceFirst?.get()}")
                fail(CameraError.Unreachable)
            } else {
                mainHandler.postDelayed(this, PlayerConstants.STALL_CHECK_INTERVAL_MS)
            }
        }
    }

    private fun logLag(exo: ExoPlayer, what: String) {
        Log.i(TAG, "lag ms=${exo.bufferedPosition - exo.currentPosition} $what")
    }

    private val soundLog = object : Runnable {
        override fun run() {
            val level = rms ?: return
            if (released || player == null) return
            Log.i(TAG, "sound level dbfs=${"%.1f".format(Locale.ROOT, level.levelDbfs(SystemClock.elapsedRealtime()))}")
            mainHandler.postDelayed(this, SOUND_LOG_INTERVAL_MS)
        }
    }

    private val lagLog = object : Runnable {
        override fun run() {
            val exo = player
            if (released || exo == null || _state.value != ConnectionState.Playing) return
            logLag(exo, "periodic")
            mainHandler.postDelayed(this, PlayerConstants.LAG_LOG_INTERVAL_MS)
        }
    }

    // Debug builds only: frame counter every 5 s while playing (proves rendering in dot mode).
    private val frameLog = object : Runnable {
        override fun run() {
            if (released || _state.value != ConnectionState.Playing) return
            Log.i(TAG, "frames=${attempt?.framesSinceFirst?.get()}")
            mainHandler.postDelayed(this, FRAME_LOG_INTERVAL_MS)
        }
    }

    // Plays faster while the picture is behind live (the camera sends no RTP-Info, so the clock
    // starts at the first RTP packet and the first keyframe is W seconds late). This loop only changes the speed:
    // a seek inside the RTSP buffer leaves RtspMediaPeriod.requestedSeekPositionUs set. The only seek is the
    // one jump to the first keyframe in onRenderedFirstFrame.
    private val catchUp = object : Runnable {
        override fun run() {
            val exo = player
            if (released || exo == null || _state.value != ConnectionState.Playing) return
            val lag = exo.bufferedPosition - exo.currentPosition
            val speed = liveCatchUp.speedFor(lag, exo.playbackParameters.speed)
            if (speed != exo.playbackParameters.speed) {
                Log.i(TAG, "catch-up speed=$speed lag ms=$lag")
                exo.playbackParameters = PlaybackParameters(speed)
            }
            mainHandler.postDelayed(this, PlayerConstants.CATCH_UP_CHECK_MS)
        }
    }

    private val connectTimeout = Runnable {
        if (released || retryPending || player == null) return@Runnable
        Log.w(TAG, "connect timeout")
        fail(CameraError.Unreachable)
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            // Also fires right after registering: only act while a retry is waiting.
            if (released || !retryPending) return
            Log.i(TAG, "network available, retry now")
            mainHandler.removeCallbacks(retryRunnable)
            retryRunnable.run()
        }
    }

    fun start() {
        if (started || released) return
        started = true
        logDecoderInstances()
        try {
            connectivityManager.registerDefaultNetworkCallback(networkCallback, mainHandler)
            networkCallbackRegistered = true
        } catch (e: RuntimeException) {
            Log.w(TAG, "network callback unavailable: ${e.javaClass.simpleName}")
        }
        startAttempt()
    }

    private fun startAttempt() {
        releasePlayer()
        mainHandler.removeCallbacks(lagLog)
        mainHandler.removeCallbacks(catchUp)
        _state.value = ConnectionState.Connecting
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                PlayerConstants.MIN_BUFFER_MS,
                PlayerConstants.MAX_BUFFER_MS,
                PlayerConstants.BUFFER_FOR_PLAYBACK_MS,
                PlayerConstants.BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS,
            )
            .build()
        val processor = RmsAudioProcessor(SystemClock::elapsedRealtime)
        val exo = ExoPlayer.Builder(context, CamRenderersFactory(context, processor))
            .setLoadControl(loadControl)
            .build()
        exo.volume = volume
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
                if (BuildConfig.DEBUG) Log.i(TAG, "dropped frames: $droppedFrames in $elapsedMs ms")
            }
        })
        // Called on the playback thread: only touches this attempt and the thread-safe watchdog.
        val a = Attempt()
        val frameListener = VideoFrameMetadataListener { presentationTimeUs, _, _, _ ->
            if (!a.active) return@VideoFrameMetadataListener
            a.framesSinceFirst.incrementAndGet()
            watchdog.onFrame()
            if (a.awaitKeyframePts.compareAndSet(true, false)) a.keyframePtsUs = presentationTimeUs
            if (a.awaitSecondFrame.compareAndSet(true, false)) {
                val waitMs = SystemClock.elapsedRealtime() - a.firstFrameAtMs
                val ptsMs = presentationTimeUs / 1000
                mainHandler.post {
                    if (a.active && exo === player) {
                        Log.i(TAG, "second frame waitMs=$waitMs ptsMs=$ptsMs posMs=${exo.currentPosition}")
                    }
                }
            }
        }
        a.frameListener = frameListener
        exo.addVideoFrameMetadataListener(frameListener)
        exo.addListener(object : Player.Listener {
            override fun onRenderedFirstFrame() {
                if (exo !== player || !a.active) return
                // Renderer reset after the keyframe seek reports a first frame again: ignore it.
                if (a.firstFrameHandled) return
                a.firstFrameHandled = true
                mainHandler.removeCallbacks(connectTimeout)
                a.framesSinceFirst.set(0)
                a.firstFrameAtMs = SystemClock.elapsedRealtime()
                a.awaitSecondFrame.set(true)
                watchdog.reset()
                policy.onPlaying()
                _state.value = ConnectionState.Playing
                mainHandler.removeCallbacks(stallCheck)
                mainHandler.postDelayed(stallCheck, PlayerConstants.STALL_CHECK_INTERVAL_MS)
                mainHandler.removeCallbacks(catchUp)
                mainHandler.post(catchUp)
                val pts = a.keyframePtsUs
                if (pts > 0) {
                    a.keyframePtsUs = -1L
                    // Only when the keyframe is clearly ahead: never seek backwards or out of the buffer.
                    val aheadMs = pts / 1000 - exo.currentPosition
                    if (aheadMs > PlayerConstants.KEYFRAME_JUMP_MIN_MS) {
                        val lag = exo.bufferedPosition - exo.currentPosition
                        Log.i(TAG, "jump to keyframe ms=${pts / 1000} lag before=$lag")
                        exo.seekTo(pts / 1000)
                    } else {
                        Log.i(TAG, "no keyframe jump aheadMs=$aheadMs")
                    }
                }
                if (BuildConfig.DEBUG) {
                    mainHandler.removeCallbacks(lagLog)
                    mainHandler.postDelayed(lagLog, PlayerConstants.LAG_LOG_INTERVAL_MS)
                    mainHandler.removeCallbacks(frameLog)
                    mainHandler.postDelayed(frameLog, FRAME_LOG_INTERVAL_MS)
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (exo !== player) return
                onVideoSize?.invoke(videoSize.width, videoSize.height, videoSize.pixelWidthHeightRatio)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (exo !== player) return
                val name = when (playbackState) {
                    Player.STATE_IDLE -> "IDLE"
                    Player.STATE_BUFFERING -> "BUFFERING"
                    Player.STATE_READY -> "READY"
                    Player.STATE_ENDED -> "ENDED"
                    else -> "UNKNOWN"
                }
                Log.i(TAG, "playback state=$name")
                if (playbackState != Player.STATE_ENDED) return
                Log.w(TAG, "stream ended")
                fail(CameraError.Unreachable)
            }

            override fun onPlayerError(error: PlaybackException) {
                if (exo !== player) return
                // Only the error code name: the message may contain the URL.
                Log.e(TAG, "player error: ${error.errorCodeName}")
                if (!usingFallback && !fallbackUrl.isNullOrBlank() && !released && !retryPending &&
                    error.errorCode in DECODE_ERROR_CODES
                ) {
                    mainHandler.removeCallbacks(stallCheck)
                    mainHandler.removeCallbacks(connectTimeout)
                    Log.w(TAG, "decode failed on $currentLabel, fallback to $fallbackLabel")
                    usingFallback = true
                    currentUrl = fallbackUrl
                    currentLabel = fallbackLabel
                    startAttempt()
                    return
                }
                fail(PlayerErrorMapper.map(error.errorCode, error.cause))
            }
        })
        val source = RtspMediaSource.Factory()
            .setForceUseRtpTcp(forceTcp)
            .createMediaSource(MediaItem.fromUri(currentUrl))
        exo.setMediaSource(source)
        player = exo
        rms = processor
        attempt = a
        if (BuildConfig.DEBUG) {
            mainHandler.removeCallbacks(soundLog)
            mainHandler.postDelayed(soundLog, SOUND_LOG_INTERVAL_MS)
        }
        exo.prepare()
        exo.playWhenReady = true
        mainHandler.removeCallbacks(connectTimeout)
        mainHandler.postDelayed(connectTimeout, PlayerConstants.CONNECT_TIMEOUT_MS)
    }

    private fun fail(error: CameraError) {
        if (released || retryPending) return
        mainHandler.removeCallbacks(stallCheck)
        mainHandler.removeCallbacks(lagLog)
        mainHandler.removeCallbacks(catchUp)
        mainHandler.removeCallbacks(frameLog)
        mainHandler.removeCallbacks(connectTimeout)
        // Set before releasing: ExoPlayer.release() can call onPlayerError synchronously.
        retryPending = true
        releasePlayer()
        val delay = policy.nextDelayMs()
        val attempt = policy.attempt
        Log.i(TAG, "offline error=${error.name} attempt=$attempt retryInMs=$delay")
        _state.value = ConnectionState.Offline(error, attempt, SystemClock.elapsedRealtime() + delay)
        mainHandler.postDelayed(retryRunnable, delay)
    }

    private fun releasePlayer() {
        // Clear the field first so callbacks fired from release() are seen as stale.
        val old = player
        player = null
        rms = null
        mainHandler.removeCallbacks(soundLog)
        attempt?.let { a ->
            a.active = false
            a.frameListener?.let { old?.removeVideoFrameMetadataListener(it) }
        }
        attempt = null
        old?.release()
    }

    fun release() {
        if (released) return
        released = true
        mainHandler.removeCallbacksAndMessages(null)
        retryPending = false
        if (networkCallbackRegistered) {
            connectivityManager.unregisterNetworkCallback(networkCallback)
            networkCallbackRegistered = false
        }
        releasePlayer()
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
        const val SOUND_LOG_INTERVAL_MS = 1_000L
        const val FRAME_LOG_INTERVAL_MS = 5_000L
        val DECODE_ERROR_CODES = setOf(
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
        )
    }
}
