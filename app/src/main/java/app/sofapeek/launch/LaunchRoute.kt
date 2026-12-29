package app.sofapeek.launch

import app.sofapeek.camera.CameraConfig

/** Where the launcher goes. Plain Kotlin. */
enum class LaunchRoute {
    Onboarding,
    CameraForm,
    QuickMenu,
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
            serviceRunning -> QuickMenu
            else -> StartService
        }
    }
}
