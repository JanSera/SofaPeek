package com.example.keepaneyetv.settings.ui

import android.os.SystemClock
import android.util.Log
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.example.keepaneyetv.R
import com.example.keepaneyetv.camera.CameraConfig
import com.example.keepaneyetv.camera.FindResult
import com.example.keepaneyetv.camera.RtspProbe
import com.example.keepaneyetv.camera.StreamFinder
import com.example.keepaneyetv.player.PlayerConstants
import com.example.keepaneyetv.settings.CameraFormMode
import com.example.keepaneyetv.settings.CameraFormState
import com.example.keepaneyetv.settings.CameraTester
import com.example.keepaneyetv.settings.FormError
import com.example.keepaneyetv.settings.FormField
import com.example.keepaneyetv.settings.StreamStatus
import com.example.keepaneyetv.settings.TestResult
import com.example.keepaneyetv.ui.theme.KaeAccent
import com.example.keepaneyetv.ui.theme.KaeBg
import com.example.keepaneyetv.ui.theme.KaeLive
import com.example.keepaneyetv.ui.theme.KaeOffline
import com.example.keepaneyetv.ui.theme.KaeOfflineText
import com.example.keepaneyetv.ui.theme.KaeOnAccent
import com.example.keepaneyetv.ui.theme.KaeSelectedFill
import com.example.keepaneyetv.ui.theme.KaeStrokeStrong
import com.example.keepaneyetv.ui.theme.KaeSurfaceControl
import com.example.keepaneyetv.ui.theme.KaeText
import com.example.keepaneyetv.ui.theme.KaeTextBody
import com.example.keepaneyetv.ui.theme.KaeTextList
import com.example.keepaneyetv.ui.theme.KaeTextMuted
import com.example.keepaneyetv.ui.theme.KaeWarnBg
import com.example.keepaneyetv.ui.theme.KaeWarnText
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ButtonShape = RoundedCornerShape(12.dp)

/** State of the Find stream paths chip. */
private sealed interface Detect {
    data class Searching(val ip: String) : Detect
    data class Done(val result: FindResult) : Detect
}

