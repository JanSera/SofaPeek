package com.example.keepaneyetv.quickmenu

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.example.keepaneyetv.R
import com.example.keepaneyetv.overlay.OverlayCorner
import com.example.keepaneyetv.overlay.OverlayLayout
import com.example.keepaneyetv.overlay.OverlaySize
import com.example.keepaneyetv.settings.AppSettings
import com.example.keepaneyetv.settings.Corner
import com.example.keepaneyetv.settings.WindowSize
import com.example.keepaneyetv.settings.ui.onSelectKey
import com.example.keepaneyetv.ui.theme.KaeAccent
import com.example.keepaneyetv.ui.theme.KaeBgDeep
import com.example.keepaneyetv.ui.theme.KaeOffline
import com.example.keepaneyetv.ui.theme.KaeOfflineText
import com.example.keepaneyetv.ui.theme.KaeOptionBorder
import com.example.keepaneyetv.ui.theme.KaeSelectedFill
import com.example.keepaneyetv.ui.theme.KaeStroke
import com.example.keepaneyetv.ui.theme.KaeSurfaceControl
import com.example.keepaneyetv.ui.theme.KaeSurfaceMenu
import com.example.keepaneyetv.ui.theme.KaeText
import com.example.keepaneyetv.ui.theme.KaeTextFaint
import com.example.keepaneyetv.ui.theme.KaeTextMuted

// Design px x 0.75 = dp. Button radius 14 px, button height 52 px.
private val ItemShape = RoundedCornerShape(10.5.dp)
private val CardShape = RoundedCornerShape(18.dp)
private val ItemHeight = 39.dp
private val CardWidth = 360.dp

/** Quick menu (UI_SPEC 4.5, board 5). Focus starts on the selected size. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun QuickMenuScreen(
    settings: AppSettings,
    onSize: (WindowSize) -> Unit,
    onCorner: (Corner) -> Unit,
    onSettings: () -> Unit,
    onStop: () -> Unit,
) {
    val sizeFocus = remember { FocusRequester() }
    val cornerFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { sizeFocus.requestFocus() }
    // Centre of the screen area the overlay does not use (same inputs as the overlay window).
    val resources = LocalContext.current.resources
    val shiftPx = freeAreaShift(
        resources.displayMetrics.widthPixels,
        resources.displayMetrics.heightPixels,
        resources.displayMetrics.density,
        settings.corner,
        settings.size,
    )
    val cameraName = settings.cameras.firstOrNull()?.name?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.overlay_camera_name_default)

    Box(Modifier.fillMaxSize().background(KaeBgDeep.copy(alpha = 0.72f))) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .absoluteOffset { IntOffset(shiftPx, 0) }
                .width(CardWidth)
                .shadow(18.dp, CardShape)
                .background(KaeSurfaceMenu, CardShape)
                .border(0.75.dp, KaeStroke, CardShape)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Image(
                    painterResource(R.drawable.ic_eye),
                    contentDescription = null,
                    modifier = Modifier.size(21.dp),
                    colorFilter = ColorFilter.tint(KaeAccent),
                )
                Text(
                    stringResource(R.string.quickmenu_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = KaeText,
                )
                Text(
                    stringResource(R.string.quickmenu_monitoring, cameraName),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 9.75.sp,
                    color = KaeTextMuted,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                )
            }

            Section(stringResource(R.string.settings_size)) {
                Segment(WindowSize.S, R.string.quickmenu_size_s, R.string.settings_size_small, settings.size, sizeFocus, cornerFocus, onSize)
                Segment(WindowSize.M, R.string.quickmenu_size_m, R.string.settings_size_medium, settings.size, sizeFocus, cornerFocus, onSize)
                Segment(WindowSize.L, R.string.quickmenu_size_l, R.string.settings_size_large, settings.size, sizeFocus, cornerFocus, onSize)
            }

            Section(stringResource(R.string.quickmenu_corner)) {
                CornerButton(Corner.TOP_LEFT, R.string.settings_corner_top_left, settings.corner, sizeFocus, cornerFocus, onCorner)
                CornerButton(Corner.TOP_RIGHT, R.string.settings_corner_top_right, settings.corner, sizeFocus, cornerFocus, onCorner)
                CornerButton(Corner.BOTTOM_LEFT, R.string.settings_corner_bottom_left, settings.corner, sizeFocus, cornerFocus, onCorner)
                CornerButton(Corner.BOTTOM_RIGHT, R.string.settings_corner_bottom_right, settings.corner, sizeFocus, cornerFocus, onCorner)
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MenuItem(
                    modifier = Modifier.weight(1f),
                    selected = false,
                    idleFill = KaeSurfaceControl,
                    idleBorder = KaeOptionBorder,
                    onClick = onSettings,
                ) {
                    Text(
                        stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 11.25.sp,
                        color = KaeText,
                    )
                }
                MenuItem(
                    modifier = Modifier.weight(1f),
                    selected = false,
                    idleFill = Color.Transparent,
                    idleBorder = KaeOffline,
                    onClick = onStop,
                ) {
                    Text(
                        stringResource(R.string.quickmenu_stop),
                        style = MaterialTheme.typography.labelLarge,
                        fontSize = 11.25.sp,
                        color = KaeOfflineText,
                    )
                }
            }
        }
        Text(
            stringResource(R.string.quickmenu_hint),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .absoluteOffset { IntOffset(shiftPx, 0) }
                .padding(bottom = 40.dp),
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 9.75.sp,
            color = KaeTextFaint,
        )
    }
}

/**
 * Horizontal shift in px that centres the card in the free area beside the overlay. 0 when the card does not fit.
 * Overlay on the right: free area [0, rect.left]. Overlay on the left: [rect.right, screenW].
 */
