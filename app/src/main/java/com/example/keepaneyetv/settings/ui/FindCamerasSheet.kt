package com.example.keepaneyetv.settings.ui

import android.content.Context
import android.net.ConnectivityManager
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.example.keepaneyetv.R
import com.example.keepaneyetv.camera.LanHost
import com.example.keepaneyetv.camera.LanScanner
import com.example.keepaneyetv.player.PlayerConstants
import com.example.keepaneyetv.ui.theme.KaeAccent
import com.example.keepaneyetv.ui.theme.KaeBgDeep
import com.example.keepaneyetv.ui.theme.KaeLive
import com.example.keepaneyetv.ui.theme.KaeOptionBorder
import com.example.keepaneyetv.ui.theme.KaeStroke
import com.example.keepaneyetv.ui.theme.KaeStrokeStrong
import com.example.keepaneyetv.ui.theme.KaeSurfaceControl
import com.example.keepaneyetv.ui.theme.KaeSurfaceMenu
import com.example.keepaneyetv.ui.theme.KaeText
import com.example.keepaneyetv.ui.theme.KaeTextBody
import com.example.keepaneyetv.ui.theme.KaeTextFaint
import com.example.keepaneyetv.ui.theme.KaeTextMuted
import java.net.Inet4Address

private val RowShape = RoundedCornerShape(10.5.dp)
private val SmallButtonShape = RoundedCornerShape(9.dp)

