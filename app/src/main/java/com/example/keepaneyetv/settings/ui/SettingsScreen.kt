package com.example.keepaneyetv.settings.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.example.keepaneyetv.R
import com.example.keepaneyetv.camera.CameraConfig
import com.example.keepaneyetv.camera.RtspUrl
import com.example.keepaneyetv.camera.RtspUrlResult
import com.example.keepaneyetv.settings.AppLanguage
import com.example.keepaneyetv.settings.AppSettings
import com.example.keepaneyetv.settings.AudioMode
import com.example.keepaneyetv.settings.Corner
import com.example.keepaneyetv.settings.HideMode
import com.example.keepaneyetv.settings.Sensitivity
import com.example.keepaneyetv.settings.StreamQuality
import com.example.keepaneyetv.settings.WindowSize
import com.example.keepaneyetv.ui.theme.KaeAccent
import com.example.keepaneyetv.ui.theme.KaeAccentSoft
import com.example.keepaneyetv.ui.theme.KaeBg
import com.example.keepaneyetv.ui.theme.KaeBgDeep
import com.example.keepaneyetv.ui.theme.KaeOffline
import com.example.keepaneyetv.ui.theme.KaeStroke
import com.example.keepaneyetv.ui.theme.KaeSurface
import com.example.keepaneyetv.ui.theme.KaeText
import com.example.keepaneyetv.ui.theme.KaeTextBody
import com.example.keepaneyetv.ui.theme.KaeTextMuted
import com.example.keepaneyetv.ui.theme.KaeWarnBg
import com.example.keepaneyetv.ui.theme.KaeWarnText

enum class SettingKey {
    CAMERA, STREAM_QUALITY,
    CORNER, SIZE, HIDE_MODE, SHOW_NAME, SHOW_STATUS, SHOW_METER,
    AUDIO_MODE, SOUND_DETECTION, SOUND_SENSITIVITY, MOTION_DETECTION, MOTION_SENSITIVITY,
    LANGUAGE,
}

