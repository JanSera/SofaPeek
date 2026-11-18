package com.example.keepaneyetv.settings.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.example.keepaneyetv.R
import com.example.keepaneyetv.ui.theme.KaeAccent
import com.example.keepaneyetv.ui.theme.KaeOnAccent
import com.example.keepaneyetv.ui.theme.KaeSurface
import com.example.keepaneyetv.ui.theme.KaeSurfaceControl
import com.example.keepaneyetv.ui.theme.KaeText
import com.example.keepaneyetv.ui.theme.KaeTextBody
import com.example.keepaneyetv.ui.theme.KaeTextFaint
import com.example.keepaneyetv.ui.theme.KaeTextList
import com.example.keepaneyetv.ui.theme.KaeTextMuted
import com.example.keepaneyetv.ui.theme.KaeVuInactive

/**
 * Runs [onClick] on DPAD_CENTER or ENTER (first key down only, no key repeat). Place it before the
 * focus target so it is a parent of it. One focus target per element.
 * Do not put it on a parent of a BasicTextField: it consumes Enter/NumPadEnter, which the IME actions need.
 */
fun Modifier.onSelectKey(onClick: () -> Unit): Modifier = onKeyEvent { event ->
    val isSelectKey = event.key == Key.DirectionCenter || event.key == Key.Enter ||
        event.key == Key.NumPadEnter
    if (isSelectKey && event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) onClick()
    isSelectKey
}

/**
 * One list row (UI_SPEC 4.8). Shows a switch when [switchOn] is set, otherwise [value] and a chevron.
 * [onFocused] is called when the row gains focus.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SettingsRow(
    label: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    switchOn: Boolean? = null,
    dimValue: Boolean = false,
    onFocused: () -> Unit = {},
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.5.dp)
    val borderModifier = if (focused) {
        Modifier.border(dimensionResource(R.dimen.kae_focus_border), KaeAccent, shape)
    } else {
        Modifier
    }
    val valueColor = when {
        dimValue -> KaeTextFaint
        focused -> KaeTextBody
        else -> KaeTextMuted
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .onSelectKey(onClick)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .focusable()
            .background(if (focused) KaeSurfaceControl else KaeSurface, shape)
            .then(borderModifier)
            .padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 12.75.sp,
            color = if (focused) KaeText else KaeTextList,
        )
        if (switchOn != null) {
            SettingsSwitch(switchOn)
        } else {
            if (value != null) {
                Text(
                    value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 11.25.sp,
                    color = valueColor,
                )
            }
            Image(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                modifier = Modifier.size(12.dp),
                colorFilter = ColorFilter.tint(if (focused) KaeTextBody else KaeTextFaint),
            )
        }
    }
}

@Composable
private fun SettingsSwitch(on: Boolean) {
    Box(
        modifier = Modifier
            .width(33.dp)
            .height(19.5.dp)
            .clip(CircleShape)
            .background(if (on) KaeAccent else KaeVuInactive)
            .padding(2.25.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .size(15.dp)
                .clip(CircleShape)
                .background(if (on) KaeOnAccent else KaeTextMuted)
        )
    }
}
