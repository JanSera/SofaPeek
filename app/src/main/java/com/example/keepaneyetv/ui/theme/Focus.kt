package com.example.keepaneyetv.ui.theme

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
import com.example.keepaneyetv.R

// Focus and selection styles. Corner radius: 14 design px x 0.75, rounded.
private val KaeControlShape = RoundedCornerShape(10.5.dp)
val KaeSecondaryBorder = Color.White.copy(alpha = 0.16f)

/** Idle border of the info panel on the permission screen. */
val KaePanelBorder = Color.White.copy(alpha = 0.08f)

/** Focus border for buttons that may be filled with the accent color. */
val KaeFocusBorderLight = Color.White

/** Border of an unselected option card in the settings option sheet. */
val KaeOptionBorder = Color.White.copy(alpha = 0.12f)

/** Draws focused / selected / selected+focused states. Makes the element focusable. */
fun Modifier.kaeSelectable(selected: Boolean): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val focusWidth = dimensionResource(R.dimen.kae_focus_border)
    val selectedWidth = dimensionResource(R.dimen.kae_selected_border)
    val fill = if (selected) KaeSelectedFill else Color.Transparent
    val borderModifier = when {
        focused -> Modifier.border(focusWidth, KaeAccent, KaeControlShape)
        selected -> Modifier.border(selectedWidth, KaeAccent, KaeControlShape)
        else -> Modifier
    }
    this
        .onFocusChanged { focused = it.hasFocus }
        .focusable()
        .background(fill, KaeControlShape)
        .then(borderModifier)
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun KaePrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val focusBorder = Border(BorderStroke(dimensionResource(R.dimen.kae_focus_border), KaeAccent))
    Button(
        onClick = onClick,
        modifier = modifier,
        shape = ButtonDefaults.shape(KaeControlShape),
        colors = ButtonDefaults.colors(
            containerColor = KaeAccent,
            contentColor = KaeOnAccent,
            focusedContainerColor = KaeAccent,
            focusedContentColor = KaeOnAccent,
            pressedContainerColor = KaeAccent,
            pressedContentColor = KaeOnAccent,
        ),
        border = ButtonDefaults.border(focusedBorder = focusBorder),
        content = content,
    )
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun KaeSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val focusBorder = Border(BorderStroke(dimensionResource(R.dimen.kae_focus_border), KaeAccent))
    val idleBorder = Border(BorderStroke(1.dp, KaeSecondaryBorder))
    Button(
        onClick = onClick,
        modifier = modifier,
        shape = ButtonDefaults.shape(KaeControlShape),
        colors = ButtonDefaults.colors(
            containerColor = KaeSurfaceControl,
            contentColor = KaeText,
            focusedContainerColor = KaeSurfaceControl,
            focusedContentColor = KaeText,
            pressedContainerColor = KaeSurfaceControl,
            pressedContentColor = KaeText,
        ),
        border = ButtonDefaults.border(border = idleBorder, focusedBorder = focusBorder),
        content = content,
    )
}
