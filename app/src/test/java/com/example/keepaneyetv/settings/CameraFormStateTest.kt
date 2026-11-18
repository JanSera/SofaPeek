package com.example.keepaneyetv.settings

import com.example.keepaneyetv.camera.CameraConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraFormStateTest {
    private val encrypt: (String) -> String = { "enc($it)" }

    private fun details(
        host: String = "192.168.1.20",
        port: String = "554",
        mainPath: String = "/stream1",
        subPath: String = "/stream2",
        user: String = "admin",
        password: String = "secret",
    ) = CameraFormState(host = host, port = port, mainPath = mainPath, subPath = subPath, user = user, password = password)

    private fun url(main: String, sub: String = "") =
        CameraFormState(mode = CameraFormMode.URL, mainUrl = main, subUrl = sub)

    @Test
    fun validationMessages() {
        assertEquals(mapOf(FormField.HOST to FormError.MissingHost), details(host = " ").validate())
        assertEquals(mapOf(FormField.PORT to FormError.BadPort), details(port = "70000").validate())
        assertEquals(mapOf(FormField.PORT to FormError.BadPort), details(port = "").validate())
        assertEquals(mapOf(FormField.PORT to FormError.BadPort), details(port = "0").validate())
        assertEquals(mapOf(FormField.MAIN_URL to FormError.NotRtsp), url("http://192.168.1.20/x").validate())
        assertEquals(mapOf(FormField.MAIN_URL to FormError.MissingHost), url("rtsp:///x").validate())
        assertEquals(mapOf(FormField.MAIN_URL to FormError.BadPort), url("rtsp://h:99999/x").validate())
        assertEquals(mapOf(FormField.SUB_URL to FormError.NotRtsp), url("rtsp://h/x", "h/y").validate())
        assertTrue(details().validate().isEmpty())
        assertTrue(url("rtsp://h/x").validate().isEmpty())
    }

    @Test
    fun detailsToUrlAndBack() {
        val u = details().switchMode()
        assertEquals(CameraFormMode.URL, u.mode)
        assertEquals("rtsp://192.168.1.20:554/stream1", u.mainUrl)
        assertEquals("rtsp://192.168.1.20:554/stream2", u.subUrl)

        val d = u.update(FormField.MAIN_URL, "rtsp://10.0.0.5:8554/live").switchMode()
        assertEquals(CameraFormMode.DETAILS, d.mode)
        assertEquals("10.0.0.5", d.host)
        assertEquals("8554", d.port)
        assertEquals("/live", d.mainPath)
        assertEquals("/stream2", d.subPath)
    }

    @Test
    fun switchKeepsRawTextAndShowsErrorWhenUrlInvalid() {
        val s = url("rtsp://h:abc/x").switchMode()
        assertEquals(CameraFormMode.URL, s.mode)
        assertEquals("rtsp://h:abc/x", s.mainUrl)
        assertEquals(mapOf(FormField.MAIN_URL to FormError.BadPort), s.errors)
    }

    @Test
    fun switchWithEmptyFormChangesMode() {
        assertEquals(CameraFormMode.URL, CameraFormState().switchMode().mode)
        assertEquals(CameraFormMode.DETAILS, url("").switchMode().mode)
    }

    @Test
    fun urlWithUserInfoIsSplitIntoFields() {
        val s = url("rtsp://admin:p%40ss@192.168.1.20/stream1").splitUserInfo(FormField.MAIN_URL)
        assertEquals("rtsp://192.168.1.20:554/stream1", s.mainUrl)
        assertEquals("admin", s.user)
        assertEquals("p@ss", s.password)

        val config = url("rtsp://admin:pw@192.168.1.20/stream1").toCameraConfig(encrypt, "Camera")!!
        assertEquals("rtsp://192.168.1.20:554/stream1", config.mainUrl)
        assertEquals("admin", config.user)
        assertEquals("enc(pw)", config.encryptedPassword)
    }

    @Test
    fun subUrlUsesHostAndPortWithSubPath() {
        val config = details(port = "8554").toCameraConfig(encrypt, "Camera")!!
        assertEquals("rtsp://192.168.1.20:8554/stream1", config.mainUrl)
        assertEquals("rtsp://192.168.1.20:8554/stream2", config.subUrl)
    }

    @Test
    fun emptySubPathStoresNull() {
        assertNull(details(subPath = "").toCameraConfig(encrypt, "Camera")!!.subUrl)
        assertNull(details(subPath = "  ").toCameraConfig(encrypt, "Camera")!!.subUrl)
        assertNull(url("rtsp://h/x", "").toCameraConfig(encrypt, "Camera")!!.subUrl)
    }

    @Test
    fun blankNameBecomesDefault() {
        assertEquals("Camera", details().toCameraConfig(encrypt, "Camera")!!.name)
        assertEquals("Nursery", details().update(FormField.NAME, " Nursery ").toCameraConfig(encrypt, "Camera")!!.name)
    }

    @Test
    fun decryptFailureRequiresNewPassword() {
        val saved = CameraConfig("Nursery", "rtsp://192.168.1.20:554/stream1", null, "admin", "blob")
        val s = CameraFormState.fromCameraConfig(saved) { null }
        assertTrue(s.reEnterPassword)
        assertFalse(s.hasKeptPassword)
        assertEquals(mapOf(FormField.PASSWORD to FormError.PasswordRequired), s.validate())
        assertNull(s.toCameraConfig(encrypt, "Camera"))
        val fixed = s.update(FormField.PASSWORD, "new")
        assertTrue(fixed.validate().isEmpty())
        assertEquals("enc(new)", fixed.toCameraConfig(encrypt, "Camera")!!.encryptedPassword)
    }

    @Test
    fun passwordKeptWhenFieldEmpty() {
        val saved = CameraConfig("Nursery", "rtsp://192.168.1.20:554/stream1", "rtsp://192.168.1.20:554/stream2", "admin", "blob")
        val s = CameraFormState.fromCameraConfig(saved) { "secret" }
        assertEquals("", s.password)
        assertEquals("192.168.1.20", s.host)
        assertEquals("/stream2", s.subPath)
        assertTrue(s.hasKeptPassword)
        assertEquals("blob", s.toCameraConfig({ error("must not encrypt") }, "Camera")!!.encryptedPassword)
        assertEquals("secret", s.connectionUrls()!!.first.password)
    }

    @Test
    fun findPathNeedsAddressUserAndPassword() {
        assertTrue(details(mainPath = "", subPath = "").findPathErrors().isEmpty())
        assertEquals(
            mapOf(
                FormField.HOST to FormError.MissingHost,
                FormField.PORT to FormError.BadPort,
                FormField.USER to FormError.Required,
                FormField.PASSWORD to FormError.Required,
            ),
            details(host = "", port = "0", user = " ", password = "").findPathErrors(),
        )
    }

    @Test
    fun findPathAcceptsKeptPassword() {
        val saved = CameraConfig("Nursery", "rtsp://192.168.1.20:554/stream1", null, "admin", "blob")
        assertTrue(CameraFormState.fromCameraConfig(saved) { "secret" }.findPathErrors().isEmpty())
        val unreadable = CameraFormState.fromCameraConfig(saved) { null }
        assertEquals(mapOf(FormField.PASSWORD to FormError.Required), unreadable.findPathErrors())
    }

    @Test
    fun prefillFromUrlsPutsPasswordOnlyInPasswordField() {
        val s = CameraFormState.fromUrls("rtsp://admin:pw@192.168.1.20:554/stream1", "rtsp://admin:pw@192.168.1.20:554/stream2")
        assertEquals("192.168.1.20", s.host)
        assertEquals("/stream1", s.mainPath)
        assertEquals("/stream2", s.subPath)
        assertEquals("pw", s.password)
        assertFalse(s.mainUrl.contains("@"))
        assertFalse(s.subUrl.contains("@"))
        assertFalse(s.toString().contains("pw"))
    }
}
