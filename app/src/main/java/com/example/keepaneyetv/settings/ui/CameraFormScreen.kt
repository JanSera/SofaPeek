package com.example.keepaneyetv.settings.ui

import android.view.TextureView
import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.example.keepaneyetv.R
import com.example.keepaneyetv.camera.CameraConfig
import com.example.keepaneyetv.player.CameraError
import com.example.keepaneyetv.settings.CameraFormMode
import com.example.keepaneyetv.settings.CameraFormState
import com.example.keepaneyetv.settings.CameraTester
import com.example.keepaneyetv.settings.FormError
import com.example.keepaneyetv.settings.FormField
import com.example.keepaneyetv.settings.StreamStatus
import com.example.keepaneyetv.settings.TestResult
import com.example.keepaneyetv.ui.theme.KaeAccent
import com.example.keepaneyetv.ui.theme.KaeAccentSoft
import com.example.keepaneyetv.ui.theme.KaeBg
import com.example.keepaneyetv.ui.theme.KaeBgDeep
import com.example.keepaneyetv.ui.theme.KaeLive
import com.example.keepaneyetv.ui.theme.KaeOffline
import com.example.keepaneyetv.ui.theme.KaeOfflineText
import com.example.keepaneyetv.ui.theme.KaeOnAccent
import com.example.keepaneyetv.ui.theme.KaeOptionBorder
import com.example.keepaneyetv.ui.theme.KaeOverlayPill
import com.example.keepaneyetv.ui.theme.KaeStroke
import com.example.keepaneyetv.ui.theme.KaeStrokeStrong
import com.example.keepaneyetv.ui.theme.KaeSurface
import com.example.keepaneyetv.ui.theme.KaeSurfaceControl
import com.example.keepaneyetv.ui.theme.KaeText
import com.example.keepaneyetv.ui.theme.KaeTextBody
import com.example.keepaneyetv.ui.theme.KaeTextFaint
import com.example.keepaneyetv.ui.theme.KaeTextList
import com.example.keepaneyetv.ui.theme.KaeTextMuted
import com.example.keepaneyetv.ui.theme.KaeVideoOffline
import com.example.keepaneyetv.ui.theme.KaeVideoPlaceholder
import com.example.keepaneyetv.ui.theme.KaeVuInactive

private val FieldShape = RoundedCornerShape(10.5.dp)
private val ButtonShape = RoundedCornerShape(12.dp)
private val SmallShape = RoundedCornerShape(9.dp)