private fun freeAreaShift(screenW: Int, screenH: Int, density: Float, corner: Corner, size: WindowSize): Int {
    val overlayCorner = when (corner) {
        Corner.TOP_LEFT -> OverlayCorner.TOP_LEFT
        Corner.TOP_RIGHT -> OverlayCorner.TOP_RIGHT
        Corner.BOTTOM_LEFT -> OverlayCorner.BOTTOM_LEFT
        Corner.BOTTOM_RIGHT -> OverlayCorner.BOTTOM_RIGHT
    }
    val overlaySize = when (size) {
        WindowSize.S -> OverlaySize.S
        WindowSize.M -> OverlaySize.M
        WindowSize.L -> OverlaySize.L
    }
    val rect = OverlayLayout.videoRect(screenW, screenH, density, overlayCorner, overlaySize)
    val onRight = corner == Corner.TOP_RIGHT || corner == Corner.BOTTOM_RIGHT
    val start = if (onRight) 0 else rect.right
    val end = if (onRight) rect.left else screenW
    if (end - start < CardWidth.value * density) return 0
    return (start + end) / 2 - screenW / 2
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun Section(label: String, content: @Composable RowScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(7.5.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontSize = 9.75.sp, color = KaeTextMuted)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), content = content)
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun RowScope.Segment(
    value: WindowSize,
    label: Int,
    description: Int,
    current: WindowSize,
    focusRequester: FocusRequester,
    cornerFocus: FocusRequester,
    onSelect: (WindowSize) -> Unit,
) {
    val selected = value == current
    val descriptionText = stringResource(description)
    MenuItem(
        modifier = Modifier
            .weight(1f)
            // Down from any size goes to the selected corner.
            .focusProperties { down = cornerFocus }
            .then(if (selected) Modifier.focusRequester(focusRequester) else Modifier)
            .semantics { contentDescription = descriptionText },
        selected = selected,
        idleFill = KaeSurfaceControl,
        idleBorder = KaeOptionBorder,
        onClick = { onSelect(value) },
    ) {
        Text(
            stringResource(label),
            style = if (selected) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
            fontSize = 12.sp,
            color = KaeText,
        )
    }
}

@Composable
private fun RowScope.CornerButton(
    value: Corner,
    description: Int,
    current: Corner,
    sizeFocus: FocusRequester,
    cornerFocus: FocusRequester,
    onSelect: (Corner) -> Unit,
) {
    val selected = value == current
    val descriptionText = stringResource(description)
    val align = when (value) {
        Corner.TOP_LEFT -> Alignment.TopStart
        Corner.TOP_RIGHT -> Alignment.TopEnd
        Corner.BOTTOM_LEFT -> Alignment.BottomStart
        Corner.BOTTOM_RIGHT -> Alignment.BottomEnd
    }
    MenuItem(
        modifier = Modifier
            .weight(1f)
            // Up from any corner goes to the selected size.
            .focusProperties { up = sizeFocus }
            .then(if (selected) Modifier.focusRequester(cornerFocus) else Modifier)
            .semantics { contentDescription = descriptionText },
        selected = selected,
        idleFill = KaeSurfaceControl,
        idleBorder = KaeOptionBorder,
        onClick = { onSelect(value) },
        contentAlignment = align,
        contentPadding = 7.5.dp,
    ) {
        Box(
            Modifier
                .size(width = 13.5.dp, height = 8.25.dp)
                .background(if (selected) KaeAccent else KaeTextFaint, RoundedCornerShape(2.25.dp))
        )
    }
}

/** Spec section 3: focused 3 px accent border, selected 1 px accent on the selected fill. */
@Composable
private fun MenuItem(
    modifier: Modifier,
    selected: Boolean,
    idleFill: Color,
    idleBorder: Color,
    onClick: () -> Unit,
    contentAlignment: Alignment = Alignment.Center,
    contentPadding: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val border = when {
        focused -> Modifier.border(dimensionResource(R.dimen.kae_focus_border), KaeAccent, ItemShape)
        selected -> Modifier.border(dimensionResource(R.dimen.kae_selected_border), KaeAccent, ItemShape)
        else -> Modifier.border(0.75.dp, idleBorder, ItemShape)
    }
    Box(
        modifier = modifier
            .height(ItemHeight)
            .onSelectKey(onClick)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .background(if (selected) KaeSelectedFill else idleFill, ItemShape)
            .then(border)
            .padding(contentPadding),
        contentAlignment = contentAlignment,
        content = content,
    )
}
