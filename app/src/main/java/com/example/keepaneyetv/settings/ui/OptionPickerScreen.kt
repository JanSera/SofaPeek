package com.example.keepaneyetv.settings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.example.keepaneyetv.ui.theme.KaeBg
import com.example.keepaneyetv.ui.theme.KaeOfflineText
import com.example.keepaneyetv.ui.theme.KaeSurfaceControl
import com.example.keepaneyetv.ui.theme.KaeText
import com.example.keepaneyetv.ui.theme.kaeSelectable

/** [note] is a warning line shown under the option. */
data class PickerOption(val label: String, val note: String? = null)

/** Options are identified by their index in [options]. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OptionPickerScreen(
    title: String,
    options: List<PickerOption>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    Column(
        modifier = Modifier.fillMaxSize().background(KaeBg).padding(horizontal = 72.dp, vertical = 48.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineLarge, color = KaeText)
        Column(
            modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            options.forEachIndexed { index, option ->
                val isSelected = index == selectedIndex
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .then(if (isSelected) Modifier.focusRequester(focus) else Modifier)
                            .onSelectKey { onSelect(index) }
                            .background(KaeSurfaceControl, RoundedCornerShape(10.5.dp))
                            .kaeSelectable(isSelected)
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(option.label, style = MaterialTheme.typography.bodyLarge, color = KaeText)
                    }
                    if (option.note != null) {
                        Text(
                            option.note,
                            style = MaterialTheme.typography.labelSmall,
                            color = KaeOfflineText,
                            modifier = Modifier.padding(start = 18.dp, top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}