/**
 * Find cameras sheet (board 15, sheet style of UI_SPEC 4.8): scans the TV's subnet on ports 554
 * and 8554 and lists the hosts that answer. Selecting a row calls [onPick]. Back calls [onClose];
 * leaving the composition cancels a running scan. Focus stays inside the sheet.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun FindCamerasSheet(onPick: (LanHost) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val network = remember { ownIpv4(context) }
    var scanRun by remember { mutableIntStateOf(0) }
    // null while scanning.
    var hosts by remember { mutableStateOf<List<LanHost>?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    val scanFocus = remember { FocusRequester() }
    val firstRow = remember { FocusRequester() }
    val again = remember { FocusRequester() }

    BackHandler(onBack = onClose)

    LaunchedEffect(scanRun) {
        hosts = null
        progress = 0f
        val found = if (network == null) emptyList() else {
            LanScanner().scan(network.first, network.second, onProgress = { done, total -> progress = done.toFloat() / total })
        }
        // Count only, no addresses.
        Log.i(PlayerConstants.LOG_TAG, "scan done: ${found.size} found")
        hosts = found
    }
    LaunchedEffect(hosts) {
        withFrameNanos { }
        val h = hosts
        when {
            h == null -> scanFocus.requestFocus()
            h.isNotEmpty() -> firstRow.requestFocus()
            else -> again.requestFocus()
        }
    }

    val range = network?.let {
        val (first, last) = LanScanner.range(it.first, it.second)
        stringResource(R.string.camera_find_range, first, last.substringAfterLast('.'))
    }

    Box(Modifier.fillMaxSize().background(KaeBgDeep.copy(alpha = 0.72f))) {
        Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(390.dp)
                .fillMaxHeight()
                .shadow(18.dp)
                .background(KaeSurfaceMenu),
        ) {
            Box(Modifier.width(1.dp).fillMaxHeight().background(KaeStroke))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    // Focus trap: a D-pad move that would leave the sheet is cancelled.
                    .focusProperties { onExit = { cancelFocusChange() } }
                    .focusGroup()
                    .padding(start = 36.dp, end = 36.dp, top = 48.dp, bottom = 30.dp),
                verticalArrangement = Arrangement.spacedBy(10.5.dp),
            ) {
                Text(stringResource(R.string.camera_form_title), style = MaterialTheme.typography.bodyMedium, fontSize = 10.5.sp, color = KaeTextMuted)
                Text(stringResource(R.string.camera_find_title), style = MaterialTheme.typography.titleLarge, fontSize = 18.sp, color = KaeText)
                if (range != null) {
                    Text(
                        stringResource(R.string.camera_find_desc, range),
                        modifier = Modifier.padding(bottom = 7.5.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 11.25.sp,
                        lineHeight = 17.sp,
                        color = KaeTextBody,
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.5.dp)) {
                    val h = hosts
                    if (h == null) {
                        // Focus target while scanning, so focus stays in the sheet.
                        Column(
                            Modifier.fillMaxWidth().focusRequester(scanFocus).focusable(),
                            verticalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            Text(
                                stringResource(R.string.camera_find_searching, range ?: ""),
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = 10.5.sp,
                                color = KaeTextMuted,
                            )
                            Box(Modifier.fillMaxWidth().height(3.dp).background(KaeSurfaceControl, CircleShape)) {
                                Box(Modifier.fillMaxWidth(progress).height(3.dp).background(KaeAccent, CircleShape))
                            }
                        }
                    } else {
                        Column(
                            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.5.dp),
                        ) {
                            h.forEachIndexed { i, host ->
                                HostRow(host, if (i == 0) Modifier.focusRequester(firstRow) else Modifier) { onPick(host) }
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(top = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.5.dp),
                        ) {
                            if (h.isNotEmpty()) CheckIcon()
                            Text(
                                if (h.isEmpty()) stringResource(R.string.camera_find_none) else stringResource(R.string.camera_find_done, h.size),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = 10.5.sp,
                                lineHeight = 15.sp,
                                color = KaeTextMuted,
                            )
                            SmallButton(stringResource(R.string.camera_find_again), Modifier.focusRequester(again)) { scanRun++ }
                        }
                    }
                }
                Text(
                    stringResource(R.string.camera_find_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 9.75.sp,
                    lineHeight = 14.sp,
                    color = KaeTextFaint,
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun HostRow(host: LanHost, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val focusWidth = dimensionResource(R.dimen.kae_focus_border)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .onSelectKey(onClick)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .background(KaeSurfaceControl, RowShape)
            .border(if (focused) focusWidth else 1.dp, if (focused) KaeAccent else KaeOptionBorder, RowShape)
            .padding(horizontal = 13.5.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.5.dp),
    ) {
        Image(
            painterResource(R.drawable.ic_eye),
            contentDescription = null,
            modifier = Modifier.size(15.dp),
            colorFilter = ColorFilter.tint(if (focused) KaeAccent else KaeTextFaint),
        )
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(host.ip, style = MaterialTheme.typography.labelLarge, fontSize = 12.75.sp, fontWeight = FontWeight.SemiBold, color = KaeText)
            Text(
                stringResource(R.string.camera_find_port, host.port),
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 10.5.sp,
                color = if (focused) KaeTextBody else KaeTextMuted,
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SmallButton(text: String, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val focusWidth = dimensionResource(R.dimen.kae_focus_border)
    Box(
        modifier = modifier
            .height(33.dp)
            .onSelectKey(onClick)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .background(KaeSurfaceControl, SmallButtonShape)
            .border(if (focused) focusWidth else 1.dp, if (focused) KaeAccent else KaeStrokeStrong, SmallButtonShape)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, fontSize = 11.25.sp, color = KaeText)
    }
}

/** Check mark (M20 6 9 17l-5-5 in a 24 grid, 2 px stroke), `live` color. */
@Composable
private fun CheckIcon() {
    Canvas(Modifier.size(12.dp)) {
        val s = size.width / 24f
        val path = Path().apply {
            moveTo(20 * s, 6 * s)
            lineTo(9 * s, 17 * s)
            lineTo(4 * s, 12 * s)
        }
        drawPath(path, KaeLive, style = Stroke(width = 2 * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** The TV's IPv4 address and prefix length on the active network, or null. */
private fun ownIpv4(context: Context): Pair<String, Int>? {
    val cm = context.getSystemService(ConnectivityManager::class.java) ?: return null
    val link = cm.getLinkProperties(cm.activeNetwork) ?: return null
    val address = link.linkAddresses.firstOrNull { it.address is Inet4Address } ?: return null
    val ip = address.address.hostAddress ?: return null
    return ip to address.prefixLength
}
