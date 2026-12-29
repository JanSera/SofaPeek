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

        val d = u.update(FormField.MAIN_URL, "rtsp://10.0.0.5:8554/live")
            .update(FormField.SUB_URL, "rtsp://10.0.0.5:8554/stream2")
            .switchMode()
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
    fun invalidUrlWithQuestionMarkInPasswordIsSplitOnLastAt() {
        val s = url("rtsp://admin:pa?ss@host/live").splitUserInfo(FormField.MAIN_URL)
        assertEquals("rtsp://host:554/live", s.mainUrl)
        assertEquals("admin", s.user)
        assertEquals("pa?ss", s.password)
        assertFalse(CameraFormState.maskUserInfo(s.mainUrl).contains("•"))
        // Not split: shown masked.
        assertEquals("rtsp://•••@host/live", CameraFormState.maskUserInfo("rtsp://admin:pa?ss@host/live"))
    }

    @Test
    fun emptyUserIsNotSplitAndShownMasked() {
        val s = url("rtsp://:secret@host/x").splitUserInfo(FormField.MAIN_URL)
        assertEquals("rtsp://:secret@host/x", s.mainUrl)
        assertEquals("", s.user)
        assertEquals("", s.password)
        assertEquals("rtsp://•••@host/x", CameraFormState.maskUserInfo(s.mainUrl))
        // Invalid URL with an empty user: not split either.
        val bad = url("rtsp://:se?cret@host:99999/x").splitUserInfo(FormField.MAIN_URL)
        assertEquals("rtsp://:se?cret@host:99999/x", bad.mainUrl)
        assertEquals("rtsp://•••@host:99999/x", CameraFormState.maskUserInfo(bad.mainUrl))
    }

    @Test
    fun ambiguousInvalidUrlIsNotSplit() {
        // The `@` may be in the path: no split, the text stays and is shown masked.
        val s = url("rtsp://host:abc/x?u=a@b").splitUserInfo(FormField.MAIN_URL)
        assertEquals("rtsp://host:abc/x?u=a@b", s.mainUrl)
        assertEquals("", s.user)
        assertEquals("rtsp://•••@b", CameraFormState.maskUserInfo(s.mainUrl))
    }

    @Test
    fun maskLeavesUrlsWithoutUserInfo() {
        assertEquals("rtsp://h:554/x", CameraFormState.maskUserInfo("rtsp://h:554/x"))
        // A valid URL with `@` in the query has no user info.
        assertEquals("rtsp://h/x?a@b", CameraFormState.maskUserInfo("rtsp://h/x?a@b"))
        assertEquals("", CameraFormState.maskUserInfo(""))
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
    fun switchToDetailsIsPossibleUnlessSubHasItsOwnAddress() {
        assertTrue(url("rtsp://cam/x", "rtsp://CAM:554/y").canSwitchToDetails)
        assertTrue(url("rtsp://cam/x").canSwitchToDetails)
        assertTrue(url("rtsp://cam:abc/x", "rtsp://other/y").canSwitchToDetails)
        assertFalse(url("rtsp://cam/x", "rtsp://other/y").canSwitchToDetails)
        assertFalse(url("rtsp://cam/x", "rtsp://cam:8554/y").canSwitchToDetails)
    }

    @Test
    fun savedValuesRestoreWithoutThePassword() {
        val typed = details(password = "typed-pw").update(FormField.NAME, "Nursery")
        assertFalse(typed.toSaved().any { it != null && "typed-pw" in it })
        val back = CameraFormState().restored(typed.toSaved())
        assertEquals(typed.copy(password = ""), back)

        val urls = url("rtsp://h:554/x", "rtsp://other:8554/y").update(FormField.USER, "admin")
        assertEquals(urls, CameraFormState().restored(urls.toSaved()))
    }

    @Test
    fun keptPasswordComesFromTheInitialStateNotFromSavedValues() {
        val config = CameraConfig("Nursery", "rtsp://192.168.1.20:554/stream1", null, "admin", "blob")
        val initial = CameraFormState.fromCameraConfig(config) { "kept-pw" }
        val saved = initial.update(FormField.MAIN_PATH, "/other").toSaved()
        assertFalse(saved.any { it != null && ("kept-pw" in it || "blob" in it) })
        val back = initial.restored(saved)
        assertEquals("/other", back.mainPath)
        assertEquals("kept-pw", back.keptPassword)
        assertEquals("blob", back.keptEncryptedPassword)
    }

    @Test
    fun textThatCouldHoldAPasswordIsNotSaved() {
        val texts = listOf(
            "rtsp://admin:s3cret@host/live",
            "rtsp://admin:pa?s3cret@host/live",
            // Not valid yet, as while typing.
            "rtsp://admin:s3cret",
        )
        for (text in texts) {
            val saved = url(text, text).toSaved()
            assertFalse(saved.any { it != null && "s3cret" in it })
            assertEquals("", CameraFormState().restored(saved).mainUrl)
        }
        val pasted = details(host = "admin:s3cret@host", mainPath = "rtsp://a:s3cret@h/x", subPath = "/a@b")
        val saved = pasted.toSaved()
        assertFalse(saved.any { it != null && "s3cret" in it })
        assertEquals("/a@b", CameraFormState().restored(saved).subPath)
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
