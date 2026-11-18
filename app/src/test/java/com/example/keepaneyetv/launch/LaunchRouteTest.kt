package com.example.keepaneyetv.launch

import com.example.keepaneyetv.camera.CameraConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class LaunchRouteTest {
    private val camera = CameraConfig(name = "Camera", mainUrl = "rtsp://192.0.2.10:554/main")

    @Test
    fun noPermissionGoesToOnboardingWhateverElse() {
        assertEquals(LaunchRoute.Onboarding, LaunchRoute.decide(false, null, true, false))
        assertEquals(LaunchRoute.Onboarding, LaunchRoute.decide(false, camera, true, false))
        assertEquals(LaunchRoute.Onboarding, LaunchRoute.decide(false, camera, false, true))
    }

    @Test
    fun noCameraGoesToCameraForm() {
        assertEquals(LaunchRoute.CameraForm, LaunchRoute.decide(true, null, true, false))
        assertEquals(LaunchRoute.CameraForm, LaunchRoute.decide(true, null, true, true))
    }

    @Test
    fun unreadablePasswordGoesToCameraForm() {
        assertEquals(LaunchRoute.CameraForm, LaunchRoute.decide(true, camera, false, false))
    }

    @Test
    fun runningServiceOpensQuickMenu() {
        assertEquals(LaunchRoute.QuickMenu, LaunchRoute.decide(true, camera, true, true))
    }

    @Test
    fun otherwiseServiceStarts() {
        assertEquals(LaunchRoute.StartService, LaunchRoute.decide(true, camera, true, false))
    }
}
