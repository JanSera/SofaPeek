package com.example.keepaneyetv.settings.ui

import android.view.TextureView
import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.example.keepaneyetv.R
import com.example.keepaneyetv.player.CameraError
import com.example.keepaneyetv.settings.CameraTester
import com.example.keepaneyetv.settings.StreamStatus
import com.example.keepaneyetv.settings.TestResult
import com.example.keepaneyetv.ui.theme.KaeAccentSoft
import com.example.keepaneyetv.ui.theme.KaeBgDeep
import com.example.keepaneyetv.ui.theme.KaeLive
import com.example.keepaneyetv.ui.theme.KaeOffline
import com.example.keepaneyetv.ui.theme.KaeOfflineText
import com.example.keepaneyetv.ui.theme.KaeOverlayPill
import com.example.keepaneyetv.ui.theme.KaeStroke
import com.example.keepaneyetv.ui.theme.KaeSurface
import com.example.keepaneyetv.ui.theme.KaeText
import com.example.keepaneyetv.ui.theme.KaeTextBody
import com.example.keepaneyetv.ui.theme.KaeTextFaint
import com.example.keepaneyetv.ui.theme.KaeTextList
import com.example.keepaneyetv.ui.theme.KaeTextMuted
import com.example.keepaneyetv.ui.theme.KaeVideoOffline
import com.example.keepaneyetv.ui.theme.KaeVideoPlaceholder
import com.example.keepaneyetv.ui.theme.KaeVuInactive

internal val SmallShape = RoundedCornerShape(9.dp)

/** Test connection panel: preview, one result row per stream and the masked main URL. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun TestPanel(result: TestResult, textureView: TextureView, maskedUrl: String?, modifier: Modifier) {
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
    val testing = (main as? StreamStatus.Testing) ?: (result.sub as? StreamStatus.Testing)
    Box(
        Modifier
            .fillMaxWidth()
            .height(154.dp)
            .clip(SmallShape)
            .background(KaeVideoPlaceholder),
    ) {
        AndroidView(factory = { textureView }, modifier = Modifier.fillMaxSize())
        when {
            testing != null -> {
                val (title, hint) = WAIT_TEXTS[testing.step.coerceIn(0, WAIT_TEXTS.lastIndex)]
                PreviewMessage(R.drawable.ic_clock, title, hint, KaeVideoPlaceholder)
            }
            main is StreamStatus.Failed -> PreviewMessage(
                if (main.error == CameraError.WrongCredentials || main.error == CameraError.Refused) R.drawable.ic_lock else R.drawable.ic_wifi_off,
                errorTitle(main.error),
                errorHint(main.error),
                KaeVideoOffline,
            )
            main is StreamStatus.NoPicture -> PreviewMessage(
                R.drawable.ic_clock,
                R.string.camera_form_no_picture,
                R.string.camera_form_no_picture_hint,
                KaeVideoOffline,
            )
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

/** Preview title and line while waiting, one pair per CameraTester.MESSAGE_STEP_MS. */
private val WAIT_TEXTS = listOf(
    R.string.camera_form_connecting to R.string.camera_form_connecting_hint,
    R.string.camera_form_wait_1 to R.string.camera_form_wait_1_hint,
    R.string.camera_form_wait_2 to R.string.camera_form_wait_2_hint,
    R.string.camera_form_wait_3 to R.string.camera_form_wait_3_hint,
    R.string.camera_form_wait_4 to R.string.camera_form_wait_4_hint,
    R.string.camera_form_wait_5 to R.string.camera_form_wait_5_hint,
)

/** Icon, title and hint centered in the preview box (testing and error states). */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PreviewMessage(@DrawableRes icon: Int, @StringRes title: Int, @StringRes hint: Int, background: Color) {
    Column(
        Modifier.fillMaxSize().background(background).padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(7.5.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PreviewIcon(icon)
        Text(
            stringResource(title),
            style = MaterialTheme.typography.labelLarge,
            fontSize = 11.25.sp,
            color = KaeText,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(hint),
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 9.75.sp,
            lineHeight = 14.sp,
            color = KaeTextMuted,
            textAlign = TextAlign.Center,
        )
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
        is StreamStatus.Testing -> stringResource(R.string.camera_form_testing)
        is StreamStatus.Works -> stringResource(R.string.camera_form_works, status.width, status.height, status.codec)
        is StreamStatus.Failed -> stringResource(errorTitle(status.error))
        StreamStatus.NoPicture -> stringResource(R.string.camera_form_no_picture_row)
    }
    val (color, dot) = when (status) {
        StreamStatus.NotTested, StreamStatus.Waiting -> KaeTextFaint to KaeVuInactive
        is StreamStatus.Testing -> KaeTextBody to KaeTextMuted
        is StreamStatus.Works -> KaeTextBody to KaeLive
        is StreamStatus.Failed, StreamStatus.NoPicture -> KaeOfflineText to KaeOffline
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.5.dp)) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontSize = 11.25.sp, color = KaeTextList)
        Box(Modifier.size(7.5.dp).background(dot, CircleShape))
        Text(text, style = MaterialTheme.typography.bodyMedium, fontSize = 10.5.sp, color = color)
    }
}

@StringRes
private fun errorTitle(e: CameraError): Int = when (e) {
    CameraError.WrongCredentials -> R.string.camera_form_error_wrong_credentials
    CameraError.Unreachable -> R.string.camera_form_error_unreachable
    CameraError.NotFound -> R.string.camera_form_error_not_found
    CameraError.UnsupportedFormat -> R.string.camera_form_error_unsupported
    CameraError.Refused -> R.string.camera_form_error_refused
    CameraError.Unknown -> R.string.camera_form_error_unknown
}

@StringRes
private fun errorHint(e: CameraError): Int = when (e) {
    CameraError.WrongCredentials -> R.string.camera_form_error_wrong_credentials_hint
    CameraError.Unreachable -> R.string.camera_form_error_unreachable_hint
    CameraError.NotFound -> R.string.camera_form_error_not_found_hint
    CameraError.UnsupportedFormat -> R.string.camera_form_error_unsupported_hint
    CameraError.Refused -> R.string.camera_form_error_refused_hint
    CameraError.Unknown -> R.string.camera_form_error_unknown_hint
}
