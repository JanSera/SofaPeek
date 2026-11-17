package com.example.keepaneyetv.onboarding

import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.Text
import com.example.keepaneyetv.R

@Composable
fun OverlayPermissionScreen(
    settingsFailed: Boolean,
    onOpenSettings: () -> Unit,
) {
    val adbFocus = remember { FocusRequester() }
    var adbFocused by remember { mutableStateOf(false) }
    LaunchedEffect(settingsFailed) {
        if (settingsFailed) adbFocus.requestFocus()
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(48.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Text(stringResource(R.string.permission_title))
        Text(stringResource(R.string.permission_body))
        Button(onClick = onOpenSettings) {
            Text(stringResource(R.string.permission_open_settings))
        }
        if (settingsFailed) {
            Text(stringResource(R.string.permission_settings_failed))
        }
        Text(stringResource(R.string.permission_adb_hint))
        Text(
            text = stringResource(R.string.permission_adb_command),
            modifier = Modifier
                .focusRequester(adbFocus)
                .onFocusChanged { adbFocused = it.isFocused }
                .border(2.dp, if (adbFocused) Color.White else Color.Transparent, RoundedCornerShape(4.dp))
                .padding(8.dp)
                .focusable(),
        )
    }
}
