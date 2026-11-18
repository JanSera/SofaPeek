package com.example.keepaneyetv.launch

import com.example.keepaneyetv.camera.CameraConfig

/** Where the launcher goes (plan 1.3). Plain Kotlin. */
enum class LaunchRoute {
    Onboarding,
    CameraForm,
    /** M4 replaces this with the quick menu. */
    StopService,
    StartService;

    companion object {
        fun decide(
            hasOverlayPermission: Boolean,
            camera: CameraConfig?,
            passwordOk: Boolean,
            serviceRunning: Boolean,
        ): LaunchRoute = when {
            !hasOverlayPermission -> Onboarding
            camera == null || !passwordOk -> CameraForm
            serviceRunning -> StopService
            else -> StartService
        }
    }
}
