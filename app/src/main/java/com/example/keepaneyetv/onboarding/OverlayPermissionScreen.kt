package com.example.keepaneyetv.onboarding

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
import androidx.compose.ui.graphics.Color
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
import com.example.keepaneyetv.R
import java.net.Inet4Address

// Temporary plain colors from UI_SPEC section 2; real tokens come in M2-T0.
private val Bg = Color(0xFF14171C)
private val BgDeep = Color(0xFF0E1013)
private val Surface = Color(0xFF1C2026)
private val SurfaceControl = Color(0xFF242930)
private val TextPrimary = Color(0xFFF2F4F7)
private val TextBody = Color(0xFFC9CED6)
private val TextList = Color(0xFFE2E5EA)
private val Accent = Color(0xFF7FD8C9)
private val AccentSoft = Color(0xFFA8E8DD)
private val OnAccent = Color(0xFF0E1A18)
private val Offline = Color(0xFFE9A06B)
private val WarnBg = Color(0xFF2A2620)
private val WarnText = Color(0xFFF3D9C4)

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
        modifier = Modifier.fillMaxSize().background(Bg).padding(horizontal = 72.dp, vertical = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(48.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f).fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(15.dp),
        ) {
            Text(
                stringResource(R.string.onboarding_step_label),
                color = Accent, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold,
            )
            Text(
                stringResource(R.string.onboarding_title),
                color = TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.SemiBold,
            )
            Text(stringResource(R.string.onboarding_body), color = TextBody, fontSize = 13.5.sp)
            Column(Modifier.padding(top = 6.dp)) {
                listOf(
                    R.string.onboarding_step_1,
                    R.string.onboarding_step_2,
                    R.string.onboarding_step_3,
                ).forEach { id ->
                    Text(
                        AnnotatedString.fromHtml(stringResource(id)),
                        color = TextList, fontSize = 13.sp, lineHeight = 23.sp,
                    )
                }
            }
            Box(Modifier.weight(1f))
            if (settingsFailures > 0) {
                Text(stringResource(R.string.permission_settings_failed), color = Offline, fontSize = 12.sp)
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
                    if (panelFocused) Accent else Color(0x14FFFFFF),
                    RoundedCornerShape(15.dp),
                )
                .background(Surface, RoundedCornerShape(15.dp))
                .padding(21.dp)
                .focusable(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                stringResource(R.string.permission_panel_title),
                color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold,
            )
            Text(stringResource(R.string.permission_panel_body), color = TextBody, fontSize = 11.sp)
            Text(
                commands,
                color = AccentSoft, fontSize = 10.sp, fontFamily = FontFamily.Monospace, lineHeight = 16.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BgDeep, RoundedCornerShape(9.dp))
                    .padding(10.dp),
            )
            Row(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .fillMaxWidth()
                    .background(WarnBg, RoundedCornerShape(9.dp))
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(8.dp).background(Offline, CircleShape))
                Text(stringResource(R.string.permission_not_granted), color = WarnText, fontSize = 10.5.sp)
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
    val container = if (primary) Accent else SurfaceControl
    val content = if (primary) OnAccent else TextPrimary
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
            border = Border(BorderStroke(1.dp, if (primary) Accent else Color(0x29FFFFFF)), shape = shape),
            focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = shape),
        ),
    ) {
        Text(text, fontSize = 13.sp, fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Normal)
    }
}