/**
 * Camera form with Test connection. [encrypt] runs on a background thread and may throw on a
 * KeyStore failure; Save then shows an error and does not call [onSave].
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun CameraFormScreen(
    initial: CameraFormState,
    encrypt: (String) -> String,
    onSave: (CameraConfig) -> Unit,
    onCancel: () -> Unit,
    showStepLabel: Boolean = false,
) {
    // Survives activity recreation, without the password (see CameraFormState.toSaved).
    val stateSaver = remember {
        listSaver<CameraFormState, String?>(save = { it.toSaved() }, restore = { initial.restored(it) })
    }
    var state by rememberSaveable(stateSaver = stateSaver) { mutableStateOf(initial) }
    var result by remember { mutableStateOf(TestResult.Idle) }
    var saveFailed by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val tester = remember { CameraTester(context) }
    val textureView = remember { TextureView(context) }
    val firstField = remember { FocusRequester() }
    val defaultName = stringResource(R.string.camera_form_default_name)
    val userField = remember { FocusRequester() }
    val findCameraButton = remember { FocusRequester() }
    val testButton = remember { FocusRequester() }
    var sheetOpen by remember { mutableStateOf(false) }
    var detect by remember { mutableStateOf<Detect?>(null) }
    var findJob by remember { mutableStateOf<Job?>(null) }
    // Focus target to request one frame after the sheet closes or paths are found.
    var refocus by remember { mutableStateOf<FocusRequester?>(null) }
    val scope = rememberCoroutineScope()
    val finder = remember {
        // Logs only the step and the status code.
        StreamFinder(RtspProbe(log = { Log.i(PlayerConstants.LOG_TAG, it) })::describe, SystemClock::elapsedRealtime)
    }

    fun stopTest() {
        tester.release()
        val running = listOf(result.main, result.sub).any { it is StreamStatus.Testing || it is StreamStatus.Waiting }
        if (running) result = TestResult.Idle
    }

    fun cancelFind() {
        findJob?.cancel()
        findJob = null
        detect = null
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        // Leaving the screen stops the test player, a running path Find and the LAN scan (closing
        // the sheet cancels its scan).
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                stopTest()
                if (detect is Detect.Searching) cancelFind()
                if (sheetOpen) {
                    sheetOpen = false
                    refocus = findCameraButton
                }
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            tester.release()
        }
    }
    LaunchedEffect(Unit) { firstField.requestFocus() }
    LaunchedEffect(refocus) {
        val target = refocus ?: return@LaunchedEffect
        withFrameNanos { }
        target.requestFocus()
        refocus = null
    }

    // Back while paths are being tried cancels the search (the sheet has its own Back).
    BackHandler(enabled = detect is Detect.Searching) { cancelFind() }

    fun findPaths() {
        if (detect is Detect.Searching) return
        val errors = state.findPathErrors()
        if (errors.isNotEmpty()) {
            state = state.copy(errors = state.errors + errors)
            return
        }
        val host = state.host.trim()
        val port = state.port.trim().toInt()
        val user = state.user.trim()
        val password = state.password.ifEmpty { state.keptPassword }
        detect = Detect.Searching(host)
        findJob = scope.launch {
            val r = finder.find(host, port, user, password)
            if (r is FindResult.Found) {
                state = state.update(FormField.MAIN_PATH, r.main).update(FormField.SUB_PATH, r.sub ?: "")
                refocus = testButton
            }
            detect = Detect.Done(r)
            findJob = null
        }
    }

    fun test() {
        val urls = state.connectionUrls()
        if (urls == null) {
            state = state.copy(errors = state.validate())
            return
        }
        tester.start(textureView, urls.first, urls.second) { result = it }
    }

    fun save() {
        if (saving) return
        stopTest()
        val errors = state.validate()
        if (errors.isNotEmpty()) {
            state = state.copy(errors = errors)
            return
        }
        saving = true
        val form = state
        scope.launch {
            // Never log the exception: it is a KeyStore failure, nothing the user can read.
            val config = try {
                withContext(Dispatchers.Default) { form.toCameraConfig(encrypt, defaultName) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (config == null) saveFailed = true else onSave(config)
            // Open again after onSave: the form stays when writing fails, so Save can be pressed again.
            saving = false
        }
    }

    @Composable
    fun field(
        f: FormField,
        @StringRes label: Int,
        modifier: Modifier,
        focus: Modifier = Modifier,
        @StringRes placeholder: Int? = null,
        trailing: (@Composable () -> Unit)? = null,
    ) {
        val isPassword = f == FormField.PASSWORD
        val error = state.errors[f]?.let { stringResource(errorText(it)) }
            ?: if (isPassword && state.reEnterPassword && state.password.isEmpty()) stringResource(R.string.camera_form_reenter_password) else null
        val hint = if (isPassword && state.hasKeptPassword && state.password.isEmpty()) stringResource(R.string.camera_form_password_kept) else null
        val value = state.value(f)
        FormTextField(
            label = stringResource(label),
            value = value,
            // A password is never shown, also not in a URL field whose user info could not be split.
            shown = when (f) {
                FormField.PASSWORD -> "•".repeat(value.length)
                FormField.MAIN_URL, FormField.SUB_URL -> CameraFormState.maskUserInfo(value)
                else -> value
            },
            onValueChange = {
                state = state.update(f, it)
                saveFailed = false
                if (f == FormField.HOST || f == FormField.PORT || f == FormField.USER || f == FormField.PASSWORD) cancelFind()
            },
            modifier = modifier,
            fieldModifier = focus,
            error = error,
            hint = hint,
            placeholder = placeholder?.let { stringResource(it) },
            isPassword = isPassword,
            keyboardType = when (f) {
                FormField.PORT -> KeyboardType.Number
                FormField.PASSWORD -> KeyboardType.Password
                FormField.HOST, FormField.MAIN_URL, FormField.SUB_URL -> KeyboardType.Uri
                else -> KeyboardType.Text
            },
            onEditEnd = { if (f == FormField.MAIN_URL || f == FormField.SUB_URL) state = state.splitUserInfo(f) },
            trailing = trailing,
            showEnd = f == FormField.MAIN_PATH || f == FormField.SUB_PATH,
        )
    }

    Box(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(KaeBg)
                .padding(horizontal = 72.dp, vertical = 42.dp),
            horizontalArrangement = Arrangement.spacedBy(48.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(13.5.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    // Onboarding only.
                    if (showStepLabel) {
                        Text(
                            stringResource(R.string.camera_form_step_label),
                            color = KaeAccent, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.camera_form_title),
                            style = MaterialTheme.typography.headlineLarge,
                            lineHeight = 34.5.sp,
                            color = KaeText,
                        )
                        Spacer(Modifier.weight(1f))
                        // Hidden when details mode would lose the sub address.
                        if (state.mode == CameraFormMode.DETAILS || state.canSwitchToDetails) {
                            LinkButton(
                                stringResource(if (state.mode == CameraFormMode.DETAILS) R.string.camera_form_to_url else R.string.camera_form_to_details),
                                onClick = {
                                    cancelFind()
                                    state = state.switchMode()
                                },
                            )
                        }
                    }
                    val intro = if (state.mode == CameraFormMode.DETAILS) {
                        buildAnnotatedString { append(stringResource(R.string.camera_form_details_intro)) }
                    } else {
                        buildAnnotatedString {
                            withStyle(SpanStyle(color = KaeAccent, fontWeight = FontWeight.SemiBold)) {
                                append(stringResource(R.string.camera_form_url_advanced))
                            }
                            append(stringResource(R.string.camera_form_url_intro))
                        }
                    }
                    Text(intro, style = MaterialTheme.typography.bodyMedium, fontSize = 12.sp, lineHeight = 18.sp, color = KaeTextBody)
                }

                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.5.dp),
                ) {
                    val half = Modifier.weight(1f)
                    if (state.mode == CameraFormMode.DETAILS) {
                        FieldRow {
                            field(FormField.HOST, R.string.camera_form_host, half, Modifier.focusRequester(firstField)) {
                                FindButton(Modifier.focusRequester(findCameraButton)) { sheetOpen = true }
                            }
                            field(FormField.PORT, R.string.camera_form_port, half)
                        }
                        FieldRow {
                            field(FormField.USER, R.string.camera_form_user, half, Modifier.focusRequester(userField))
                            field(FormField.PASSWORD, R.string.camera_form_password, half)
                        }
                        FieldRow {
                            field(FormField.MAIN_PATH, R.string.camera_form_main_path, half, placeholder = R.string.camera_form_main_path_hint) {
                                FindButton(onClick = ::findPaths)
                            }
                            field(FormField.SUB_PATH, R.string.camera_form_sub_path, half)
                        }
                        detect?.let { DetectChip(it) }
                    } else {
                        field(FormField.MAIN_URL, R.string.camera_form_main_url, Modifier.fillMaxWidth(), Modifier.focusRequester(firstField))
                        field(FormField.SUB_URL, R.string.camera_form_sub_url, Modifier.fillMaxWidth())
                        FieldRow {
                            field(FormField.USER, R.string.camera_form_user, half, Modifier.focusRequester(userField))
                            field(FormField.PASSWORD, R.string.camera_form_password, half)
                        }
                    }
                    FieldRow {
                        field(FormField.NAME, R.string.camera_form_name, half)
                        Spacer(half)
                    }
                }

                if (saveFailed) {
                    Text(
                        stringResource(R.string.camera_form_save_failed),
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 9.75.sp,
                        color = KaeOfflineText,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    FormButton(stringResource(R.string.camera_form_test), primary = false, Modifier.focusRequester(testButton), onClick = ::test)
                    FormButton(stringResource(R.string.camera_form_save), primary = true, onClick = ::save)
                    FormButton(stringResource(R.string.camera_form_cancel), primary = false, onClick = onCancel)
                }
            }

            TestPanel(
                result = result,
                textureView = textureView,
                maskedUrl = state.connectionUrls()?.first?.masked(),
                modifier = Modifier.padding(top = 48.dp),
            )
        }
        if (sheetOpen) {
            FindCamerasSheet(
                onPick = { host ->
                    state = state.update(FormField.HOST, host.ip).update(FormField.PORT, host.port.toString())
                    cancelFind()
                    sheetOpen = false
                    refocus = userField
                },
                onClose = {
                    sheetOpen = false
                    refocus = findCameraButton
                },
            )
        }
    }
}

/** Find button next to a field (search icon + "Find", secondary style, as tall as the input). */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun FindButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val focusWidth = dimensionResource(R.dimen.kae_focus_border)
    Row(
        modifier = modifier
            .height(39.dp)
            .onSelectKey(onClick)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .background(KaeSurfaceControl, FieldShape)
            .border(if (focused) focusWidth else 1.dp, if (focused) KaeAccent else KaeStrokeStrong, FieldShape)
            .padding(horizontal = 10.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Image(
            painterResource(R.drawable.ic_search),
            contentDescription = null,
            modifier = Modifier.size(12.dp),
            colorFilter = ColorFilter.tint(KaeTextBody),
        )
        Text(stringResource(R.string.camera_find), style = MaterialTheme.typography.bodyMedium, fontSize = 11.25.sp, color = KaeText)
    }
}

