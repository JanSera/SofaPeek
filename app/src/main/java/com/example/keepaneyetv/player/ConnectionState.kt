package com.example.keepaneyetv.player

sealed interface ConnectionState {
    data object Connecting : ConnectionState

    data object Playing : ConnectionState

    /** [retryAtMs] is a SystemClock.elapsedRealtime() time, or null when no retry is scheduled. */
    data class Offline(
        val error: CameraError,
        val attempt: Int,
        val retryAtMs: Long?,
    ) : ConnectionState
}
