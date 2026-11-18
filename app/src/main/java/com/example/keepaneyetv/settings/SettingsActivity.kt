package com.example.keepaneyetv.settings

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.example.keepaneyetv.settings.ui.CameraFormScreen
import com.example.keepaneyetv.settings.ui.OptionSheet
import com.example.keepaneyetv.settings.ui.SettingKey
import com.example.keepaneyetv.settings.ui.SettingsScreen
import com.example.keepaneyetv.settings.ui.pickerSpec
import com.example.keepaneyetv.ui.theme.KeepAnEyeTVTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class SettingsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = (application as App).container.settingsRepository
        val cipher = (application as App).container.passwordCipher
        // Onboarding step 2: the form opens directly; Save starts the overlay, Back or Cancel just finishes.
        val onboarding = intent.getBooleanExtra(EXTRA_ONBOARDING, false)
        setContent {
            KeepAnEyeTVTheme {
                val settings by repository.flow.collectAsState(initial = null)
                val scope = rememberCoroutineScope()
                val listState = rememberLazyListState()
                var picker by rememberSaveable { mutableStateOf<SettingKey?>(null) }
                // The row that has or last had focus. It gets focus again when the sheet closes.
                var focusKey by rememberSaveable { mutableStateOf(SettingKey.CAMERA) }
                var cameraForm by rememberSaveable { mutableStateOf(onboarding) }
                val open = picker
                BackHandler(enabled = open != null) { picker = null }
                fun closeForm() {
                    if (onboarding) finish() else cameraForm = false
                }
                BackHandler(enabled = cameraForm) { closeForm() }

                val current = settings
                if (current != null && cameraForm) {
                    val initial = remember {
                        val camera = current.cameras.firstOrNull()
                        when {
                            camera != null -> CameraFormState.fromCameraConfig(camera, cipher::decrypt)
                            // Debug builds only (release values are blank). Never log these values.
                            BuildConfig.DEBUG && BuildConfig.DEV_CAMERA_URL_MAIN.isNotBlank() ->
                                CameraFormState.fromUrls(BuildConfig.DEV_CAMERA_URL_MAIN, BuildConfig.DEV_CAMERA_URL_SUB)
                            else -> CameraFormState()
                        }
                    }
                    CameraFormScreen(
                        initial = initial,
                        encrypt = cipher::encrypt,
                        onSave = { config ->
                            scope.launch {
                                repository.update { it.copy(cameras = listOf(config)) }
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
                } else if (current != null) {
                    SettingsScreen(
                        settings = current,
                        listState = listState,
                        focusKey = focusKey,
                        sheetOpen = open != null,
                        onFocused = { focusKey = it },
                        onOpenPicker = { picker = it },
                        onOpenCamera = { cameraForm = true },
                        onUpdate = { transform -> scope.launch { repository.update(transform) } },
                    )
                    if (open != null) {
                        val spec = pickerSpec(open, current)
                        OptionSheet(
                            title = spec.title,
                            description = spec.description,
                            options = spec.options,
                            selectedIndex = spec.selectedIndex,
                            onSelect = { index ->
                                scope.launch {
                                    repository.update { spec.apply(it, index) }
                                    if (open == SettingKey.LANGUAGE) {
                                        // The change recreates the activity, which restores focusKey and the scroll.
                                        // When the sheet closes, focus briefly lands on another row and the list
                                        // scrolls; wait until the screen has moved focus back to Language.
                                        repeat(2) { withFrameNanos { } }
                                        withTimeoutOrNull(1_000) {
                                            snapshotFlow { focusKey == SettingKey.LANGUAGE && !listState.isScrollInProgress }
                                                .first { it }
                                        }
                                        AppCompatDelegate.setApplicationLocales(
                                            LocaleHelper.locales(spec.apply(current, index).language)
                                        )
                                    }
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
    }
}
