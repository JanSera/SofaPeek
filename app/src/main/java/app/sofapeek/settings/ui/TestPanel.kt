package app.sofapeek.settings.ui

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
import androidx.compose.ui.graphics.graphicsLayer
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
import app.sofapeek.R
import app.sofapeek.player.CameraError
import app.sofapeek.settings.CameraTester
import app.sofapeek.settings.StreamStatus
import app.sofapeek.settings.TestResult
import app.sofapeek.ui.theme.PeekAccentSoft
import app.sofapeek.ui.theme.PeekBgDeep
import app.sofapeek.ui.theme.PeekLive
import app.sofapeek.ui.theme.PeekOffline
import app.sofapeek.ui.theme.PeekOfflineText
import app.sofapeek.ui.theme.PeekOverlayPill
import app.sofapeek.ui.theme.PeekStroke
import app.sofapeek.ui.theme.PeekSurface
import app.sofapeek.ui.theme.PeekText
import app.sofapeek.ui.theme.PeekTextBody
import app.sofapeek.ui.theme.PeekTextFaint
import app.sofapeek.ui.theme.PeekTextList
import app.sofapeek.ui.theme.PeekTextMuted
import app.sofapeek.ui.theme.PeekVideoOffline
import app.sofapeek.ui.theme.PeekVideoPlaceholder
import app.sofapeek.ui.theme.PeekVuInactive

internal val SmallShape = RoundedCornerShape(9.dp)

/** Test connection panel: preview, one result row per stream and the masked main URL. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun TestPanel(result: TestResult, textureView: TextureView, maskedUrl: String?, modifier: Modifier) {
    val panelShape = RoundedCornerShape(15.dp)
    Column(
        modifier = modifier
            .width(315.dp)
            .background(PeekSurface, panelShape)
            .border(1.dp, PeekStroke, panelShape)
            .padding(21.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.camera_form_test_title),
            style = MaterialTheme.typography.titleLarge,
            fontSize = 13.5.sp,
            color = PeekText,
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
                    .background(PeekBgDeep, SmallShape)
                    .padding(horizontal = 10.5.dp, vertical = 9.dp),
                fontFamily = FontFamily.Monospace,
                fontSize = 9.75.sp,
                color = PeekAccentSoft,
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
            .background(PeekVideoPlaceholder),
    ) {
        // Scaled, not resized: the player is gone after a test, and its last frame would not follow a new view size.
        val stretch = previewStretch(result)
        AndroidView(
            factory = { textureView },
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = 1f / maxOf(stretch, 1f)
                scaleY = minOf(stretch, 1f)
            },
        )
        when {
            testing != null -> {
                val (title, hint) = WAIT_TEXTS[testing.step.coerceIn(0, WAIT_TEXTS.lastIndex)]
                PreviewMessage(R.drawable.ic_clock, title, hint, PeekVideoPlaceholder)
            }
            main is StreamStatus.Failed -> PreviewMessage(
                if (main.error == CameraError.WrongCredentials || main.error == CameraError.Refused) R.drawable.ic_lock else R.drawable.ic_wifi_off,
                errorTitle(main.error),
                errorHint(main.error),
                PeekVideoOffline,
            )
            main is StreamStatus.NoPicture -> PreviewMessage(
                R.drawable.ic_clock,
                R.string.camera_form_no_picture,
                R.string.camera_form_no_picture_hint,
                PeekVideoOffline,
            )
            main is StreamStatus.Works -> Row(
                modifier = Modifier
                    .padding(9.dp)
                    .background(PeekOverlayPill, CircleShape)
                    .padding(horizontal = 9.dp, vertical = 4.5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.size(6.dp).background(PeekLive, CircleShape))
                Text(stringResource(R.string.camera_form_live), style = MaterialTheme.typography.bodyMedium, fontSize = 9.sp, color = PeekText)
            }
            else -> Box(Modifier.fillMaxSize().background(PeekVideoPlaceholder), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.camera_form_idle), style = MaterialTheme.typography.bodyMedium, fontSize = 11.25.sp, color = PeekTextMuted)
            }
        }
    }
}

/**
 * How much the 16:9 preview box stretches the picture of the stream tested last: above 1 it is too wide, below 1
 * too tall. 1 for an unknown size.
 */
private fun previewStretch(result: TestResult): Float {
    val shown = result.sub as? StreamStatus.Works ?: result.main as? StreamStatus.Works ?: return 1f
    if (shown.width <= 0 || shown.height <= 0) return 1f
    return 16f / 9f * shown.height / shown.width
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
            color = PeekText,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(hint),
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 9.75.sp,
            lineHeight = 14.sp,
            color = PeekTextMuted,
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
        colorFilter = ColorFilter.tint(PeekTextMuted),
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
        StreamStatus.NotTested, StreamStatus.Waiting -> PeekTextFaint to PeekVuInactive
        is StreamStatus.Testing -> PeekTextBody to PeekTextMuted
        is StreamStatus.Works -> PeekTextBody to PeekLive
        is StreamStatus.Failed, StreamStatus.NoPicture -> PeekOfflineText to PeekOffline
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.5.dp)) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontSize = 11.25.sp, color = PeekTextList)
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
