package com.example.keepaneyetv.overlay

import android.app.AppOpsManager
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
import android.provider.Settings
import android.util.Log
import android.view.Display
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.keepaneyetv.BuildConfig
import com.example.keepaneyetv.R
import com.example.keepaneyetv.app.App
import com.example.keepaneyetv.app.LocaleHelper
import com.example.keepaneyetv.camera.CameraConfig
import com.example.keepaneyetv.camera.CameraUrls
import com.example.keepaneyetv.camera.RtspUrl
import com.example.keepaneyetv.camera.RtspUrlResult
import com.example.keepaneyetv.player.CameraPlayer
import com.example.keepaneyetv.player.ConnectionState
import com.example.keepaneyetv.player.PlayerConstants
import com.example.keepaneyetv.settings.AppLanguage
import com.example.keepaneyetv.settings.AppSettings
import com.example.keepaneyetv.settings.StreamQuality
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
    private var settingsJob: Job? = null
    private var forceTcp = PlayerConstants.FORCE_RTP_TCP
    private var qualityOverride: StreamQuality? = null
    // What the overlay shows now; compared with each new settings value.
    private var urls: CameraUrls.Urls? = null
    // The first camera without its name: a change of it or of the quality rebuilds the URLs.
    private var streamCamera: CameraConfig? = null
    private var quality: StreamQuality? = null
    private var cameraName: String? = null
    private var language: AppLanguage? = null
    private var corner = OverlayCorner.BOTTOM_RIGHT
    private var size = OverlaySize.M
    private var dot = false
    private val handler = Handler(Looper.getMainLooper())
    private val shrink = Runnable { window?.collapse() }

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

    private var appOps: AppOpsManager? = null
    private val overlayOpListener = AppOpsManager.OnOpChangedListener { _, _ ->
        handler.post {
            if (!stopping && !Settings.canDrawOverlays(this)) {
                stopOnce("overlay permission lost")
            } else {
                // Re-check once: the op change can arrive before the permission state settles.
                handler.postDelayed({
                    if (!stopping && !Settings.canDrawOverlays(this)) stopOnce("overlay permission lost")
                }, PERMISSION_RECHECK_MS)
            }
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
        appOps = getSystemService(AppOpsManager::class.java)?.also {
            it.startWatchingMode(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, packageName, overlayOpListener)
        }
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
        if (intent?.action == ACTION_APPLY_LAYOUT) {
            if (window == null) {
                stopSelf()
                return START_NOT_STICKY
            }
            if (BuildConfig.DEBUG) {
                corner = parseCorner(intent.getStringExtra(EXTRA_CORNER), "keeping current") ?: corner
                size = parseSize(intent.getStringExtra(EXTRA_SIZE), "keeping current") ?: size
                window?.applyLayout(corner, size)
                if (intent.hasExtra(EXTRA_DOT)) applyDot(intent.getBooleanExtra(EXTRA_DOT, false))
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
        if (settingsJob == null) {
            forceTcp = intent?.getBooleanExtra(EXTRA_FORCE_TCP, PlayerConstants.FORCE_RTP_TCP)
                ?: PlayerConstants.FORCE_RTP_TCP
            // Debug extra from the launcher: overrides the saved stream quality while this service runs.
            qualityOverride = when (intent?.getStringExtra(EXTRA_STREAM)) {
                "main" -> StreamQuality.HIGH
                "sub" -> StreamQuality.LOW
                else -> null
            }
            if (BuildConfig.DEBUG) {
                corner = parseCorner(intent?.getStringExtra(EXTRA_CORNER)) ?: OverlayCorner.BOTTOM_RIGHT
                size = parseSize(intent?.getStringExtra(EXTRA_SIZE)) ?: OverlaySize.M
                dot = intent?.getBooleanExtra(EXTRA_DOT, false) ?: false
            }
            settingsJob = scope.launch {
                (application as App).container.settingsRepository.flow.collect(::applySettings)
            }
        }
        return START_NOT_STICKY
    }

    /** Applies the settings the overlay uses now. Corner, size, audio and detection come in M4-M6. */
    private fun applySettings(settings: AppSettings) {
        val camera = settings.cameras.firstOrNull() ?: return stopOnce("no camera saved")
        val newQuality = qualityOverride ?: settings.streamQuality
        val newStreamCamera = camera.copy(name = "")
        val current = urls
        // Compare before decrypting: an emission for other settings never touches the KeyStore or stops the service.
        val newUrls = if (current != null && newStreamCamera == streamCamera && newQuality == quality) {
            current
        } else {
            val decrypt = (application as App).container.passwordCipher::decrypt
            when (val result = CameraUrls.build(camera, newQuality, decrypt)) {
                CameraUrls.PasswordUnreadable -> return stopOnce("saved password unreadable")
                CameraUrls.InvalidUrl -> return stopOnce("saved camera URL invalid")
                is CameraUrls.Urls -> result
            }
        }
        streamCamera = newStreamCamera
        // The overlay text follows the app language on every API level (plan M3 pitfall "Locale in the Service").
        val ui = LocaleHelper.wrap(this, settings.language)
        val name = camera.name.ifBlank { ui.getString(R.string.overlay_camera_name_default) }
        val textsReason = when {
            settings.language != language -> "language"
            name != cameraName -> "name"
            else -> null
        }
        val started = urls != null
        val oldQuality = quality
        quality = newQuality
        cameraName = name
        language = settings.language
        when {
            !started -> startPlayback(newUrls, ui, name)
            // Only a change of the URLs, user or password reconnects; a name or language change does not.
            newUrls != urls -> switchPlayer(newUrls, if (newQuality != oldQuality) "quality" else "camera")
        }
        if (started && textsReason != null) {
            Log.i(TAG, "overlay texts updated reason=$textsReason")
            window?.updateTexts(ui, name)
        }
    }

    private fun switchPlayer(newUrls: CameraUrls.Urls, reason: String) {
        val overlay = window ?: return
        Log.i(
            TAG,
            "switch reason=$reason stream=${newUrls.primaryLabel} " +
                "url=${forLog(newUrls.primary)} fallback=${newUrls.fallback?.let(::forLog)}",
        )
        // One player at a time: release the old decoder before the new player starts (plan M2 pitfalls).
        stateJob?.cancel()
        player?.release()
        player = null
        startPlayer(overlay, newUrls)
    }

    private fun startPlayback(newUrls: CameraUrls.Urls, ui: Context, name: String) {
        Log.i(
            TAG,
            "start transport=${if (forceTcp) "TCP" else "UDP"} stream=${newUrls.primaryLabel} " +
                "url=${forLog(newUrls.primary)} fallback=${newUrls.fallback?.let(::forLog)}",
        )
        if (stopping) return
        val overlay = OverlayWindow(ui, name)
        overlay.applyLayout(corner, size)
        overlay.onWindowRefused = { stopOnce("overlay window refused") }
        if (!overlay.show()) return
        window = overlay
        if (dot) applyDot(true)
        startPlayer(overlay, newUrls)
    }

    private fun startPlayer(overlay: OverlayWindow, newUrls: CameraUrls.Urls) {
        urls = newUrls
        val cam = CameraPlayer(
            this,
            overlay.textureView,
            newUrls.primary,
            forceTcp,
            newUrls.fallback,
            newUrls.primaryLabel,
            newUrls.fallbackLabel.orEmpty(),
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

    // Debug only. true: collapse to the dot after DOT_SHRINK_DELAY_MS (once, if already a dot just stay). false: expand.
    private fun applyDot(wantDot: Boolean) {
        val overlay = window ?: return
        handler.removeCallbacks(shrink)
        if (wantDot) {
            if (!overlay.isCollapsed) handler.postDelayed(shrink, OverlayConstants.DOT_SHRINK_DELAY_MS)
        } else {
            overlay.expand()
        }
    }

    private fun parseCorner(value: String?, fallback: String = "using default"): OverlayCorner? {
        if (value == null) return null
        return when (value) {
            "TL" -> OverlayCorner.TOP_LEFT
            "TR" -> OverlayCorner.TOP_RIGHT
            "BL" -> OverlayCorner.BOTTOM_LEFT
            "BR" -> OverlayCorner.BOTTOM_RIGHT
            else -> {
                Log.w(TAG, "unknown corner extra, $fallback")
                null
            }
        }
    }

    private fun parseSize(value: String?, fallback: String = "using default"): OverlaySize? {
        if (value == null) return null
        return when (value) {
            "S" -> OverlaySize.S
            "M" -> OverlaySize.M
            "L" -> OverlaySize.L
            else -> {
                Log.w(TAG, "unknown size extra, $fallback")
                null
            }
        }
    }

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, App.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(LocaleHelper.wrap(this).getString(R.string.notification_title))
            .setOngoing(true)
            .build()

    private fun releaseAll() {
        handler.removeCallbacks(shrink)
        settingsJob?.cancel()
        settingsJob = null
        stateJob?.cancel()
        stateJob = null
        player?.release()
        player = null
        window?.onWindowRefused = null
        window?.hide()
        window = null
    }

    override fun onDestroy() {
        stopping = true
        appOps?.stopWatchingMode(overlayOpListener)
        appOps = null
        handler.removeCallbacksAndMessages(null)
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
        const val EXTRA_CORNER = "corner"
        const val EXTRA_SIZE = "size"
        const val EXTRA_DOT = "dot"
        const val ACTION_APPLY_LAYOUT = "com.example.keepaneyetv.action.APPLY_LAYOUT"
        private const val NOTIFICATION_ID = 1
        private const val PERMISSION_RECHECK_MS = 500L
        private const val TAG = PlayerConstants.LOG_TAG

        @Volatile
        var running = false
            private set
    }
}
