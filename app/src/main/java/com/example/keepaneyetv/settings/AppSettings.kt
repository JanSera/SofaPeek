package com.example.keepaneyetv.settings

import com.example.keepaneyetv.camera.CameraConfig
import kotlinx.serialization.Serializable

enum class Corner { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }
enum class WindowSize { S, M, L }
enum class StreamQuality { HIGH, LOW }

/** NEVER = the window cannot be hidden. DOT = it shrinks to a dot. */
enum class HideMode { NEVER, DOT }
enum class AudioMode { MUTED, ON, ON_EVENT }
enum class Sensitivity { LOW, MEDIUM, HIGH }
enum class AppLanguage { SYSTEM, EN, CS }

@Serializable
data class AppSettings(
    val cameras: List<CameraConfig> = emptyList(),
    val corner: Corner = Corner.BOTTOM_RIGHT,
    val size: WindowSize = WindowSize.M,
    val streamQuality: StreamQuality = StreamQuality.LOW,
    val hideMode: HideMode = HideMode.NEVER,
    val audioMode: AudioMode = AudioMode.ON_EVENT,
    val soundDetection: Boolean = true,
    val soundSensitivity: Sensitivity = Sensitivity.MEDIUM,
    val motionDetection: Boolean = true,
    val motionSensitivity: Sensitivity = Sensitivity.MEDIUM,
    val showCameraName: Boolean = true,
    val showConnectionStatus: Boolean = true,
    val showSoundMeter: Boolean = true,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val crashReporting: Boolean = false,
)
