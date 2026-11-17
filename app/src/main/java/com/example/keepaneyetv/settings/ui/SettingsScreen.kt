package com.example.keepaneyetv.settings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.example.keepaneyetv.R
import com.example.keepaneyetv.settings.AppLanguage
import com.example.keepaneyetv.settings.AppSettings
import com.example.keepaneyetv.settings.AudioMode
import com.example.keepaneyetv.settings.Corner
import com.example.keepaneyetv.settings.HideMode
import com.example.keepaneyetv.settings.Sensitivity
import com.example.keepaneyetv.settings.StreamQuality
import com.example.keepaneyetv.settings.WindowSize
import com.example.keepaneyetv.ui.theme.KaeBg
import com.example.keepaneyetv.ui.theme.KaeText
import com.example.keepaneyetv.ui.theme.KaeTextMuted

enum class SettingKey {
    CAMERA, STREAM_QUALITY,
    CORNER, SIZE, HIDE_MODE, SHOW_NAME, SHOW_STATUS, SHOW_METER,
    AUDIO_MODE, SOUND_DETECTION, SOUND_SENSITIVITY, MOTION_DETECTION, MOTION_SENSITIVITY,
    LANGUAGE,
}

/** What the option picker shows for one setting. [apply] gets the chosen option index. */
class PickerSpec(
    val title: String,
    val options: List<PickerOption>,
    val selectedIndex: Int,
    val apply: (AppSettings, Int) -> AppSettings,
)

@Composable
private fun cornerLabel(v: Corner) = stringResource(
    when (v) {
        Corner.TOP_LEFT -> R.string.settings_corner_top_left
        Corner.TOP_RIGHT -> R.string.settings_corner_top_right
        Corner.BOTTOM_LEFT -> R.string.settings_corner_bottom_left
        Corner.BOTTOM_RIGHT -> R.string.settings_corner_bottom_right
    }
)

@Composable
private fun sizeLabel(v: WindowSize) = stringResource(
    when (v) {
        WindowSize.S -> R.string.settings_size_small
        WindowSize.M -> R.string.settings_size_medium
        WindowSize.L -> R.string.settings_size_large
    }
)

@Composable
private fun qualityLabel(v: StreamQuality) = stringResource(
    when (v) {
        StreamQuality.HIGH -> R.string.settings_quality_high
        StreamQuality.LOW -> R.string.settings_quality_low
    }
)

@Composable
private fun hideLabel(v: HideMode) = stringResource(
    when (v) {
        HideMode.NEVER -> R.string.settings_hide_never
        HideMode.DOT -> R.string.settings_hide_dot
    }
)

@Composable
private fun audioLabel(v: AudioMode) = stringResource(
    when (v) {
        AudioMode.MUTED -> R.string.settings_audio_muted
        AudioMode.ON -> R.string.settings_audio_on
        AudioMode.ON_EVENT -> R.string.settings_audio_on_event
    }
)

@Composable
private fun sensitivityLabel(v: Sensitivity) = stringResource(
    when (v) {
        Sensitivity.LOW -> R.string.settings_sensitivity_low
        Sensitivity.MEDIUM -> R.string.settings_sensitivity_medium
        Sensitivity.HIGH -> R.string.settings_sensitivity_high
    }
)

@Composable
private fun languageLabel(v: AppLanguage) = stringResource(
    when (v) {
        AppLanguage.SYSTEM -> R.string.settings_language_system
        AppLanguage.EN -> R.string.settings_language_en
        AppLanguage.CS -> R.string.settings_language_cs
    }
)

@Composable
private fun settingLabel(key: SettingKey) = stringResource(
    when (key) {
        SettingKey.CAMERA -> R.string.settings_camera
        SettingKey.STREAM_QUALITY -> R.string.settings_stream_quality
        SettingKey.CORNER -> R.string.settings_corner
        SettingKey.SIZE -> R.string.settings_size
        SettingKey.HIDE_MODE -> R.string.settings_hide_mode
        SettingKey.SHOW_NAME -> R.string.settings_show_name
        SettingKey.SHOW_STATUS -> R.string.settings_show_status
        SettingKey.SHOW_METER -> R.string.settings_show_meter
        SettingKey.AUDIO_MODE -> R.string.settings_audio_mode
        SettingKey.SOUND_DETECTION -> R.string.settings_sound_detection
        SettingKey.SOUND_SENSITIVITY -> R.string.settings_sound_sensitivity
        SettingKey.MOTION_DETECTION -> R.string.settings_motion_detection
        SettingKey.MOTION_SENSITIVITY -> R.string.settings_motion_sensitivity
        SettingKey.LANGUAGE -> R.string.settings_language
    }
)

