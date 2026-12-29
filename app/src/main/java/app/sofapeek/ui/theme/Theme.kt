package app.sofapeek.ui.theme

import androidx.compose.runtime.Composable
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SofaPeekTheme(content: @Composable () -> Unit) {
    val colorScheme = darkColorScheme(
        primary = PeekAccent,
        onPrimary = PeekOnAccent,
        background = PeekBg,
        onBackground = PeekText,
        surface = PeekSurface,
        onSurface = PeekText,
        surfaceVariant = PeekSurfaceControl,
        border = PeekAccent,
    )
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
