package com.example.keepaneyetv.settings

import androidx.datastore.core.CorruptionException
import com.example.keepaneyetv.camera.CameraConfig
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class SettingsSerializerTest {
    private fun read(json: String): AppSettings = runBlocking {
        SettingsSerializer.readFrom(ByteArrayInputStream(json.toByteArray()))
    }

    @Test
    fun defaultsMatchSpec() {
        val s = AppSettings()
        assertTrue(s.cameras.isEmpty())
        assertEquals(Corner.BOTTOM_RIGHT, s.corner)
        assertEquals(WindowSize.M, s.size)
        assertEquals(StreamQuality.LOW, s.streamQuality)
        assertEquals(HideMode.NEVER, s.hideMode)
        assertEquals(AudioMode.ON_EVENT, s.audioMode)
        assertTrue(s.soundDetection)
        assertEquals(Sensitivity.MEDIUM, s.soundSensitivity)
        assertTrue(s.motionDetection)
        assertEquals(Sensitivity.MEDIUM, s.motionSensitivity)
        assertTrue(s.showCameraName)
        assertTrue(s.showConnectionStatus)
        assertTrue(s.showSoundMeter)
        assertEquals(AppLanguage.SYSTEM, s.language)
        assertFalse(s.crashReporting)
    }

    @Test
    fun roundTripWithNonDefaults() {
        val s = AppSettings(
            cameras = listOf(CameraConfig("Door", "rtsp://h:554/a", "rtsp://h:554/b", "admin", "blob")),
            corner = Corner.TOP_LEFT,
            size = WindowSize.L,
            streamQuality = StreamQuality.HIGH,
            hideMode = HideMode.DOT,
            audioMode = AudioMode.MUTED,
            soundDetection = false,
            soundSensitivity = Sensitivity.HIGH,
            motionDetection = false,
            motionSensitivity = Sensitivity.LOW,
            showCameraName = false,
            showConnectionStatus = false,
            showSoundMeter = false,
            language = AppLanguage.CS,
            crashReporting = true,
        )
        val out = ByteArrayOutputStream()
        runBlocking { SettingsSerializer.writeTo(s, out) }
        assertEquals(s, read(out.toString()))
    }

    @Test
    fun emptyObjectLoadsDefaults() = assertEquals(AppSettings(), read("{}"))

    @Test
    fun unknownKeyAndUnknownEnumValueUseDefaults() {
        val s = read("""{"future":1,"corner":"MIDDLE","size":"L"}""")
        assertEquals(Corner.BOTTOM_RIGHT, s.corner)
        assertEquals(WindowSize.L, s.size)
    }

    @Test
    fun oldJsonWithoutNewFieldsLoads() {
        val s = read("""{"corner":"TOP_RIGHT","language":"EN"}""")
        assertEquals(Corner.TOP_RIGHT, s.corner)
        assertEquals(AppLanguage.EN, s.language)
        assertTrue(s.cameras.isEmpty())
        assertFalse(s.crashReporting)
    }

    @Test
    fun invalidJsonThrowsCorruption() {
        try {
            read("not json {")
            fail("expected CorruptionException")
        } catch (e: CorruptionException) {
            // expected
        }
    }

    @Test
    fun cameraToStringHidesPassword() {
        val c = CameraConfig("Door", "rtsp://h:554/a", encryptedPassword = "SECRETBLOB")
        assertFalse(c.toString().contains("SECRETBLOB"))
    }
}
