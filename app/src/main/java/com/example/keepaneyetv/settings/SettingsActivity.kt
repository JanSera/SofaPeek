package com.example.keepaneyetv.settings

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.core.content.ContextCompat
import com.example.keepaneyetv.BuildConfig
import com.example.keepaneyetv.app.App
import com.example.keepaneyetv.app.LocaleHelper
import com.example.keepaneyetv.overlay.OverlayService
import com.example.keepaneyetv.player.PlayerConstants
import com.example.keepaneyetv.settings.ui.CameraFormScreen
import com.example.keepaneyetv.settings.ui.OptionSheet
import com.example.keepaneyetv.settings.ui.SettingKey
import com.example.keepaneyetv.settings.ui.SettingsScreen
import com.example.keepaneyetv.settings.ui.pickerSpec
import com.example.keepaneyetv.ui.theme.KeepAnEyeTVTheme
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class SettingsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = (application as App).container.settingsRepository
        val cipher = (application as App).container.passwordCipher
        // Onboarding step 2: the form opens directly; Save starts the overlay, Back or Cancel just finishes.
        val onboarding = intent.getBooleanExtra(EXTRA_ONBOARDING, false)
        // A read error shows the defaults, so the screen stays usable; saving logs its own error.
        val settingsFlow = repository.flow.catch { e ->
            if (e !is IOException) throw e
            Log.w(TAG, "settings read failed: io error")
            emit(AppSettings())
        }
        setContent {
            KeepAnEyeTVTheme {
                val settings by settingsFlow.collectAsState(initial = null)
                val scope = rememberCoroutineScope()
                val listState = rememberLazyListState()
                var picker by rememberSaveable { mutableStateOf<SettingKey?>(null) }
                // The row that has or last had focus. It gets focus again when the sheet closes.
                var focusKey by rememberSaveable { mutableStateOf(SettingKey.CAMERA) }
                // The row that has focus now, also while focusKey is held.
                var focusedNow by remember { mutableStateOf<SettingKey?>(null) }
                // Set from a language pick until focus is back on Language, across the recreation.
                var holdLanguageFocus by rememberSaveable { mutableStateOf(false) }
                var cameraForm by rememberSaveable { mutableStateOf(onboarding) }
                val open = picker
                BackHandler(enabled = open != null) { picker = null }
                fun closeForm() {
                    if (onboarding) finish() else cameraForm = false
                }
                BackHandler(enabled = cameraForm) { closeForm() }

                // A language pick recreates the activity, which restores focusKey and the scroll. When the
                // sheet closes, focus briefly lands on another row and the list scrolls; focusKey stays on
                // Language until the screen has moved focus back there.
                LaunchedEffect(holdLanguageFocus) {
                    if (!holdLanguageFocus) return@LaunchedEffect
                    repeat(2) { withFrameNanos { } }
                    withTimeoutOrNull(1_000) {
                        snapshotFlow { focusedNow == SettingKey.LANGUAGE && !listState.isScrollInProgress }.first { it }
                    }
                    holdLanguageFocus = false
                }

                val current = settings
                if (current != null && cameraForm) {
                    // KeyStore calls stay off the main thread.
                    val initial by produceState<CameraFormState?>(null) {
                        value = withContext(Dispatchers.Default) {
                            val camera = current.cameras.firstOrNull()
                            when {
                                camera != null -> CameraFormState.fromCameraConfig(camera, cipher::decrypt)
                                // Debug builds only (release values are blank). Never log these values.
                                BuildConfig.DEBUG && BuildConfig.DEV_CAMERA_URL_MAIN.isNotBlank() ->
                                    CameraFormState.fromUrls(BuildConfig.DEV_CAMERA_URL_MAIN, BuildConfig.DEV_CAMERA_URL_SUB)
                                else -> CameraFormState()
                            }
                        }
                    }
                    initial?.let { state ->
                        CameraFormScreen(
                            initial = state,
                            encrypt = cipher::encrypt,
                            onSave = { config ->
                                scope.launch {
                                    // On a write error the form stays open; Save can be pressed again.
                                    if (!save(repository) { it.copy(cameras = listOf(config)) }) return@launch
                                    if (onboarding) {
                                        ContextCompat.startForegroundService(
                                            this@SettingsActivity,
                                            Intent(this@SettingsActivity, OverlayService::class.java),
                                        )
                                        finish()
                                    } else {
                                        focusKey = SettingKey.CAMERA
                                        cameraForm = false
                                    }
                                }
                            },
                            onCancel = { closeForm() },
                            showStepLabel = onboarding,
                        )
                    }
                } else if (current != null) {
                    SettingsScreen(
                        settings = current,
                        listState = listState,
                        focusKey = focusKey,
                        sheetOpen = open != null,
                        onFocused = {
                            focusedNow = it
                            if (!holdLanguageFocus) focusKey = it
                        },
                        onOpenPicker = { picker = it },
                        onOpenCamera = { cameraForm = true },
                        onUpdate = { transform -> scope.launch { save(repository, transform) } },
                    )
                    if (open != null) {
                        val spec = pickerSpec(open, current)
                        OptionSheet(
                            title = spec.title,
                            description = spec.description,
                            options = spec.options,
                            selectedIndex = spec.selectedIndex,
                            onSelect = { index ->
                                if (open == SettingKey.LANGUAGE) {
                                    holdLanguageFocus = true
                                    // Back right after the pick destroys this activity: the write runs in a scope
                                    // that outlives it, and the locales are applied now, while an AppCompat
                                    // activity exists (on Android 13+ setApplicationLocales needs one).
                                    appScope.launch { save(repository) { spec.apply(it, index) } }
                                    AppCompatDelegate.setApplicationLocales(
                                        LocaleHelper.locales(spec.apply(current, index).language)
                                    )
                                } else {
                                    scope.launch { save(repository) { spec.apply(it, index) } }
                                }
                                picker = null
                            },
                        )
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_ONBOARDING = "onboarding"
        private const val TAG = PlayerConstants.LOG_TAG

        // Lives as long as the process, for writes that must finish after the activity is gone.
        private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

        /** Writes the settings. A write error is logged (never its message) and gives false; no crash. */
        private suspend fun save(repository: SettingsRepository, transform: (AppSettings) -> AppSettings): Boolean =
            try {
                repository.update(transform)
                true
            } catch (e: IOException) {
                Log.w(TAG, "settings not saved: io error")
                false
            }
    }
}
