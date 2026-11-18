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
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Display
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.keepaneyetv.R
import com.example.keepaneyetv.app.App
import com.example.keepaneyetv.app.LocaleHelper
import com.example.keepaneyetv.camera.CameraConfig
import com.example.keepaneyetv.camera.CameraUrls
import com.example.keepaneyetv.camera.RtspUrl
import com.example.keepaneyetv.camera.RtspUrlResult
import com.example.keepaneyetv.detection.DetectionConstants
import com.example.keepaneyetv.detection.FrameSampler
import com.example.keepaneyetv.detection.MotionParams
import com.example.keepaneyetv.detection.SoundDetector
import com.example.keepaneyetv.detection.SoundParams
import com.example.keepaneyetv.player.CameraPlayer
import com.example.keepaneyetv.player.ConnectionState
import com.example.keepaneyetv.player.PlayerConstants
import com.example.keepaneyetv.settings.AppLanguage
import com.example.keepaneyetv.settings.AppSettings
import com.example.keepaneyetv.settings.AudioMode
import com.example.keepaneyetv.settings.Corner
import com.example.keepaneyetv.settings.HideMode
import com.example.keepaneyetv.settings.Sensitivity
import com.example.keepaneyetv.settings.StreamQuality
import com.example.keepaneyetv.settings.WindowSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Locale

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
    private var showName = true
    private var showStatus = true
    private var showMeter = true
    private val handler = Handler(Looper.getMainLooper())
    private var shrinkPending = false
    private val shrink = Runnable {
        shrinkPending = false
        // An event that started meanwhile keeps the window open; its end collapses it.
        if (!alert.expanded) window?.collapse()
    }

    // Sound detection and alert (M5). All on the main thread.
    private val alert = AlertController()
    private var soundDetector: SoundDetector? = null
    private var soundParams = DetectionConstants.SOUND_MEDIUM
    private var soundOn = true
    private var motionOn = true
    private var motionParams = DetectionConstants.MOTION_MEDIUM
    private var frameSampler: FrameSampler? = null
    private var lastMotionLogMs = 0L
    private var audioMode = AudioMode.ON_EVENT
    private var playing = false
    private var audioIsOn = false
    private var seenPulsing = false
    private var seenAudio = false
    private var seenExpanded = false
    private var seenSource: TriggerSource? = null
    private val detectionTick = object : Runnable {
        override fun run() {
            val overlay = window ?: return
            val now = SystemClock.elapsedRealtime()
            val level = player?.soundLevelDbfs ?: DetectionConstants.SOUND_FLOOR_DBFS
            overlay.setSoundLevel(level)
            overlay.setDebugLevel(level, soundParams.thresholdDbfs, frameSampler?.lastChangedRatio ?: 0f)
            if (playing && soundOn) {
                val detector = soundDetector ?: SoundDetector(soundParams).also { soundDetector = it }
                if (detector.onLevel(level, now)) {
                    Log.i(TAG, "sound trigger dbfs=${"%.1f".format(Locale.ROOT, level)}")
                    alert.trigger(TriggerSource.SOUND, now)
                }
            } else {
                soundDetector = null
            }
            updateMotion(overlay, now)
            alert.tick(now)
            applyAlert(overlay)
            if (window != null && !stopping) handler.postDelayed(this, DETECTION_TICK_MS)
        }
    }

    // Samples only while playing with motion detection on. A new sampler starts with a new reference frame.
    private fun updateMotion(overlay: OverlayWindow, now: Long) {
        if (!(playing && motionOn)) {
            frameSampler?.let {
                it.close()
                frameSampler = null
                Log.i(TAG, "motion sampling off playing=$playing motionOn=$motionOn")
            }
            return
        }
        val sampler = frameSampler ?: FrameSampler(overlay.textureView, scope, motionParams) { ratio ->
            // A worker can finish after Offline or after motion was turned off, before the next tick closes the sampler.
            if (!playing || !motionOn) return@FrameSampler
            val at = SystemClock.elapsedRealtime()
            if (at - lastMotionLogMs >= MOTION_LOG_INTERVAL_MS) {
                lastMotionLogMs = at
                Log.i(TAG, "motion trigger ratio=${"%.3f".format(Locale.ROOT, ratio)}")
            }
            alert.trigger(TriggerSource.MOTION, at)
        }.also {
            frameSampler = it
            Log.i(TAG, "motion sampling on")
        }
        sampler.sample(now)
    }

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
            settingsJob = scope.launch {
                (application as App).container.settingsRepository.flow.collect(::applySettings)
            }
        }
        return START_NOT_STICKY
    }

    /**
     * Applies the settings the overlay uses now: camera and stream quality, language and name, corner, size,
     * element toggles and hide mode. Audio and detection come in M5-M6.
     */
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
        // Layout, elements and dot: before the window exists the values are only stored (startPlayback uses them).
        val newCorner = when (settings.corner) {
            Corner.TOP_LEFT -> OverlayCorner.TOP_LEFT
            Corner.TOP_RIGHT -> OverlayCorner.TOP_RIGHT
            Corner.BOTTOM_LEFT -> OverlayCorner.BOTTOM_LEFT
            Corner.BOTTOM_RIGHT -> OverlayCorner.BOTTOM_RIGHT
        }
        val newSize = when (settings.size) {
            WindowSize.S -> OverlaySize.S
            WindowSize.M -> OverlaySize.M
            WindowSize.L -> OverlaySize.L
        }
        val layoutChanged = newCorner != corner || newSize != size
        val elementsChanged = settings.showCameraName != showName ||
            settings.showConnectionStatus != showStatus || settings.showSoundMeter != showMeter
        val newDot = settings.hideMode == HideMode.DOT
        val newParams = soundParamsFor(settings.soundSensitivity)
        if (newParams != soundParams) soundDetector = null
        soundParams = newParams
        val newMotionParams = motionParamsFor(settings.motionSensitivity)
        if (newMotionParams != motionParams) {
            frameSampler?.close()
            frameSampler = null
        }
        motionParams = newMotionParams
        soundOn = settings.soundDetection
        motionOn = settings.motionDetection
        audioMode = settings.audioMode
        val dotChanged = newDot != dot
        corner = newCorner
        size = newSize
        showName = settings.showCameraName
        showStatus = settings.showConnectionStatus
        showMeter = settings.showSoundMeter
        dot = newDot
        when {
            !started -> startPlayback(newUrls, ui, name)
            // Only a change of the URLs, user or password reconnects; a name or language change does not.
            newUrls != urls -> switchPlayer(newUrls, if (newQuality != oldQuality) "quality" else "camera")
        }
        if (started && textsReason != null) {
            Log.i(TAG, "overlay texts updated reason=$textsReason")
            window?.updateTexts(ui, name)
        }
        if (started) {
            if (layoutChanged) window?.applyLayout(corner, size)
            if (elementsChanged) window?.applyElements(showName, showStatus, showMeter)
            if (dotChanged) applyDot(dot)
            window?.setWatching(soundOn, motionOn)
            applyVolume()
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
        playing = false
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
        overlay.applyElements(showName, showStatus, showMeter)
        overlay.setWatching(soundOn, motionOn)
        overlay.onWindowRefused = { stopOnce("overlay window refused") }
        if (!overlay.show()) return
        window = overlay
        if (dot) applyDot(true)
        startPlayer(overlay, newUrls)
        applyVolume()
        handler.removeCallbacks(detectionTick)
        handler.post(detectionTick)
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
                playing = state == ConnectionState.Playing
                if (playing) frameSampler?.reset()
                overlay.render(state)
                when (state) {
                    ConnectionState.Connecting -> Log.i(TAG, "state=Connecting")
                    ConnectionState.Playing -> Log.i(TAG, "state=Playing")
                    is ConnectionState.Offline -> {
                        Log.i(TAG, "state=Offline error=${state.error} attempt=${state.attempt}")
                        // The alert ends when the camera goes offline; applyAlert applies the outputs.
                        if (alert.clear()) {
                            Log.i(TAG, "alert cleared reason=offline")
                            applyAlert(overlay)
                        }
                    }
                }
            }
        }
        // The volume of the current mode, so a new player is not muted when audio is on.
        cam.volume = if (audioIsOn) 1f else 0f
        cam.start()
        player = cam
    }

    private fun forLog(url: String): String =
        (RtspUrl.parse(url) as? RtspUrlResult.Ok)?.url?.withoutUserInfo() ?: "invalid"

    // true: collapse to the dot after DOT_SHRINK_DELAY_MS (not during an event: its end collapses). false: cancel a
    // pending shrink and expand.
    private fun applyDot(wantDot: Boolean) {
        val overlay = window ?: return
        cancelShrink()
        if (wantDot) {
            if (!overlay.isCollapsed && !alert.expanded) {
                shrinkPending = true
                handler.postDelayed(shrink, OverlayConstants.DOT_SHRINK_DELAY_MS)
            }
        } else {
            overlay.expand()
        }
    }

    private fun cancelShrink() {
        handler.removeCallbacks(shrink)
        shrinkPending = false
    }

    private fun soundParamsFor(sensitivity: Sensitivity): SoundParams = when (sensitivity) {
        Sensitivity.LOW -> DetectionConstants.SOUND_LOW
        Sensitivity.MEDIUM -> DetectionConstants.SOUND_MEDIUM
        Sensitivity.HIGH -> DetectionConstants.SOUND_HIGH
    }

    private fun motionParamsFor(sensitivity: Sensitivity): MotionParams = when (sensitivity) {
        Sensitivity.LOW -> DetectionConstants.MOTION_LOW
        Sensitivity.MEDIUM -> DetectionConstants.MOTION_MEDIUM
        Sensitivity.HIGH -> DetectionConstants.MOTION_HIGH
    }

    // Reacts to changes of the alert outputs only. Called every tick; does nothing when nothing changed.
    private fun applyAlert(overlay: OverlayWindow) {
        val source = if (alert.pulsing) alert.lastSource else null
        if (alert.pulsing != seenPulsing || source != seenSource) {
            seenPulsing = alert.pulsing
            seenSource = source
            overlay.setEvent(source)
        }
        if (alert.audioOn != seenAudio) {
            seenAudio = alert.audioOn
            applyVolume()
        }
        if (alert.expanded != seenExpanded) {
            seenExpanded = alert.expanded
            if (dot) {
                if (alert.expanded) {
                    if (overlay.isCollapsed || shrinkPending) {
                        cancelShrink()
                        overlay.expand()
                        Log.i(TAG, "dot expand event")
                    }
                } else {
                    cancelShrink()
                    overlay.collapse()
                    Log.i(TAG, "dot collapse")
                }
            }
        }
    }

    // Volume only, never audio focus. MUTED 0, ON 1, ON_EVENT 1 while the event audio hold lasts.
    private fun applyVolume() {
        val on = when (audioMode) {
            AudioMode.MUTED -> false
            AudioMode.ON -> true
            AudioMode.ON_EVENT -> alert.audioOn
        }
        window?.setAudioCaption(audioMode == AudioMode.ON_EVENT && alert.audioOn)
        if (on == audioIsOn) return
        audioIsOn = on
        player?.volume = if (on) 1f else 0f
        Log.i(TAG, "audio ${if (on) "on" else "off"} reason=${if (audioMode == AudioMode.ON_EVENT) "event" else "mode"}")
    }

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, App.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(LocaleHelper.wrap(this).getString(R.string.notification_title))
            .setOngoing(true)
            .build()

    private fun releaseAll() {
        handler.removeCallbacks(detectionTick)
        frameSampler?.close()
        frameSampler = null
        cancelShrink()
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
        private const val NOTIFICATION_ID = 1
        private const val PERMISSION_RECHECK_MS = 500L
        private const val DETECTION_TICK_MS = 50L
        private const val MOTION_LOG_INTERVAL_MS = 1000L
        private const val TAG = PlayerConstants.LOG_TAG

        @Volatile
        var running = false
            private set
    }
}
