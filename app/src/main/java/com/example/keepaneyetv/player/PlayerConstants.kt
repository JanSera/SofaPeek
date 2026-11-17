package com.example.keepaneyetv.player

object PlayerConstants {
    const val LOG_TAG = "KeepAnEye"

    // RTSP over TCP by default. M1 measures TCP vs UDP on the TV and decides.
    const val FORCE_RTP_TCP = true

    // DefaultLoadControl.Builder.setBufferDurationsMs(min, max, forPlayback, forPlaybackAfterRebuffer)
    const val MIN_BUFFER_MS = 500
    const val MAX_BUFFER_MS = 1000
    const val BUFFER_FOR_PLAYBACK_MS = 250
    const val BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS = 500
}
