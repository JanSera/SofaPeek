package com.example.keepaneyetv.settings.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.example.keepaneyetv.R
import com.example.keepaneyetv.ui.theme.KaeAccent
import com.example.keepaneyetv.ui.theme.KaeOfflineText
import com.example.keepaneyetv.ui.theme.KaeOptionBorder
import com.example.keepaneyetv.ui.theme.KaeSurfaceControl
import com.example.keepaneyetv.ui.theme.KaeText
import com.example.keepaneyetv.ui.theme.KaeTextFaint
import com.example.keepaneyetv.ui.theme.KaeTextMuted

internal val FieldShape = RoundedCornerShape(10.5.dp)

/**
 * Label, input box, and an error or hint line under it (TV text field pattern).
 * The focusable box only shows the value; it starts no input session. DPAD_CENTER or Enter on the
 * box starts editing: focus moves into the BasicTextField and the keyboard opens. IME Done/Next ends
 * editing with focus on the box (Next then moves to the next box); [onEditEnd] runs. Back while the
 * keyboard is open only closes the keyboard (the IME takes the key); the next Back ends editing
 * (a BackHandler in the field, so it never reaches the form's or the activity's handler).
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun FormTextField(
    label: String,
    value: String,
    // What the box shows when not editing (masked password and user info).
    shown: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier,
    fieldModifier: Modifier,
    error: String?,
    hint: String?,
    placeholder: String?,
    isPassword: Boolean,
    keyboardType: KeyboardType,
    onEditEnd: () -> Unit,
    trailing: (@Composable () -> Unit)?,
    // A long value shows its end, with "…" at the start (stream paths).
    showEnd: Boolean,
) {
    var focused by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var moveNext by remember { mutableStateOf(false) }
    var inputFocused by remember { mutableStateOf(false) }
    val box = remember { FocusRequester() }
    val input = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focusWidth = dimensionResource(R.dimen.kae_focus_border)
    val textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.75.sp, color = KaeText)

    // refocus: put focus back on the box first, so focus never falls out of the form.
    fun stopEditing(refocus: Boolean, next: Boolean = false) {
        if (!editing) return
        if (refocus) box.requestFocus()
        moveNext = next
        inputFocused = false
        editing = false
        onEditEnd()
    }

    // Back with the keyboard closed: end editing, stay on this field. Added after the form's and the
    // activity's handlers, so it wins while editing. Android 16 (targetSdk 36) no longer dispatches
    // KEYCODE_BACK as a key event, so a key handler would not see it there. Below 16 Compose may take
    // the key first as a focus exit to the box, which ends editing the same way.
    BackHandler(enabled = editing) { stopEditing(refocus = true) }

    LaunchedEffect(editing) {
        if (editing) {
            input.requestFocus()
            keyboard?.show()
        } else if (moveNext) {
            moveNext = false
            focusManager.moveFocus(FocusDirection.Next)
        }
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.5.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontSize = 10.5.sp, color = KaeTextMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(fieldModifier)
                    .focusRequester(box)
                    .onFocusChanged { focused = it.hasFocus }
                    .onKeyEvent { e ->
                        val select = e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter
                        if (!select || editing) return@onKeyEvent false
                        if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) editing = true
                        true
                    }
                    .focusable()
                    .height(39.dp)
                    .background(KaeSurfaceControl, FieldShape)
                    .border(if (focused) focusWidth else 1.dp, if (focused) KaeAccent else KaeOptionBorder, FieldShape)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (editing) {
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(input)
                            // onFocusChanged also runs once on attach (not focused): only a real loss ends editing.
                            .onFocusChanged {
                                if (inputFocused && !it.isFocused) stopEditing(refocus = false)
                                inputFocused = it.isFocused
                            },
                        singleLine = true,
                        textStyle = textStyle,
                        cursorBrush = SolidColor(KaeAccent),
                        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
                        keyboardOptions = KeyboardOptions(
                            autoCorrectEnabled = false,
                            keyboardType = keyboardType,
                            imeAction = ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { stopEditing(refocus = true, next = true) },
                            onDone = { stopEditing(refocus = true) },
                        ),
                    )
                } else {
                    Text(
                        if (value.isEmpty() && placeholder != null) placeholder else shown,
                        style = textStyle,
                        color = if (value.isEmpty()) KaeTextFaint else KaeText,
                        maxLines = 1,
                        softWrap = false,
                        overflow = if (showEnd) TextOverflow.StartEllipsis else TextOverflow.Clip,
                    )
                }
            }
            trailing?.invoke()
        }
        if (error != null) {
            Text(error, style = MaterialTheme.typography.bodyMedium, fontSize = 9.75.sp, color = KaeOfflineText)
        } else if (hint != null) {
            Text(hint, style = MaterialTheme.typography.bodyMedium, fontSize = 9.75.sp, color = KaeTextMuted)
        }
    }
}
