package com.example.keepaneyetv.launch

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.example.keepaneyetv.R
import com.example.keepaneyetv.onboarding.OverlayPermissionScreen
import com.example.keepaneyetv.ui.theme.KeepAnEyeTVTheme

class LauncherActivity : ComponentActivity() {
    private var granted by mutableStateOf(false)
    private var settingsFailed by mutableStateOf(false)

    @OptIn(ExperimentalTvMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            KeepAnEyeTVTheme {
                Surface(Modifier.fillMaxSize(), shape = RectangleShape) {
                    if (granted) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(stringResource(R.string.permission_ok))
                        }
                    } else {
                        OverlayPermissionScreen(
                            settingsFailed = settingsFailed,
                            onOpenSettings = ::openOverlaySettings,
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        granted = Settings.canDrawOverlays(this)
    }

    private fun openOverlaySettings() {
        try {
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:$packageName".toUri())
            )
        } catch (e: ActivityNotFoundException) {
            settingsFailed = true
        }
    }
}