@Composable
private fun <T> enumOptions(values: List<T>, label: @Composable (T) -> String): List<PickerOption> =
    values.map { PickerOption(label(it)) }

/** Builds the picker for [key]. Only the keys that open a picker are valid. */
@Composable
fun pickerSpec(key: SettingKey, s: AppSettings): PickerSpec {
    val title = settingLabel(key)
    return when (key) {
        SettingKey.CORNER -> PickerSpec(title, enumOptions(Corner.entries) { cornerLabel(it) }, s.corner.ordinal) { a, i ->
            a.copy(corner = Corner.entries[i])
        }
        SettingKey.SIZE -> PickerSpec(title, enumOptions(WindowSize.entries) { sizeLabel(it) }, s.size.ordinal) { a, i ->
            a.copy(size = WindowSize.entries[i])
        }
        SettingKey.HIDE_MODE -> PickerSpec(title, enumOptions(HideMode.entries) { hideLabel(it) }, s.hideMode.ordinal) { a, i ->
            a.copy(hideMode = HideMode.entries[i])
        }
        SettingKey.AUDIO_MODE -> PickerSpec(title, enumOptions(AudioMode.entries) { audioLabel(it) }, s.audioMode.ordinal) { a, i ->
            a.copy(audioMode = AudioMode.entries[i])
        }
        SettingKey.SOUND_SENSITIVITY -> PickerSpec(title, enumOptions(Sensitivity.entries) { sensitivityLabel(it) }, s.soundSensitivity.ordinal) { a, i ->
            a.copy(soundSensitivity = Sensitivity.entries[i])
        }
        SettingKey.MOTION_SENSITIVITY -> PickerSpec(title, enumOptions(Sensitivity.entries) { sensitivityLabel(it) }, s.motionSensitivity.ordinal) { a, i ->
            a.copy(motionSensitivity = Sensitivity.entries[i])
        }
        SettingKey.LANGUAGE -> PickerSpec(title, enumOptions(AppLanguage.entries) { languageLabel(it) }, s.language.ordinal) { a, i ->
            a.copy(language = AppLanguage.entries[i])
        }
        SettingKey.STREAM_QUALITY -> {
            val warning = stringResource(R.string.settings_quality_high_warning)
            val options = StreamQuality.entries.map { q ->
                PickerOption(qualityLabel(q), if (q == StreamQuality.HIGH) warning else null)
            }
            PickerSpec(title, options, s.streamQuality.ordinal) { a, i ->
                a.copy(streamQuality = StreamQuality.entries[i])
            }
        }
        else -> error("No picker for $key")
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    listState: LazyListState,
    initialFocus: SettingKey,
    onOpenPicker: (SettingKey) -> Unit,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
) {
    // Focus is requested once, by the row that is composed first with the wanted key.
    var focusPending by remember { mutableStateOf(true) }
    val on = stringResource(R.string.settings_on)
    val off = stringResource(R.string.settings_off)

    @Composable
    fun Row(
        key: SettingKey,
        value: String,
        dimValue: Boolean = false,
        onClick: () -> Unit,
    ) {
        val requester = remember { FocusRequester() }
        if (key == initialFocus) {
            LaunchedEffect(Unit) {
                if (focusPending) {
                    focusPending = false
                    requester.requestFocus()
                }
            }
        }
        SettingsRow(
            label = settingLabel(key),
            value = value,
            dimValue = dimValue,
            modifier = if (key == initialFocus) Modifier.focusRequester(requester) else Modifier,
            onClick = onClick,
        )
    }

    fun LazyListScope.section(@androidx.annotation.StringRes title: Int) {
        item(key = "section_$title", contentType = "section") {
            Text(
                stringResource(title),
                style = MaterialTheme.typography.labelMedium,
                color = KaeTextMuted,
                modifier = Modifier.padding(start = 18.dp, top = 15.dp, bottom = 6.dp),
            )
        }
    }

    fun LazyListScope.row(key: SettingKey, content: @Composable () -> Unit) {
        item(key = key.name, contentType = "row") { content() }
    }

    val camera = settings.cameras.firstOrNull()
    val noSubStream = camera != null && camera.subUrl.isNullOrBlank()

    Column(
        modifier = Modifier.fillMaxSize().background(KaeBg).padding(horizontal = 72.dp, vertical = 48.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineLarge,
            color = KaeText,
        )
        LazyColumn(
            state = listState,
            modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
        ) {
            section(R.string.settings_section_camera)
            row(SettingKey.CAMERA) {
                // The camera form arrives in M3-T5; the row does nothing yet.
                Row(SettingKey.CAMERA, camera?.name ?: stringResource(R.string.settings_camera_not_set)) {}
            }
            row(SettingKey.STREAM_QUALITY) {
                if (noSubStream) {
                    Row(SettingKey.STREAM_QUALITY, stringResource(R.string.settings_quality_no_sub)) {}
                } else {
                    Row(SettingKey.STREAM_QUALITY, qualityLabel(settings.streamQuality)) {
                        onOpenPicker(SettingKey.STREAM_QUALITY)
                    }
                }
            }

            section(R.string.settings_section_window)
            row(SettingKey.CORNER) {
                Row(SettingKey.CORNER, cornerLabel(settings.corner)) { onOpenPicker(SettingKey.CORNER) }
            }
            row(SettingKey.SIZE) {
                Row(SettingKey.SIZE, sizeLabel(settings.size)) { onOpenPicker(SettingKey.SIZE) }
            }
            row(SettingKey.HIDE_MODE) {
                Row(SettingKey.HIDE_MODE, hideLabel(settings.hideMode)) { onOpenPicker(SettingKey.HIDE_MODE) }
            }
            row(SettingKey.SHOW_NAME) {
                Row(SettingKey.SHOW_NAME, if (settings.showCameraName) on else off) {
                    onUpdate { it.copy(showCameraName = !it.showCameraName) }
                }
            }
            row(SettingKey.SHOW_STATUS) {
                Row(SettingKey.SHOW_STATUS, if (settings.showConnectionStatus) on else off) {
                    onUpdate { it.copy(showConnectionStatus = !it.showConnectionStatus) }
                }
            }
            row(SettingKey.SHOW_METER) {
                Row(SettingKey.SHOW_METER, if (settings.showSoundMeter) on else off) {
                    onUpdate { it.copy(showSoundMeter = !it.showSoundMeter) }
                }
            }

            section(R.string.settings_section_audio)
            row(SettingKey.AUDIO_MODE) {
                Row(SettingKey.AUDIO_MODE, audioLabel(settings.audioMode)) { onOpenPicker(SettingKey.AUDIO_MODE) }
            }
            row(SettingKey.SOUND_DETECTION) {
                Row(SettingKey.SOUND_DETECTION, if (settings.soundDetection) on else off) {
                    onUpdate { it.copy(soundDetection = !it.soundDetection) }
                }
            }
            row(SettingKey.SOUND_SENSITIVITY) {
                Row(
                    SettingKey.SOUND_SENSITIVITY,
                    sensitivityLabel(settings.soundSensitivity),
                    dimValue = !settings.soundDetection,
                ) { onOpenPicker(SettingKey.SOUND_SENSITIVITY) }
            }
            row(SettingKey.MOTION_DETECTION) {
                Row(SettingKey.MOTION_DETECTION, if (settings.motionDetection) on else off) {
                    onUpdate { it.copy(motionDetection = !it.motionDetection) }
                }
            }
            row(SettingKey.MOTION_SENSITIVITY) {
                Row(
                    SettingKey.MOTION_SENSITIVITY,
                    sensitivityLabel(settings.motionSensitivity),
                    dimValue = !settings.motionDetection,
                ) { onOpenPicker(SettingKey.MOTION_SENSITIVITY) }
            }

            section(R.string.settings_section_language)
            row(SettingKey.LANGUAGE) {
                Row(SettingKey.LANGUAGE, languageLabel(settings.language)) { onOpenPicker(SettingKey.LANGUAGE) }
            }
        }
    }
}
