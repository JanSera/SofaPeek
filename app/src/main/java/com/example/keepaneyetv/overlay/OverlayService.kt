package com.example.keepaneyetv.overlay

import android.app.Notification
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.Display
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.keepaneyetv.R
import com.example.keepaneyetv.app.App
import com.example.keepaneyetv.app.LocaleHelper
import com.example.keepaneyetv.camera.CameraUrls
import com.example.keepaneyetv.camera.RtspUrl
import com.example.keepaneyetv.camera.RtspUrlResult
import com.example.keepaneyetv.player.CameraPlayer
import com.example.keepaneyetv.player.ConnectionState
import com.example.keepaneyetv.player.PlayerConstants
import com.example.keepaneyetv.settings.StreamQuality
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class OverlayService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var player: CameraPlayer? = null
    private var window: OverlayWindow? = null
    private var stopping = false
    private var stateJob: Job? = null
    private var loadJob: Job? = null

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) stopOnce("screen off via broadcast")
        }
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId != Display.DEFAULT_DISPLAY) return
            val display = getSystemService(DisplayManager::class.java)?.getDisplay(displayId)
            if (display?.state == Display.STATE_OFF) stopOnce("screen off via display state")
        }
    }

    override fun onCreate() {
        super.onCreate()
        running = true
        // NOT_EXPORTED: ContextCompat requires one of the two flags; system broadcasts still arrive.
        ContextCompat.registerReceiver(
            this,
            screenOffReceiver,
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        getSystemService(DisplayManager::class.java)
            ?.registerDisplayListener(displayListener, Handler(Looper.getMainLooper()))
    }

    private fun stopOnce(reason: String) {
        if (stopping) return
        stopping = true
        Log.i(TAG, reason)
        releaseAll()
        stopSelf()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            if (!stopping) {
                stopping = true
                releaseAll()
                stopSelf()
            }
            return START_NOT_STICKY
        }
        // First call on the start path: the OS requires startForeground shortly after start.
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
        )
        if (player == null && loadJob == null) {
            val forceTcp = intent?.getBooleanExtra(EXTRA_FORCE_TCP, PlayerConstants.FORCE_RTP_TCP)
                ?: PlayerConstants.FORCE_RTP_TCP
            // Debug extra from the launcher: overrides the saved stream quality.
            val override = when (intent?.getStringExtra(EXTRA_STREAM)) {
                "main" -> StreamQuality.HIGH
                "sub" -> StreamQuality.LOW
                else -> null
            }
            val container = (application as App).container
            loadJob = scope.launch {
                val settings = container.settingsRepository.flow.first()
                loadJob = null
                val camera = settings.cameras.firstOrNull()
                if (camera == null) {
                    stopOnce("no camera saved")
                    return@launch
                }
                val quality = override ?: settings.streamQuality
                when (val urls = CameraUrls.build(camera, quality, container.passwordCipher::decrypt)) {
                    CameraUrls.PasswordUnreadable -> stopOnce("saved password unreadable")
                    CameraUrls.InvalidUrl -> stopOnce("saved camera URL invalid")
                    is CameraUrls.Urls -> startPlayback(urls, forceTcp, camera.name)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun startPlayback(urls: CameraUrls.Urls, forceTcp: Boolean, savedName: String) {
        Log.i(
            TAG,
            "start transport=${if (forceTcp) "TCP" else "UDP"} stream=${urls.primaryLabel} " +
                "url=${forLog(urls.primary)} fallback=${urls.fallback?.let(::forLog)}",
        )
        // The overlay text follows the app language on every API level (plan M3 pitfall "Locale in the Service").
        val ui = LocaleHelper.wrap(this)
        val overlay = OverlayWindow(ui, savedName.ifBlank { ui.getString(R.string.overlay_camera_name_default) })
        try {
            overlay.show()
        } catch (e: WindowManager.BadTokenException) {
            Log.e(TAG, "overlay window refused: bad token")
            releaseAll()
            stopSelf()
            return
        } catch (e: SecurityException) {
            Log.e(TAG, "overlay window refused: permission missing")
            releaseAll()
            stopSelf()
            return
        }
        window = overlay
        val cam = CameraPlayer(
            this,
            overlay.textureView,
            urls.primary,
            forceTcp,
            urls.fallback,
            urls.primaryLabel,
            urls.fallbackLabel.orEmpty(),
        )
        stateJob = scope.launch {
            cam.state.collect { state ->
                overlay.render(state)
                when (state) {
                    ConnectionState.Connecting -> Log.i(TAG, "state=Connecting")
                    ConnectionState.Playing -> Log.i(TAG, "state=Playing")
                    is ConnectionState.Offline ->
                        Log.i(TAG, "state=Offline error=${state.error} attempt=${state.attempt}")
                }
            }
        }
        cam.start()
        player = cam
    }

    private fun forLog(url: String): String =
        (RtspUrl.parse(url) as? RtspUrlResult.Ok)?.url?.withoutUserInfo() ?: "invalid"

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, App.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(LocaleHelper.wrap(this).getString(R.string.notification_title))
            .setOngoing(true)
            .build()

    private fun releaseAll() {
        loadJob?.cancel()
        loadJob = null
        stateJob?.cancel()
        stateJob = null
        player?.release()
        player = null
        window?.hide()
        window = null
    }

    override fun onDestroy() {
        unregisterReceiver(screenOffReceiver)
        getSystemService(DisplayManager::class.java)?.unregisterDisplayListener(displayListener)
        releaseAll()
        scope.cancel()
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
