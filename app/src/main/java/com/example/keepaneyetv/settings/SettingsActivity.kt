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
import com.example.keepaneyetv.settings.ui.OptionSheet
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
                // The row that has or last had focus. It gets focus again when the sheet closes.
                var focusKey by rememberSaveable { mutableStateOf(SettingKey.CAMERA) }
                val open = picker
                BackHandler(enabled = open != null) { picker = null }

                val current = settings
                if (current != null) {
                    SettingsScreen(
                        settings = current,
                        listState = listState,
                        focusKey = focusKey,
                        sheetOpen = open != null,
                        onFocused = { focusKey = it },
                        onOpenPicker = { picker = it },
                        onUpdate = { transform -> scope.launch { repository.update(transform) } },
                    )
                    if (open != null) {
                        val spec = pickerSpec(open, current)
                        OptionSheet(
                            title = spec.title,
                            description = spec.description,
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
