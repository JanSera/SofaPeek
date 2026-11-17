package com.example.keepaneyetv.ui.theme

import androidx.compose.runtime.Composable
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun KeepAnEyeTVTheme(content: @Composable () -> Unit) {
    val colorScheme = darkColorScheme(
        primary = KaeAccent,
        onPrimary = KaeOnAccent,
        background = KaeBg,
        onBackground = KaeText,
        surface = KaeSurface,
        onSurface = KaeText,
        surfaceVariant = KaeSurfaceControl,
        border = KaeAccent,
    )
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
