package app.sofapeek.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import app.sofapeek.R

// Focus and selection styles. Corner radius: 14 design px x 0.75, rounded.
private val PeekControlShape = RoundedCornerShape(10.5.dp)
val PeekSecondaryBorder = Color.White.copy(alpha = 0.16f)

/** Idle border of the info panel on the permission screen. */
val PeekPanelBorder = Color.White.copy(alpha = 0.08f)

/** Focus border for buttons that may be filled with the accent color. */
val PeekFocusBorderLight = Color.White

/** Border of an unselected option card in the settings option sheet. */
val PeekOptionBorder = Color.White.copy(alpha = 0.12f)

/** Draws focused / selected / selected+focused states. Makes the element focusable. */
fun Modifier.peekSelectable(selected: Boolean): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val focusWidth = dimensionResource(R.dimen.peek_focus_border)
    val selectedWidth = dimensionResource(R.dimen.peek_selected_border)
    val fill = if (selected) PeekSelectedFill else Color.Transparent
    val borderModifier = when {
        focused -> Modifier.border(focusWidth, PeekAccent, PeekControlShape)
        selected -> Modifier.border(selectedWidth, PeekAccent, PeekControlShape)
        else -> Modifier
    }
    this
        .onFocusChanged { focused = it.hasFocus }
        .focusable()
        .background(fill, PeekControlShape)
        .then(borderModifier)
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun PeekPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val focusBorder = Border(BorderStroke(dimensionResource(R.dimen.peek_focus_border), PeekAccent))
    Button(
        onClick = onClick,
        modifier = modifier,
        shape = ButtonDefaults.shape(PeekControlShape),
        colors = ButtonDefaults.colors(
            containerColor = PeekAccent,
            contentColor = PeekOnAccent,
            focusedContainerColor = PeekAccent,
            focusedContentColor = PeekOnAccent,
            pressedContainerColor = PeekAccent,
            pressedContentColor = PeekOnAccent,
        ),
        border = ButtonDefaults.border(focusedBorder = focusBorder),
        content = content,
    )
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun PeekSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val focusBorder = Border(BorderStroke(dimensionResource(R.dimen.peek_focus_border), PeekAccent))
    val idleBorder = Border(BorderStroke(1.dp, PeekSecondaryBorder))
    Button(
        onClick = onClick,
        modifier = modifier,
        shape = ButtonDefaults.shape(PeekControlShape),
        colors = ButtonDefaults.colors(
            containerColor = PeekSurfaceControl,
            contentColor = PeekText,
            focusedContainerColor = PeekSurfaceControl,
            focusedContentColor = PeekText,
            pressedContainerColor = PeekSurfaceControl,
            pressedContentColor = PeekText,
        ),
        border = ButtonDefaults.border(border = idleBorder, focusedBorder = focusBorder),
        content = content,
    )
}
