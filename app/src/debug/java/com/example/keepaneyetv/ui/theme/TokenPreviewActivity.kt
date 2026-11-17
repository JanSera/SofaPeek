package com.example.keepaneyetv.ui.theme

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.example.keepaneyetv.R

class TokenPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TokenPreview() }
    }
}

private val swatches = listOf(
    "bg" to KaeBg, "bg_deep" to KaeBgDeep, "surface" to KaeSurface,
    "surface_menu" to KaeSurfaceMenu, "surface_control" to KaeSurfaceControl,
    "overlay_card" to KaeOverlayCard, "overlay_pill" to KaeOverlayPill,
    "video_placeholder" to KaeVideoPlaceholder, "video_offline" to KaeVideoOffline,
    "stroke" to KaeStroke, "stroke_strong" to KaeStrokeStrong,
    "text" to KaeText, "text_body" to KaeTextBody, "text_list" to KaeTextList,
    "text_muted" to KaeTextMuted, "text_faint" to KaeTextFaint,
    "accent" to KaeAccent, "accent_soft" to KaeAccentSoft, "on_accent" to KaeOnAccent,
    "selected_fill" to KaeSelectedFill, "live" to KaeLive, "event" to KaeEvent,
    "on_event" to KaeOnEvent, "offline" to KaeOffline, "offline_text" to KaeOfflineText,
    "warn_bg" to KaeWarnBg, "warn_text" to KaeWarnText, "vu_inactive" to KaeVuInactive,
)

private val icons = listOf(
    R.drawable.ic_speaker, R.drawable.ic_speaker_waves, R.drawable.ic_eye,
    R.drawable.ic_wifi_off, R.drawable.ic_clock,
)

@OptIn(ExperimentalTvMaterial3Api::class)
@Preview(widthDp = 960, heightDp = 540)
@Composable
fun TokenPreview() {
    KeepAnEyeTVTheme {
        Row(
            Modifier.fillMaxSize().background(KaeBg).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    swatches.chunked(14).forEach { col ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            col.forEach { (name, color) ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        Modifier.size(22.dp, 14.dp).background(color)
                                            .border(1.dp, KaeTextFaint),
                                    )
                                    Text(
                                        name,
                                        Modifier.padding(start = 6.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = KaeText,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    KaePrimaryButton(onClick = {}) { Text("Primary") }
                    KaeSecondaryButton(onClick = {}) { Text("Secondary") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Option A" to false, "Option B" to true, "Option C" to false).forEach { (t, sel) ->
                        Text(
                            t,
                            Modifier.kaeSelectable(sel).padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = KaeText,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    icons.forEach {
                        Image(
                            painterResource(it), null, Modifier.size(24.dp),
                            colorFilter = ColorFilter.tint(KaeAccent),
                        )
                    }
                }
                val t = MaterialTheme.typography
                Text("Headline 30 sp 600", style = t.headlineLarge, color = KaeText)
                Text("Title 18 sp 600", style = t.titleLarge, color = KaeText)
                Text("Body large 13.5 sp 400", style = t.bodyLarge, color = KaeTextBody)
                Text("Body medium (list) 13 sp 400", style = t.bodyMedium, color = KaeTextList)
                Text("Label large (button) 13 sp 600", style = t.labelLarge, color = KaeTextMuted)
                Text("SECTION LABEL 10.5 SP 600", style = t.labelMedium, color = KaeTextMuted)
                Text("Caption 9 sp 400", style = t.labelSmall, color = KaeTextFaint)
                Text("rtsp://host:554/stream code 10 sp", style = KaeCodeStyle, color = KaeAccentSoft)
            }
        }
    }
}
