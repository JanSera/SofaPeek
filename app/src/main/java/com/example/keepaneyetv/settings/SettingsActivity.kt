package com.example.keepaneyetv.settings

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.example.keepaneyetv.app.App
import com.example.keepaneyetv.settings.ui.OptionPickerScreen
import com.example.keepaneyetv.settings.ui.SettingKey
import com.example.keepaneyetv.settings.ui.SettingsScreen
import com.example.keepaneyetv.settings.ui.pickerSpec
import com.example.keepaneyetv.ui.theme.KeepAnEyeTVTheme
import kotlinx.coroutines.launch

class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = (application as App).container.settingsRepository
        setContent {
            KeepAnEyeTVTheme {
                val settings by repository.flow.collectAsState(initial = null)
                val scope = rememberCoroutineScope()
                val listState = rememberLazyListState()
                var picker by rememberSaveable { mutableStateOf<SettingKey?>(null) }
                // The row that opened the picker gets focus again when the list comes back.
                var focusKey by rememberSaveable { mutableStateOf(SettingKey.CAMERA) }
                val open = picker
                BackHandler(enabled = open != null) { picker = null }

                val current = settings
                if (current != null) {
                    if (open == null) {
                        SettingsScreen(
                            settings = current,
                            listState = listState,
                            initialFocus = focusKey,
                            onOpenPicker = { key ->
                                focusKey = key
                                picker = key
                            },
                            onUpdate = { transform -> scope.launch { repository.update(transform) } },
                        )
                    } else {
                        val spec = pickerSpec(open, current)
                        OptionPickerScreen(
                            title = spec.title,
                            options = spec.options,
                            selectedIndex = spec.selectedIndex,
                            onSelect = { index ->
                                scope.launch { repository.update { spec.apply(it, index) } }
                                picker = null
                            },
                        )
                    }
                }
            }
        }
    }
}
