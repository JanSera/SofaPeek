package com.example.keepaneyetv.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.example.keepaneyetv.ui.theme.KaeTextFaint
import com.example.keepaneyetv.ui.theme.KaeTextList
import com.example.keepaneyetv.ui.theme.KaeTextMuted
import com.example.keepaneyetv.ui.theme.kaeSelectable

/**
 * Runs [onClick] on DPAD_CENTER or ENTER (first key down only). Place it before `kaeSelectable`
 * so it is a parent of the focus target. One focus target per element.
 * Do not put it on a parent of a BasicTextField: it consumes Enter/NumPadEnter, which the IME actions need.
 */
fun Modifier.onSelectKey(onClick: () -> Unit): Modifier = onKeyEvent { event ->
    val isSelectKey = event.key == Key.DirectionCenter || event.key == Key.Enter ||
        event.key == Key.NumPadEnter
    if (isSelectKey && event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) onClick()
    isSelectKey
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SettingsRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    dimValue: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .onSelectKey(onClick)
            .kaeSelectable(selected = false)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = KaeTextList)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = if (dimValue) KaeTextFaint else KaeTextMuted,
        )
    }
}