/** Result chip of Find stream paths, under the path fields. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun DetectChip(detect: Detect) {
    val unknown = stringResource(R.string.camera_find_codec_unknown)
    fun codec(c: String?) = c?.let(StreamFinder::displayCodec) ?: unknown
    val warn = Triple(KaeWarnBg, KaeOffline, KaeWarnText)
    val (text, colors) = when (detect) {
        is Detect.Searching -> stringResource(R.string.camera_find_paths_searching, detect.ip) to
            Triple(KaeSurfaceControl, KaeTextMuted, KaeTextBody)
        is Detect.Done -> when (val r = detect.result) {
            is FindResult.Found -> {
                val t = if (r.sub == null) {
                    stringResource(R.string.camera_find_paths_found_main, r.main, codec(r.mainCodec))
                } else {
                    stringResource(R.string.camera_find_paths_found, r.main, codec(r.mainCodec), r.sub, codec(r.subCodec))
                }
                t to Triple(KaeSelectedFill, KaeLive, KaeTextList)
            }
            FindResult.NotFound -> stringResource(R.string.camera_find_paths_none) to warn
            FindResult.WrongCredentials -> stringResource(R.string.camera_find_paths_refused) to warn
            FindResult.Unreachable -> stringResource(R.string.camera_form_error_unreachable) to warn
        }
    }
    Row(
        Modifier.fillMaxWidth().background(colors.first, SmallShape).padding(horizontal = 10.5.dp, vertical = 7.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.5.dp),
    ) {
        Box(Modifier.size(7.5.dp).background(colors.second, CircleShape))
        Text(text, style = MaterialTheme.typography.bodyMedium, fontSize = 10.5.sp, lineHeight = 14.7.sp, color = colors.third)
    }
}

@Composable
private fun FieldRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun LinkButton(text: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val focusWidth = dimensionResource(R.dimen.kae_focus_border)
    Box(
        modifier = Modifier
            .height(33.dp)
            .onSelectKey(onClick)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .border(focusWidth, if (focused) KaeAccent else Color.Transparent, SmallShape)
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, fontSize = 11.25.sp, color = KaeAccent)
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun FormButton(text: String, primary: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val focusWidth = dimensionResource(R.dimen.kae_focus_border)
    val border = when {
        focused -> Modifier.border(focusWidth, if (primary) KaeText else KaeAccent, ButtonShape)
        primary -> Modifier
        else -> Modifier.border(1.dp, KaeStrokeStrong, ButtonShape)
    }
    Box(
        modifier = modifier
            .height(42.dp)
            .onSelectKey(onClick)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .background(if (primary) KaeAccent else KaeSurfaceControl, ButtonShape)
            .then(border)
            .padding(horizontal = 21.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 12.75.sp,
            fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Normal,
            color = if (primary) KaeOnAccent else KaeText,
        )
    }
}

@StringRes
private fun errorText(e: FormError): Int = when (e) {
    FormError.NotRtsp -> R.string.camera_form_error_not_rtsp
    FormError.MissingHost -> R.string.camera_form_error_missing_host
    FormError.BadPort -> R.string.camera_form_error_bad_port
    FormError.Malformed -> R.string.camera_form_error_malformed
    FormError.PasswordRequired -> R.string.camera_form_reenter_password
    FormError.Required -> R.string.camera_find_required
}
