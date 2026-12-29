package app.sofapeek.settings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import app.sofapeek.R
import app.sofapeek.ui.theme.PeekAccent
import app.sofapeek.ui.theme.PeekBgDeep
import app.sofapeek.ui.theme.PeekOptionBorder
import app.sofapeek.ui.theme.PeekSelectedFill
import app.sofapeek.ui.theme.PeekStroke
import app.sofapeek.ui.theme.PeekSurfaceControl
import app.sofapeek.ui.theme.PeekSurfaceMenu
import app.sofapeek.ui.theme.PeekText
import app.sofapeek.ui.theme.PeekTextBody
import app.sofapeek.ui.theme.PeekTextFaint
import app.sofapeek.ui.theme.PeekTextMuted
import app.sofapeek.ui.theme.PeekWarnText

/** [subtitle] and [warning] are optional lines under the option title. */
data class PickerOption(val label: String, val subtitle: String? = null, val warning: String? = null)

private val OptionShape = RoundedCornerShape(10.5.dp)

/**
 * Option sheet: scrim over the list, sheet on the right edge.
 * Options are identified by their index in [options]. Focus starts on the current value
 * and stays inside the sheet: moves out of it are cancelled and the list rows cannot take focus while it is open.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OptionSheet(
    title: String,
    description: String,
    options: List<PickerOption>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    Box(Modifier.fillMaxSize().background(PeekBgDeep.copy(alpha = 0.72f))) {
        Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(390.dp)
                .fillMaxHeight()
                .shadow(18.dp)
                .background(PeekSurfaceMenu),
        ) {
            Box(Modifier.width(1.dp).fillMaxHeight().background(PeekStroke))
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
                Text(
                    stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 10.5.sp,
                    color = PeekTextMuted,
                )
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    fontSize = 18.sp,
                    color = PeekText,
                )
                Text(
                    description,
                    modifier = Modifier.padding(bottom = 7.5.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 11.25.sp,
                    lineHeight = 17.sp,
                    color = PeekTextBody,
                )
                options.forEachIndexed { index, option ->
                    OptionItem(
                        option = option,
                        selected = index == selectedIndex,
                        modifier = if (index == selectedIndex) Modifier.focusRequester(focus) else Modifier,
                        onClick = { onSelect(index) },
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    stringResource(R.string.settings_sheet_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 9.75.sp,
                    color = PeekTextFaint,
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun OptionItem(
    option: PickerOption,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val focusWidth = dimensionResource(R.dimen.peek_focus_border)
    val selectedWidth = dimensionResource(R.dimen.peek_selected_border)
    val border = when {
        focused -> Modifier.border(focusWidth, PeekAccent, OptionShape)
        selected -> Modifier.border(selectedWidth, PeekAccent, OptionShape)
        else -> Modifier.border(1.dp, PeekOptionBorder, OptionShape)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .onSelectKey(onClick)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .background(if (selected) PeekSelectedFill else PeekSurfaceControl, OptionShape)
            .then(border)
            .padding(horizontal = 13.5.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.5.dp),
    ) {
        Radio(selected, Modifier.padding(top = 0.75.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.5.dp)) {
            Text(
                option.label,
                style = MaterialTheme.typography.labelLarge,
                fontSize = 12.75.sp,
                fontWeight = FontWeight.SemiBold,
                color = PeekText,
            )
            if (option.subtitle != null) {
                Text(
                    option.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 10.5.sp,
                    color = if (selected) PeekTextBody else PeekTextMuted,
                )
            }
            if (option.warning != null) {
                Text(
                    option.warning,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 9.75.sp,
                    lineHeight = 14.sp,
                    color = PeekWarnText,
                )
            }
        }
    }
}

@Composable
private fun Radio(selected: Boolean, modifier: Modifier = Modifier) {
    val ring = if (selected) PeekAccent else PeekTextFaint
    Box(
        modifier = modifier.size(15.dp).border(1.5.dp, ring, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Box(Modifier.size(7.5.dp).background(PeekAccent, CircleShape))
    }
}
