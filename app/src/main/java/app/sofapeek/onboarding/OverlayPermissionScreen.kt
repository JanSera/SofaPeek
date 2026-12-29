package app.sofapeek.onboarding

import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import app.sofapeek.R
import app.sofapeek.ui.theme.PeekAccent
import app.sofapeek.ui.theme.PeekAccentSoft
import app.sofapeek.ui.theme.PeekBg
import app.sofapeek.ui.theme.PeekBgDeep
import app.sofapeek.ui.theme.PeekFocusBorderLight
import app.sofapeek.ui.theme.PeekOffline
import app.sofapeek.ui.theme.PeekOnAccent
import app.sofapeek.ui.theme.PeekPanelBorder
import app.sofapeek.ui.theme.PeekSecondaryBorder
import app.sofapeek.ui.theme.PeekSurface
import app.sofapeek.ui.theme.PeekSurfaceControl
import app.sofapeek.ui.theme.PeekText
import app.sofapeek.ui.theme.PeekTextBody
import app.sofapeek.ui.theme.PeekTextList
import app.sofapeek.ui.theme.PeekWarnBg
import app.sofapeek.ui.theme.PeekWarnText
import java.net.Inet4Address

private fun tvIpAddress(context: Context): String? {
    val cm = context.getSystemService(ConnectivityManager::class.java) ?: return null
    val network = cm.activeNetwork ?: return null
    return cm.getLinkProperties(network)?.linkAddresses
        ?.map { it.address }
        ?.firstOrNull { it is Inet4Address }
        ?.hostAddress
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OverlayPermissionScreen(
    settingsFailures: Int,
    onOpenSettings: () -> Unit,
    onCheckAgain: () -> Unit,
) {
    val context = LocalContext.current
    val detectedIp = remember { tvIpAddress(context) }
    val ip = detectedIp ?: stringResource(R.string.permission_tv_ip_placeholder)
    val commands = stringResource(R.string.permission_adb_commands, ip, context.packageName)

    val openFocus = remember { FocusRequester() }
    val panelFocus = remember { FocusRequester() }
    var panelFocused by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { openFocus.requestFocus() }
    LaunchedEffect(settingsFailures) {
        if (settingsFailures > 0) panelFocus.requestFocus()
    }

    Row(
        modifier = Modifier.fillMaxSize().background(PeekBg).padding(horizontal = 72.dp, vertical = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(48.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f).fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(15.dp),
        ) {
            Text(
                stringResource(R.string.onboarding_step_label),
                color = PeekAccent, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold,
            )
            Text(
                stringResource(R.string.onboarding_title),
                color = PeekText, fontSize = 30.sp, fontWeight = FontWeight.SemiBold,
            )
            Text(stringResource(R.string.onboarding_body), color = PeekTextBody, fontSize = 13.5.sp)
            Column(Modifier.padding(top = 6.dp)) {
                listOf(
                    R.string.onboarding_step_1,
                    R.string.onboarding_step_2,
                    R.string.onboarding_step_3,
                ).forEach { id ->
                    Text(
                        AnnotatedString.fromHtml(stringResource(id)),
                        color = PeekTextList, fontSize = 13.sp, lineHeight = 23.sp,
                    )
                }
            }
            Box(Modifier.weight(1f))
            if (settingsFailures > 0) {
                Text(stringResource(R.string.permission_settings_failed), color = PeekOffline, fontSize = 12.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                ScreenButton(
                    text = stringResource(R.string.permission_open_settings),
                    primary = true,
                    onClick = onOpenSettings,
                    modifier = Modifier.focusRequester(openFocus),
                )
                ScreenButton(
                    text = stringResource(R.string.permission_check_again),
                    primary = false,
                    onClick = onCheckAgain,
                )
            }
        }

        Column(
            modifier = Modifier
                .width(315.dp)
                .focusRequester(panelFocus)
                .onFocusChanged { panelFocused = it.isFocused }
                .border(
                    if (panelFocused) 2.dp else 1.dp,
                    if (panelFocused) PeekAccent else PeekPanelBorder,
                    RoundedCornerShape(15.dp),
                )
                .background(PeekSurface, RoundedCornerShape(15.dp))
                .padding(21.dp)
                .focusable(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                stringResource(R.string.permission_panel_title),
                color = PeekText, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold,
            )
            Text(stringResource(R.string.permission_panel_body), color = PeekTextBody, fontSize = 11.sp)
            Text(
                commands,
                color = PeekAccentSoft, fontSize = 10.sp, fontFamily = FontFamily.Monospace, lineHeight = 16.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PeekBgDeep, RoundedCornerShape(9.dp))
                    .padding(10.dp),
            )
            Row(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .fillMaxWidth()
                    .background(PeekWarnBg, RoundedCornerShape(9.dp))
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(8.dp).background(PeekOffline, CircleShape))
                Text(stringResource(R.string.permission_not_granted), color = PeekWarnText, fontSize = 10.5.sp)
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ScreenButton(
    text: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    val container = if (primary) PeekAccent else PeekSurfaceControl
    val content = if (primary) PeekOnAccent else PeekText
    Button(
        onClick = onClick,
        modifier = modifier.height(42.dp),
        shape = ButtonDefaults.shape(shape, shape, shape, shape, shape),
        colors = ButtonDefaults.colors(
            containerColor = container,
            contentColor = content,
            focusedContainerColor = container,
            focusedContentColor = content,
            pressedContainerColor = container,
            pressedContentColor = content,
        ),
        border = ButtonDefaults.border(
            border = Border(BorderStroke(1.dp, if (primary) PeekAccent else PeekSecondaryBorder), shape = shape),
            focusedBorder = Border(BorderStroke(2.dp, PeekFocusBorderLight), shape = shape),
        ),
    ) {
        Text(text, fontSize = 13.sp, fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Normal)
    }
}
