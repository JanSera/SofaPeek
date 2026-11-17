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

    // No new video frame for this long while playing counts as a failure.
    const val STALL_TIMEOUT_MS = 5_000L
    // Until the first frame after the first rendered frame: above the camera's 15 s GOP.
    const val FIRST_FRAME_GRACE_MS = 20_000L
    const val STALL_CHECK_INTERVAL_MS = 1_000L

    // Connecting with no first frame for this long counts as a failure.
    // The emulator needed 10-13 s to the first frame. Tune at the M2 gate.
    const val CONNECT_TIMEOUT_MS = 20_000L

    // Lag diagnostics after the first frame: bufferedPosition - currentPosition.
    const val LAG_LOG_INTERVAL_MS = 5_000L

    // Catch up to live after start: play at CATCH_UP_SPEED until the lag is under
    // LIVE_TARGET_LAG_MS; start again only above LIVE_RESUME_LAG_MS.
    const val LIVE_TARGET_LAG_MS = 800L
    const val LIVE_RESUME_LAG_MS = 2_000L
    const val CATCH_UP_SPEED = 2f
    const val CATCH_UP_CHECK_MS = 200L

    // Jump to the first keyframe only when it is more than this far ahead of the position.
    const val KEYFRAME_JUMP_MIN_MS = 800L
}
