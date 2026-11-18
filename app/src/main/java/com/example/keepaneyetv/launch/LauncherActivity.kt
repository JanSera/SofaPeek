package com.example.keepaneyetv.launch

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.example.keepaneyetv.BuildConfig
import com.example.keepaneyetv.R
import com.example.keepaneyetv.app.App
import com.example.keepaneyetv.camera.CameraConfig
import com.example.keepaneyetv.onboarding.OverlayPermissionScreen
import com.example.keepaneyetv.overlay.OverlayService
import com.example.keepaneyetv.player.PlayerConstants
import com.example.keepaneyetv.quickmenu.QuickMenuActivity
import com.example.keepaneyetv.settings.Corner
import com.example.keepaneyetv.settings.HideMode
import com.example.keepaneyetv.settings.SettingsActivity
import com.example.keepaneyetv.settings.SettingsRepository
import com.example.keepaneyetv.settings.WindowSize
import com.example.keepaneyetv.ui.theme.KeepAnEyeTVTheme
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class LauncherActivity : AppCompatActivity() {
    private var granted by mutableStateOf(false)
    private var settingsFailures by mutableIntStateOf(0)
    private var toggled = false
    private var loaded = false
    private var camera: CameraConfig? = null
    private var passwordOk = true
    private lateinit var routeIntent: Intent
    private val routeMutex = Mutex()
    // Launches delivered and not yet handled.
    private var pending = 0

    @OptIn(ExperimentalTvMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settingsFailures = savedInstanceState?.getInt(STATE_FAILURES) ?: 0
        if (openQuickMenuNow(intent)) return
        // A recreated instance routes again, so it never stays on a Permission OK screen.
        route(intent, savedInstanceState == null)
        setContent {
            KeepAnEyeTVTheme {
                Surface(Modifier.fillMaxSize(), shape = RectangleShape) {
                    if (granted) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(stringResource(R.string.permission_ok))
                        }
                    } else {
                        OverlayPermissionScreen(
                            settingsFailures = settingsFailures,
                            onOpenSettings = ::openOverlaySettings,
                            onCheckAgain = ::checkPermission,
                        )
                    }
                }
            }
        }
    }

    /**
     * Every launch arrives here: the manifest has launchMode singleTask, so a start while this activity is
     * still alive (Home pressed early, quick successive starts) is delivered as a new intent, not dropped.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // onResume must not act on the state of the previous launch.
        toggled = false
        loaded = false
        if (openQuickMenuNow(intent)) return
        route(intent, true)
    }

    /**
     * The overlay already plays: opens the quick menu at once, without drawing this screen, reading the settings
     * or touching the KeyStore. The service stops itself without a camera or a readable password, so a running
     * service means LaunchRoute.QuickMenu. Debug extras and queued launches take the normal route.
     */
    private fun openQuickMenuNow(launchIntent: Intent): Boolean {
        if (pending > 0 || !OverlayService.running || !Settings.canDrawOverlays(this)) return false
        if (BuildConfig.DEBUG && DEBUG_EXTRAS.any(launchIntent::hasExtra)) return false
        toggled = true
        startQuickMenu()
        return true
    }

    private fun startQuickMenu() {
        startActivity(
            Intent(this, QuickMenuActivity::class.java)
                // A clean task: a Settings screen left behind is cleared, Back returns to what was playing.
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        finish()
    }

    /**
     * Runs one launch: debug extras (every launch), then the route. Launches are handled one after the other
     * and the last one wins: while another launch is queued, this one only writes its extras.
     * [writeExtras] is false when the system recreates the activity.
     */
    private fun route(launchIntent: Intent, writeExtras: Boolean) {
        val container = (application as App).container
        pending++
        lifecycleScope.launch {
            routeMutex.withLock {
                var wroteExtras = false
                try {
                    // Debug extras go into the settings before anything is toggled or started.
                    wroteExtras = BuildConfig.DEBUG && writeExtras &&
                        writeDebugExtras(container.settingsRepository, launchIntent)
                    // Pending only grows while this block runs. If a launch is queued now, it routes instead.
                    if (pending == 1) {
                        camera = try {
                            container.settingsRepository.flow.first().cameras.firstOrNull()
                        } catch (e: IOException) {
                            // Never log the message. Route as without a camera: the form opens and can save again.
                            Log.w(PlayerConstants.LOG_TAG, "settings read failed: io error")
                            null
                        }
                        // KeyStore calls stay off the main thread.
                        passwordOk = withContext(Dispatchers.Default) {
                            camera?.encryptedPassword?.let { container.passwordCipher.decrypt(it) != null } ?: true
                        }
                    }
                } finally {
                    pending--
                }
                if (pending > 0) return@withLock
                toggled = false
                if (wroteExtras && OverlayService.running) {
                    // The service follows the settings flow; it is not stopped.
                    toggled = true
                    finish()
                    return@withLock
                }
                routeIntent = launchIntent
                loaded = true
                checkPermission()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        checkPermission()
    }

    private fun checkPermission() {
        granted = Settings.canDrawOverlays(this)
        if (!loaded || toggled) return
        when (LaunchRoute.decide(granted, camera, passwordOk, OverlayService.running)) {
            LaunchRoute.Onboarding -> Unit
            LaunchRoute.CameraForm -> {
                toggled = true
                startActivity(
                    Intent(this, SettingsActivity::class.java)
                        .putExtra(SettingsActivity.EXTRA_ONBOARDING, true)
                        // Reuse an unsaved form that is still open below this activity.
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                )
                finish()
            }
            LaunchRoute.QuickMenu -> {
                toggled = true
                startQuickMenu()
            }
            LaunchRoute.StartService -> {
                toggled = true
                startService()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_FAILURES, settingsFailures)
    }

    private fun startService() {
        val serviceIntent = Intent(this, OverlayService::class.java)
        if (BuildConfig.DEBUG) {
            if (routeIntent.hasExtra(OverlayService.EXTRA_FORCE_TCP)) {
                serviceIntent.putExtra(
                    OverlayService.EXTRA_FORCE_TCP,
                    routeIntent.getBooleanExtra(
                        OverlayService.EXTRA_FORCE_TCP,
                        PlayerConstants.FORCE_RTP_TCP,
                    ),
                )
            }
            serviceIntent.putExtra(
                OverlayService.EXTRA_STREAM,
                routeIntent.getStringExtra(OverlayService.EXTRA_STREAM),
            )
        }
        ContextCompat.startForegroundService(this, serviceIntent)
        finish()
    }

    /** Debug only. Writes the launch extras into the settings. Returns true if any of them is present. */
    private suspend fun writeDebugExtras(repository: SettingsRepository, intent: Intent): Boolean {
        if (DEBUG_EXTRAS.none(intent::hasExtra)) return false
        if (intent.hasExtra(EXTRA_CORNER) && intent.getStringExtra(EXTRA_CORNER) == null) {
            Log.w(PlayerConstants.LOG_TAG, "corner extra is not a string, no change")
        }
        if (intent.hasExtra(EXTRA_SIZE) && intent.getStringExtra(EXTRA_SIZE) == null) {
            Log.w(PlayerConstants.LOG_TAG, "size extra is not a string, no change")
        }
        val corner = intent.getStringExtra(EXTRA_CORNER)?.let {
            when (it) {
                "TL" -> Corner.TOP_LEFT
                "TR" -> Corner.TOP_RIGHT
                "BL" -> Corner.BOTTOM_LEFT
                "BR" -> Corner.BOTTOM_RIGHT
                else -> null.also { Log.w(PlayerConstants.LOG_TAG, "unknown corner extra, no change") }
            }
        }
        val size = intent.getStringExtra(EXTRA_SIZE)?.let {
            WindowSize.entries.firstOrNull { size -> size.name == it }
                ?: null.also { Log.w(PlayerConstants.LOG_TAG, "unknown size extra, no change") }
        }
        val dot = boolExtra(intent, EXTRA_DOT)
        val name = boolExtra(intent, EXTRA_SHOW_NAME)
        val status = boolExtra(intent, EXTRA_SHOW_STATUS)
        val meter = boolExtra(intent, EXTRA_SHOW_METER)
        try {
            repository.update {
                it.copy(
                    corner = corner ?: it.corner,
                    size = size ?: it.size,
                    hideMode = dot?.let { d -> if (d) HideMode.DOT else HideMode.NEVER } ?: it.hideMode,
                    showCameraName = name ?: it.showCameraName,
                    showConnectionStatus = status ?: it.showConnectionStatus,
                    showSoundMeter = meter ?: it.showSoundMeter,
                )
            }
        } catch (e: IOException) {
            Log.w(PlayerConstants.LOG_TAG, "debug extras not written: io error")
        }
        return true
    }

    private fun boolExtra(intent: Intent, key: String): Boolean? {
        if (!intent.hasExtra(key)) return null
        if (intent.getBooleanExtra(key, false) != intent.getBooleanExtra(key, true)) {
            Log.w(PlayerConstants.LOG_TAG, "extra $key is not a boolean, no change")
            return null
        }
        return intent.getBooleanExtra(key, false)
    }

    private fun openOverlaySettings() {
        try {
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:$packageName".toUri())
            )
        } catch (e: ActivityNotFoundException) {
            settingsFailures++
        } catch (e: SecurityException) {
            settingsFailures++
        }
    }

    private companion object {
        const val STATE_FAILURES = "settings_failures"
        const val EXTRA_CORNER = "corner"
        const val EXTRA_SIZE = "size"
        const val EXTRA_DOT = "dot"
        const val EXTRA_SHOW_NAME = "show_name"
        const val EXTRA_SHOW_STATUS = "show_status"
        const val EXTRA_SHOW_METER = "show_meter"
        val DEBUG_EXTRAS =
            listOf(EXTRA_CORNER, EXTRA_SIZE, EXTRA_DOT, EXTRA_SHOW_NAME, EXTRA_SHOW_STATUS, EXTRA_SHOW_METER)
    }
}
