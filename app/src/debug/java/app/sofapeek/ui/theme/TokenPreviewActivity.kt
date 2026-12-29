package app.sofapeek.ui.theme

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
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
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import app.sofapeek.R

class TokenPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TokenPreview() }
    }
}

private val swatches = listOf(
    "bg" to PeekBg, "bg_deep" to PeekBgDeep, "surface" to PeekSurface,
    "surface_menu" to PeekSurfaceMenu, "surface_control" to PeekSurfaceControl,
    "overlay_card" to PeekOverlayCard, "overlay_pill" to PeekOverlayPill,
    "video_placeholder" to PeekVideoPlaceholder, "video_offline" to PeekVideoOffline,
    "stroke" to PeekStroke, "stroke_strong" to PeekStrokeStrong,
    "text" to PeekText, "text_body" to PeekTextBody, "text_list" to PeekTextList,
    "text_muted" to PeekTextMuted, "text_faint" to PeekTextFaint,
    "accent" to PeekAccent, "accent_soft" to PeekAccentSoft, "on_accent" to PeekOnAccent,
    "selected_fill" to PeekSelectedFill, "live" to PeekLive, "event" to PeekEvent,
    "on_event" to PeekOnEvent, "offline" to PeekOffline, "offline_text" to PeekOfflineText,
    "warn_bg" to PeekWarnBg, "warn_text" to PeekWarnText, "vu_inactive" to PeekVuInactive,
)

private val icons = listOf(
    R.drawable.ic_speaker, R.drawable.ic_speaker_waves, R.drawable.ic_eye,
    R.drawable.ic_wifi_off, R.drawable.ic_clock,
)

@OptIn(ExperimentalTvMaterial3Api::class)
@Preview(widthDp = 960, heightDp = 540)
@Composable
fun TokenPreview() {
    SofaPeekTheme {
        Row(
            Modifier.fillMaxSize().background(PeekBg).padding(16.dp),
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
                                            .border(1.dp, PeekTextFaint),
                                    )
                                    Text(
                                        name,
                                        Modifier.padding(start = 6.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PeekText,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PeekPrimaryButton(onClick = {}) { Text("Primary") }
                    PeekSecondaryButton(onClick = {}) { Text("Secondary") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Option A" to false, "Option B" to true, "Option C" to false).forEach { (t, sel) ->
                        Text(
                            t,
                            Modifier.peekSelectable(sel).padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = PeekText,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    icons.forEach {
                        Image(
                            painterResource(it), null, Modifier.size(24.dp),
                            colorFilter = ColorFilter.tint(PeekAccent),
                        )
                    }
                }
                val t = MaterialTheme.typography
                Text("Headline 30 sp 600", style = t.headlineLarge, color = PeekText)
                Text("Title 18 sp 600", style = t.titleLarge, color = PeekText)
                Text("Body large 13.5 sp 400", style = t.bodyLarge, color = PeekTextBody)
                Text("Body medium (list) 13 sp 400", style = t.bodyMedium, color = PeekTextList)
                Text("Label large (button) 13 sp 600", style = t.labelLarge, color = PeekTextMuted)
                Text("SECTION LABEL 10.5 SP 600", style = t.labelMedium, color = PeekTextMuted)
                Text("Caption 9 sp 400", style = t.labelSmall, color = PeekTextFaint)
                Text("rtsp://host:554/stream code 10 sp", style = PeekCodeStyle, color = PeekAccentSoft)
            }
        }
    }
}