/** What the option sheet shows for one setting. [apply] gets the chosen option index. */
class PickerSpec(
    val title: String,
    val description: String,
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
private fun settingDescription(key: SettingKey) = stringResource(
    when (key) {
        SettingKey.CAMERA -> R.string.settings_desc_camera
        SettingKey.STREAM_QUALITY -> R.string.settings_desc_stream_quality
        SettingKey.CORNER -> R.string.settings_desc_corner
        SettingKey.SIZE -> R.string.settings_desc_size
        SettingKey.HIDE_MODE -> R.string.settings_desc_hide_mode
        SettingKey.SHOW_NAME -> R.string.settings_desc_show_name
        SettingKey.SHOW_STATUS -> R.string.settings_desc_show_status
        SettingKey.SHOW_METER -> R.string.settings_desc_show_meter
        SettingKey.AUDIO_MODE -> R.string.settings_desc_audio_mode
        SettingKey.SOUND_DETECTION -> R.string.settings_desc_sound_detection
        SettingKey.SOUND_SENSITIVITY -> R.string.settings_desc_sound_sensitivity
        SettingKey.MOTION_DETECTION -> R.string.settings_desc_motion_detection
        SettingKey.MOTION_SENSITIVITY -> R.string.settings_desc_motion_sensitivity
        SettingKey.LANGUAGE -> R.string.settings_desc_language
    }
)

@Composable
private fun <T> enumOptions(
    values: List<T>,
    label: @Composable (T) -> String,
    subtitle: @Composable (T) -> String? = { null },
): List<PickerOption> = values.map { PickerOption(label(it), subtitle(it)) }

/** Builds the option sheet for [key]. Only the keys that open a sheet are valid. */
@Composable
fun pickerSpec(key: SettingKey, s: AppSettings): PickerSpec {
    val title = settingLabel(key)
    val desc = settingDescription(key)
    return when (key) {
        SettingKey.CORNER -> PickerSpec(title, desc, enumOptions(Corner.entries, { cornerLabel(it) }), s.corner.ordinal) { a, i ->
            a.copy(corner = Corner.entries[i])
        }
        SettingKey.SIZE -> PickerSpec(title, desc, enumOptions(WindowSize.entries, { sizeLabel(it) }), s.size.ordinal) { a, i ->
            a.copy(size = WindowSize.entries[i])
        }
        SettingKey.HIDE_MODE -> PickerSpec(
            title, desc,
            enumOptions(
                HideMode.entries,
                { hideLabel(it) },
                { if (it == HideMode.DOT) stringResource(R.string.settings_hide_dot_sub) else null },
            ),
            s.hideMode.ordinal,
        ) { a, i -> a.copy(hideMode = HideMode.entries[i]) }
        SettingKey.AUDIO_MODE -> PickerSpec(
            title, desc,
            enumOptions(
                AudioMode.entries,
                { audioLabel(it) },
                { if (it == AudioMode.ON_EVENT) stringResource(R.string.settings_audio_on_event_sub) else null },
            ),
            s.audioMode.ordinal,
        ) { a, i -> a.copy(audioMode = AudioMode.entries[i]) }
        SettingKey.SOUND_SENSITIVITY -> PickerSpec(title, desc, enumOptions(Sensitivity.entries, { sensitivityLabel(it) }), s.soundSensitivity.ordinal) { a, i ->
            a.copy(soundSensitivity = Sensitivity.entries[i])
        }
        SettingKey.MOTION_SENSITIVITY -> PickerSpec(title, desc, enumOptions(Sensitivity.entries, { sensitivityLabel(it) }), s.motionSensitivity.ordinal) { a, i ->
            a.copy(motionSensitivity = Sensitivity.entries[i])
        }
        SettingKey.LANGUAGE -> PickerSpec(title, desc, enumOptions(AppLanguage.entries, { languageLabel(it) }), s.language.ordinal) { a, i ->
            a.copy(language = AppLanguage.entries[i])
        }
        SettingKey.STREAM_QUALITY -> {
            val options = listOf(
                PickerOption(
                    stringResource(R.string.settings_quality_high_option),
                    stringResource(R.string.settings_quality_high_sub),
                    stringResource(R.string.settings_quality_high_warning),
                ),
                PickerOption(stringResource(R.string.settings_quality_low_option), stringResource(R.string.settings_quality_low_sub)),
            )
            PickerSpec(title, stringResource(R.string.settings_sheet_quality_desc), options, s.streamQuality.ordinal) { a, i ->
                a.copy(streamQuality = StreamQuality.entries[i])
            }
        }
        else -> error("No sheet for $key")
    }
}

/**
 * Settings list with the right panel (UI_SPEC 4.8). [focusKey] is the row that has or last had focus;
 * it gets focus when the screen starts and after the option sheet closes ([sheetOpen] turns false).
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    listState: LazyListState,
    focusKey: SettingKey,
    sheetOpen: Boolean,
    onFocused: (SettingKey) -> Unit,
    onOpenPicker: (SettingKey) -> Unit,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
) {
    val requesters = remember { SettingKey.entries.associateWith { FocusRequester() } }
    // Runs at start and each time the sheet closes, never on a D-pad move. The target is read when
    // the effect starts: when the sheet's focused option goes away, Compose may first put focus on
    // another row (which updates focusKey) before this request moves it back.
    LaunchedEffect(sheetOpen) {
        if (!sheetOpen) {
            val target = requesters.getValue(focusKey)
            // Wait one frame so the row is composed (at start) and the sheet is gone (after close).
            withFrameNanos { }
            target.requestFocus()
        }
    }

    @Composable
    fun Item(
        key: SettingKey,
        value: String? = null,
        switchOn: Boolean? = null,
        dimValue: Boolean = false,
        onClick: () -> Unit,
    ) {
        SettingsRow(
            label = settingLabel(key),
            value = value,
            switchOn = switchOn,
            dimValue = dimValue,
            modifier = Modifier.focusRequester(requesters.getValue(key)),
            onFocused = { onFocused(key) },
            onClick = onClick,
        )
    }

    fun LazyListScope.section(@StringRes title: Int, first: Boolean = false) {
        item(key = "section_$title", contentType = "section") {
            Text(
                stringResource(title),
                style = MaterialTheme.typography.labelLarge,
                fontSize = 10.5.sp,
                color = KaeTextMuted,
                modifier = Modifier.padding(start = 3.dp, end = 3.dp, top = if (first) 0.dp else 10.5.dp, bottom = 3.dp),
            )
        }
    }

    fun LazyListScope.row(key: SettingKey, content: @Composable () -> Unit) {
        item(key = key.name, contentType = "row") { content() }
    }

    val camera = settings.cameras.firstOrNull()
    val noSubStream = camera != null && camera.subUrl.isNullOrBlank()

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(KaeBg)
            .padding(start = 72.dp, end = 72.dp, top = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(48.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f).fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineLarge,
                lineHeight = 34.5.sp,
                color = KaeText,
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(4.5.dp),
                ) {
                    section(R.string.settings_section_camera, first = true)
                    row(SettingKey.CAMERA) {
                        Item(SettingKey.CAMERA, value = camera?.name ?: stringResource(R.string.settings_camera_not_set)) {
                            // The camera form arrives in M3-T5; the row does nothing yet.
                        }
                    }
                    row(SettingKey.STREAM_QUALITY) {
                        if (noSubStream) {
                            Item(SettingKey.STREAM_QUALITY, value = stringResource(R.string.settings_quality_no_sub)) {}
                        } else {
                            Item(SettingKey.STREAM_QUALITY, value = qualityLabel(settings.streamQuality)) {
                                onOpenPicker(SettingKey.STREAM_QUALITY)
                            }
                        }
                    }

                    section(R.string.settings_section_window)
                    row(SettingKey.CORNER) {
                        Item(SettingKey.CORNER, value = cornerLabel(settings.corner)) { onOpenPicker(SettingKey.CORNER) }
                    }
                    row(SettingKey.SIZE) {
                        Item(SettingKey.SIZE, value = sizeLabel(settings.size)) { onOpenPicker(SettingKey.SIZE) }
                    }
                    row(SettingKey.HIDE_MODE) {
                        Item(SettingKey.HIDE_MODE, value = hideLabel(settings.hideMode)) { onOpenPicker(SettingKey.HIDE_MODE) }
                    }
                    row(SettingKey.SHOW_NAME) {
                        Item(SettingKey.SHOW_NAME, switchOn = settings.showCameraName) {
                            onUpdate { it.copy(showCameraName = !it.showCameraName) }
                        }
                    }
                    row(SettingKey.SHOW_STATUS) {
                        Item(SettingKey.SHOW_STATUS, switchOn = settings.showConnectionStatus) {
                            onUpdate { it.copy(showConnectionStatus = !it.showConnectionStatus) }
                        }
                    }
                    row(SettingKey.SHOW_METER) {
                        Item(SettingKey.SHOW_METER, switchOn = settings.showSoundMeter) {
                            onUpdate { it.copy(showSoundMeter = !it.showSoundMeter) }
                        }
                    }

                    section(R.string.settings_section_audio)
                    row(SettingKey.AUDIO_MODE) {
                        Item(SettingKey.AUDIO_MODE, value = audioLabel(settings.audioMode)) { onOpenPicker(SettingKey.AUDIO_MODE) }
                    }
                    row(SettingKey.SOUND_DETECTION) {
                        Item(SettingKey.SOUND_DETECTION, switchOn = settings.soundDetection) {
                            onUpdate { it.copy(soundDetection = !it.soundDetection) }
                        }
                    }
                    row(SettingKey.SOUND_SENSITIVITY) {
                        Item(
                            SettingKey.SOUND_SENSITIVITY,
                            value = sensitivityLabel(settings.soundSensitivity),
                            dimValue = !settings.soundDetection,
                        ) { onOpenPicker(SettingKey.SOUND_SENSITIVITY) }
                    }
                    row(SettingKey.MOTION_DETECTION) {
                        Item(SettingKey.MOTION_DETECTION, switchOn = settings.motionDetection) {
                            onUpdate { it.copy(motionDetection = !it.motionDetection) }
                        }
                    }
                    row(SettingKey.MOTION_SENSITIVITY) {
                        Item(
                            SettingKey.MOTION_SENSITIVITY,
                            value = sensitivityLabel(settings.motionSensitivity),
                            dimValue = !settings.motionDetection,
                        ) { onOpenPicker(SettingKey.MOTION_SENSITIVITY) }
                    }

                    section(R.string.settings_section_language)
                    row(SettingKey.LANGUAGE) {
                        Item(SettingKey.LANGUAGE, value = languageLabel(settings.language)) { onOpenPicker(SettingKey.LANGUAGE) }
                    }
                    // Lets the last row scroll above the fade.
                    item(key = "end_space", contentType = "space") { Box(Modifier.height(72.dp)) }
                }
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(72.dp)
                        .background(Brush.verticalGradient(listOf(KaeBg.copy(alpha = 0f), KaeBg)))
                )
            }
        }
        // Same top as the list: the title is 34.5 dp high and the gap is 18 dp.
        SettingsPanel(
            key = focusKey,
            camera = camera,
            modifier = Modifier.padding(top = 52.5.dp),
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SettingsPanel(key: SettingKey, camera: CameraConfig?, modifier: Modifier = Modifier) {
    // Masked URL for display only: the saved user and a dummy password marker. The password is never decrypted here.
    val maskedUrl = remember(camera) {
        camera?.let {
            val parsed = RtspUrl.parse(it.mainUrl)
            (parsed as? RtspUrlResult.Ok)?.url
                ?.copy(user = it.user, password = if (it.encryptedPassword != null) "x" else null)
                ?.masked()
        }
    }
    Column(
        modifier = modifier
            .width(315.dp)
            .background(KaeSurface, RoundedCornerShape(15.dp))
            .border(1.dp, KaeStroke, RoundedCornerShape(15.dp))
            .padding(21.dp),
        verticalArrangement = Arrangement.spacedBy(10.5.dp),
    ) {
        Text(
            settingLabel(key),
            style = MaterialTheme.typography.titleLarge,
            fontSize = 13.5.sp,
            color = KaeText,
        )
        Text(
            settingDescription(key),
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 11.25.sp,
            lineHeight = 17.sp,
            color = KaeTextBody,
        )
        if (key == SettingKey.STREAM_QUALITY) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KaeWarnBg, RoundedCornerShape(9.dp))
                    .padding(horizontal = 10.5.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(7.5.dp),
            ) {
                Box(Modifier.padding(top = 4.dp).size(7.5.dp).background(KaeOffline, CircleShape))
                Text(
                    stringResource(R.string.settings_quality_warning_chip),
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 10.5.sp,
                    lineHeight = 15.sp,
                    color = KaeWarnText,
                )
            }
        }
        Box(Modifier.padding(vertical = 4.5.dp).fillMaxWidth().height(1.dp).background(KaeStroke))
        Text(
            stringResource(R.string.settings_current_camera),
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 9.75.sp,
            color = KaeTextMuted,
        )
        if (camera == null) {
            Text(
                stringResource(R.string.settings_no_camera_yet),
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 11.25.sp,
                color = KaeTextMuted,
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.5.dp),
            ) {
                Image(
                    painterResource(R.drawable.ic_eye),
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    colorFilter = ColorFilter.tint(KaeAccent),
                )
                Text(
                    camera.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = 11.25.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KaeText,
                )
            }
            if (maskedUrl != null) {
                Text(
                    maskedUrl,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(KaeBgDeep, RoundedCornerShape(9.dp))
                        .padding(horizontal = 10.5.dp, vertical = 9.dp),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.75.sp,
                    color = KaeAccentSoft,
                )
            }
        }
    }
}