/**
 * Camera form with Test connection (UI_SPEC 4.9, boards 10-14). [encrypt] may throw on a KeyStore
 * failure; Save then shows an error and does not call [onSave].
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun CameraFormScreen(
    initial: CameraFormState,
    encrypt: (String) -> String,
    onSave: (CameraConfig) -> Unit,
    onCancel: () -> Unit,
) {
    var state by remember { mutableStateOf(initial) }
    var result by remember { mutableStateOf(TestResult.Idle) }
    var saveFailed by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val tester = remember { CameraTester(context) }
    val textureView = remember { TextureView(context) }
    val firstField = remember { FocusRequester() }
    val defaultName = stringResource(R.string.camera_form_default_name)

    fun stopTest() {
        tester.release()
        val running = listOf(result.main, result.sub).any { it is StreamStatus.Testing || it is StreamStatus.Waiting }
        if (running) result = TestResult.Idle
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) stopTest() }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            tester.release()
        }
    }
    LaunchedEffect(Unit) { firstField.requestFocus() }

    fun test() {
        val urls = state.connectionUrls()
        if (urls == null) {
            state = state.copy(errors = state.validate())
            return
        }
        tester.start(textureView, urls.first, urls.second) { result = it }
    }

    fun save() {
        stopTest()
        val errors = state.validate()
        if (errors.isNotEmpty()) {
            state = state.copy(errors = errors)
            return
        }
        // Never log the exception: it is a KeyStore failure, nothing the user can read.
        val config = try {
            state.toCameraConfig(encrypt, defaultName)
        } catch (e: Exception) {
            null
        }
        if (config == null) {
            saveFailed = true
            return
        }
        onSave(config)
    }

    @Composable
    fun field(f: FormField, @StringRes label: Int, modifier: Modifier, focus: Modifier = Modifier, @StringRes placeholder: Int? = null) {
        val isPassword = f == FormField.PASSWORD
        val error = state.errors[f]?.let { stringResource(errorText(it)) }
            ?: if (isPassword && state.reEnterPassword && state.password.isEmpty()) stringResource(R.string.camera_form_reenter_password) else null
        val hint = if (isPassword && state.hasKeptPassword && state.password.isEmpty()) stringResource(R.string.camera_form_password_kept) else null
        FormTextField(
            label = stringResource(label),
            value = state.value(f),
            onValueChange = {
                state = state.update(f, it)
                saveFailed = false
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
            onFocusLost = { if (f == FormField.MAIN_URL || f == FormField.SUB_URL) state = state.splitUserInfo(f) },
        )
    }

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
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.camera_form_title),
                        style = MaterialTheme.typography.headlineLarge,
                        lineHeight = 34.5.sp,
                        color = KaeText,
                    )
                    Spacer(Modifier.weight(1f))
                    LinkButton(
                        stringResource(if (state.mode == CameraFormMode.DETAILS) R.string.camera_form_to_url else R.string.camera_form_to_details),
                        onClick = { state = state.switchMode() },
                    )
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
                        field(FormField.HOST, R.string.camera_form_host, half, Modifier.focusRequester(firstField))
                        field(FormField.PORT, R.string.camera_form_port, half)
                    }
                    FieldRow {
                        field(FormField.USER, R.string.camera_form_user, half)
                        field(FormField.PASSWORD, R.string.camera_form_password, half)
                    }
                    FieldRow {
                        field(FormField.MAIN_PATH, R.string.camera_form_main_path, half, placeholder = R.string.camera_form_main_path_hint)
                        field(FormField.SUB_PATH, R.string.camera_form_sub_path, half)
                    }
                } else {
                    field(FormField.MAIN_URL, R.string.camera_form_main_url, Modifier.fillMaxWidth(), Modifier.focusRequester(firstField))
                    field(FormField.SUB_URL, R.string.camera_form_sub_url, Modifier.fillMaxWidth())
                    FieldRow {
                        field(FormField.USER, R.string.camera_form_user, half)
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
                FormButton(stringResource(R.string.camera_form_test), primary = false, onClick = ::test)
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
}

@Composable
private fun FieldRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

/** Label, single-line input, and an error or hint line under it. No onSelectKey here: the IME needs Enter. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun FormTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier,
    fieldModifier: Modifier,
    error: String?,
    hint: String?,
    placeholder: String?,
    isPassword: Boolean,
    keyboardType: KeyboardType,
    onFocusLost: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val focusWidth = dimensionResource(R.dimen.kae_focus_border)
    val textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.75.sp, color = KaeText)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.5.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontSize = 10.5.sp, color = KaeTextMuted)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = fieldModifier
                .fillMaxWidth()
                .onFocusChanged {
                    if (focused && !it.isFocused) onFocusLost()
                    focused = it.isFocused
                },
            singleLine = true,
            textStyle = textStyle,
            cursorBrush = SolidColor(KaeAccent),
            visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(
                autoCorrectEnabled = false,
                keyboardType = keyboardType,
                imeAction = ImeAction.Next,
            ),
            decorationBox = { inner ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(39.dp)
                        .background(KaeSurfaceControl, FieldShape)
                        .border(if (focused) focusWidth else 1.dp, if (focused) KaeAccent else KaeOptionBorder, FieldShape)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty() && placeholder != null) {
                        Text(placeholder, style = textStyle, color = KaeTextFaint)
                    }
                    inner()
                }
            },
        )
        if (error != null) {
            Text(error, style = MaterialTheme.typography.bodyMedium, fontSize = 9.75.sp, color = KaeOfflineText)
        } else if (hint != null) {
            Text(hint, style = MaterialTheme.typography.bodyMedium, fontSize = 9.75.sp, color = KaeTextMuted)
        }
    }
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
private fun FormButton(text: String, primary: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val focusWidth = dimensionResource(R.dimen.kae_focus_border)
    val border = when {
        focused -> Modifier.border(focusWidth, if (primary) KaeText else KaeAccent, ButtonShape)
        primary -> Modifier
        else -> Modifier.border(1.dp, KaeStrokeStrong, ButtonShape)
    }
    Box(
        modifier = Modifier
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

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TestPanel(result: TestResult, textureView: TextureView, maskedUrl: String?, modifier: Modifier) {
    val panelShape = RoundedCornerShape(15.dp)
    Column(
        modifier = modifier
            .width(315.dp)
            .background(KaeSurface, panelShape)
            .border(1.dp, KaeStroke, panelShape)
            .padding(21.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.camera_form_test_title),
            style = MaterialTheme.typography.titleLarge,
            fontSize = 13.5.sp,
            color = KaeText,
        )
        Preview(result, textureView)
        Column(verticalArrangement = Arrangement.spacedBy(7.5.dp)) {
            ResultRow(stringResource(R.string.camera_form_main_stream), result.main)
            ResultRow(stringResource(R.string.camera_form_sub_stream), result.sub)
        }
        if (maskedUrl != null) {
            Text(
                maskedUrl,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KaeBgDeep, SmallShape)
                    .padding(horizontal = 10.5.dp, vertical = 9.dp),
                fontFamily = FontFamily.Monospace,
                fontSize = 9.75.sp,
                color = KaeAccentSoft,
            )
        }
    }
}

/** Preview box. The TextureView is always there (the tester draws into it); the states cover it. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun Preview(result: TestResult, textureView: TextureView) {
    val main = result.main
    val testing = main is StreamStatus.Testing || result.sub is StreamStatus.Testing
    Box(
        Modifier
            .fillMaxWidth()
            .height(154.dp)
            .clip(SmallShape)
            .background(KaeVideoPlaceholder),
    ) {
        AndroidView(factory = { textureView }, modifier = Modifier.fillMaxSize())
        when {
            testing -> Column(
                Modifier.fillMaxSize().background(KaeVideoPlaceholder),
                verticalArrangement = Arrangement.spacedBy(7.5.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PreviewIcon(R.drawable.ic_clock)
                Text(stringResource(R.string.camera_form_connecting), style = MaterialTheme.typography.labelLarge, fontSize = 11.25.sp, color = KaeText)
                Text(stringResource(R.string.camera_form_connecting_hint), style = MaterialTheme.typography.bodyMedium, fontSize = 9.75.sp, color = KaeTextMuted)
            }
            main is StreamStatus.Failed -> Column(
                Modifier.fillMaxSize().background(KaeVideoOffline).padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(7.5.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PreviewIcon(if (main.error == CameraError.WrongCredentials) R.drawable.ic_lock else R.drawable.ic_wifi_off)
                Text(
                    stringResource(errorTitle(main.error)),
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = 11.25.sp,
                    color = KaeText,
                    textAlign = TextAlign.Center,
                )
                Text(
                    stringResource(errorHint(main.error)),
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 9.75.sp,
                    lineHeight = 14.sp,
                    color = KaeTextMuted,
                    textAlign = TextAlign.Center,
                )
            }
            main is StreamStatus.Works -> Row(
                modifier = Modifier
                    .padding(9.dp)
                    .background(KaeOverlayPill, CircleShape)
                    .padding(horizontal = 9.dp, vertical = 4.5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.size(6.dp).background(KaeLive, CircleShape))
                Text(stringResource(R.string.camera_form_live), style = MaterialTheme.typography.bodyMedium, fontSize = 9.sp, color = KaeText)
            }
            else -> Box(Modifier.fillMaxSize().background(KaeVideoPlaceholder), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.camera_form_idle), style = MaterialTheme.typography.bodyMedium, fontSize = 11.25.sp, color = KaeTextMuted)
            }
        }
    }
}

@Composable
private fun PreviewIcon(@DrawableRes icon: Int) {
    Image(
        painterResource(icon),
        contentDescription = null,
        modifier = Modifier.size(24.dp),
        colorFilter = ColorFilter.tint(KaeTextMuted),
    )
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ResultRow(label: String, status: StreamStatus) {
    val text = when (status) {
        StreamStatus.NotTested -> stringResource(R.string.camera_form_not_tested)
        StreamStatus.Waiting -> stringResource(R.string.camera_form_waiting)
        StreamStatus.Testing -> stringResource(R.string.camera_form_testing)
        is StreamStatus.Works -> stringResource(R.string.camera_form_works, status.width, status.height, status.codec)
        is StreamStatus.Failed -> stringResource(errorTitle(status.error))
    }
    val (color, dot) = when (status) {
        StreamStatus.NotTested, StreamStatus.Waiting -> KaeTextFaint to KaeVuInactive
        StreamStatus.Testing -> KaeTextBody to KaeTextMuted
        is StreamStatus.Works -> KaeTextBody to KaeLive
        is StreamStatus.Failed -> KaeOfflineText to KaeOffline
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.5.dp)) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontSize = 11.25.sp, color = KaeTextList)
        Box(Modifier.size(7.5.dp).background(dot, CircleShape))
        Text(text, style = MaterialTheme.typography.bodyMedium, fontSize = 10.5.sp, color = color)
    }
}

@StringRes
private fun errorText(e: FormError): Int = when (e) {
    FormError.NotRtsp -> R.string.camera_form_error_not_rtsp
    FormError.MissingHost -> R.string.camera_form_error_missing_host
    FormError.BadPort -> R.string.camera_form_error_bad_port
    FormError.Malformed -> R.string.camera_form_error_malformed
    FormError.PasswordRequired -> R.string.camera_form_reenter_password
}

@StringRes
private fun errorTitle(e: CameraError): Int = when (e) {
    CameraError.WrongCredentials -> R.string.camera_form_error_wrong_credentials
    CameraError.Unreachable -> R.string.camera_form_error_unreachable
    CameraError.NotFound -> R.string.camera_form_error_not_found
    CameraError.UnsupportedFormat -> R.string.camera_form_error_unsupported
    CameraError.Unknown -> R.string.camera_form_error_unknown
}

@StringRes
private fun errorHint(e: CameraError): Int = when (e) {
    CameraError.WrongCredentials -> R.string.camera_form_error_wrong_credentials_hint
    CameraError.Unreachable -> R.string.camera_form_error_unreachable_hint
    CameraError.NotFound -> R.string.camera_form_error_not_found_hint
    CameraError.UnsupportedFormat -> R.string.camera_form_error_unsupported_hint
    CameraError.Unknown -> R.string.camera_form_error_unknown_hint
}
