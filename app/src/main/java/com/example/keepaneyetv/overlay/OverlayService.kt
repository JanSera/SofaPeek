package com.example.keepaneyetv.overlay

import android.app.Notification
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaCodecList
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import com.example.keepaneyetv.BuildConfig
import com.example.keepaneyetv.R
import com.example.keepaneyetv.app.App
import com.example.keepaneyetv.player.PlayerConstants

@UnstableApi
class OverlayService : Service() {
    private var player: ExoPlayer? = null
    private var window: OverlayWindow? = null

    override fun onCreate() {
        super.onCreate()
        running = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // First thing: the OS requires startForeground shortly after the service starts.
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
        )
        if (intent?.action == ACTION_STOP) {
            releaseAll()
            stopSelf()
            return START_NOT_STICKY
        }
        if (player == null) {
            val forceTcp = intent?.getBooleanExtra(EXTRA_FORCE_TCP, PlayerConstants.FORCE_RTP_TCP)
                ?: PlayerConstants.FORCE_RTP_TCP
            val url = if (intent?.getStringExtra(EXTRA_STREAM) == "main") {
                BuildConfig.DEV_CAMERA_URL_MAIN
            } else {
                BuildConfig.DEV_CAMERA_URL_SUB
            }
            startPlayback(url, forceTcp)
        }
        return START_NOT_STICKY
    }

    private fun startPlayback(url: String, forceTcp: Boolean) {
        logDecoderInstances()
        Log.i(TAG, "start transport=${if (forceTcp) "TCP" else "UDP"} source=${safeLabel(url)}")
        val overlay = OverlayWindow(this).also { it.show() }
        window = overlay
        val exo = ExoPlayer.Builder(this).build()
        exo.volume = 0f
        exo.setVideoTextureView(overlay.textureView)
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

            override fun onPlayerError(
                eventTime: AnalyticsListener.EventTime,
                error: PlaybackException,
            ) {
                // Only the error code name: the message may contain the URL.
                Log.e(TAG, "player error: ${error.errorCodeName}")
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

    // host:port/path only, never user info or query.
    private fun safeLabel(url: String): String {
        val uri = url.toUri()
        val port = if (uri.port != -1) ":${uri.port}" else ""
        return "${uri.host.orEmpty()}$port${uri.path.orEmpty()}"
    }

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, App.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(getString(R.string.notification_title))
            .setOngoing(true)
            .build()

    private fun releaseAll() {
        player?.release()
        player = null
        window?.hide()
        window = null
    }

    override fun onDestroy() {
        releaseAll()
        running = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "com.example.keepaneyetv.action.STOP"
        const val EXTRA_FORCE_TCP = "force_tcp"
        const val EXTRA_STREAM = "stream"
        private const val NOTIFICATION_ID = 1
        private const val TAG = PlayerConstants.LOG_TAG

        @Volatile
        var running = false
            private set
    }
}
