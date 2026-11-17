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
import com.example.keepaneyetv.BuildConfig
import com.example.keepaneyetv.R
import com.example.keepaneyetv.app.App
import com.example.keepaneyetv.player.CameraPlayer
import com.example.keepaneyetv.player.ConnectionState
import com.example.keepaneyetv.player.PlayerConstants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class OverlayService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var player: CameraPlayer? = null
    private var window: OverlayWindow? = null
    private var stopping = false
    private var stateJob: Job? = null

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
        if (player == null) {
            val forceTcp = intent?.getBooleanExtra(EXTRA_FORCE_TCP, PlayerConstants.FORCE_RTP_TCP)
                ?: PlayerConstants.FORCE_RTP_TCP
            val stream = if (intent?.getStringExtra(EXTRA_STREAM) == "main") "main" else "sub"
            val url = if (stream == "main") {
                BuildConfig.DEV_CAMERA_URL_MAIN
            } else {
                BuildConfig.DEV_CAMERA_URL_SUB
            }
            if (url.isBlank()) {
                Log.w(TAG, "no dev camera URL configured (stream=$stream)")
                stopSelf()
                return START_NOT_STICKY
            }
            startPlayback(url, forceTcp, stream)
        }
        return START_NOT_STICKY
    }

    private fun startPlayback(url: String, forceTcp: Boolean, stream: String) {
        Log.i(TAG, "start transport=${if (forceTcp) "TCP" else "UDP"} stream=$stream")
        val overlay = OverlayWindow(this)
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
        val fallback = if (stream == "main") BuildConfig.DEV_CAMERA_URL_SUB.ifBlank { null } else null
        val cam = CameraPlayer(this, overlay.textureView, url, forceTcp, fallback)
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

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, App.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(getString(R.string.notification_title))
            .setOngoing(true)
            .build()

    private fun releaseAll() {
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
