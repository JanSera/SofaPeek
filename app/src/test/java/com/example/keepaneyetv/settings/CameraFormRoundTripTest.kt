package com.example.keepaneyetv.settings

import com.example.keepaneyetv.camera.CameraConfig
import com.example.keepaneyetv.camera.CameraUrls
import com.example.keepaneyetv.camera.RtspUrl
import com.example.keepaneyetv.camera.RtspUrlResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Form -> saved [CameraConfig] -> [CameraUrls.build], and back into the form. */
class CameraFormRoundTripTest {
    private val encrypt: (String) -> String = { "enc:$it" }
    private val decrypt: (String) -> String? = { it.removePrefix("enc:") }

    private fun details(
        mainPath: String = "/stream1",
        subPath: String = "/stream2",
        user: String = "admin",
        password: String = "secret",
    ) = CameraFormState(host = "192.168.1.20", mainPath = mainPath, subPath = subPath, user = user, password = password)

    private fun save(state: CameraFormState): CameraConfig = state.toCameraConfig(encrypt, "Camera")!!

    private fun reopen(config: CameraConfig) = CameraFormState.fromCameraConfig(config, decrypt)

    private fun parsed(url: String) = (RtspUrl.parse(url) as RtspUrlResult.Ok).url

    private fun play(config: CameraConfig, quality: StreamQuality = StreamQuality.HIGH) =
        CameraUrls.build(config, quality, decrypt) as CameraUrls.Urls

    @Test
    fun subWithOtherHostSurvivesReopenAndSave() {
        val saved = CameraConfig("Cam", "rtsp://192.168.1.20:554/main", "rtsp://192.168.1.21:554/sub", null, null)
        val form = reopen(saved)
        assertEquals(CameraFormMode.URL, form.mode)
        assertEquals(saved.mainUrl, form.mainUrl)
        assertEquals(saved.subUrl, form.subUrl)
        assertEquals(saved.subUrl, play(save(form), StreamQuality.LOW).primary)
    }

    @Test
    fun subWithOtherPortSurvivesReopenAndSave() {
        val saved = CameraConfig("Cam", "rtsp://192.168.1.20:554/main", "rtsp://192.168.1.20:8554/sub", "admin", "enc:pw")
        val form = reopen(saved)
        assertEquals(CameraFormMode.URL, form.mode)
        assertEquals(saved, save(form))
    }

    @Test
    fun switchToDetailsKeepsSubWithOtherHostOrPort() {
        for (sub in listOf("rtsp://192.168.1.21:554/sub", "rtsp://192.168.1.20:8554/sub")) {
            val form = CameraFormState(mode = CameraFormMode.URL, mainUrl = "rtsp://192.168.1.20:554/main", subUrl = sub)
            val switched = form.switchMode()
            assertEquals(CameraFormMode.URL, switched.mode)
            assertEquals(sub, switched.subUrl)
        }
    }

    @Test
    fun prefillWithOtherSubPortOpensInUrlMode() {
        val form = CameraFormState.fromUrls("rtsp://admin:pw@192.168.1.20/main", "rtsp://admin:pw@192.168.1.20:8554/sub")
        assertEquals(CameraFormMode.URL, form.mode)
        assertEquals("rtsp://192.168.1.20:8554/sub", form.subUrl)
    }

    @Test
    fun atSignInPathDoesNotChangeTheHost() {
        for (user in listOf("admin", "")) {
            val config = save(details(mainPath = "/live/a@b", subPath = "/c@d", user = user))
            val urls = play(config)
            for ((url, path) in listOf(urls.primary to "/live/a%40b", urls.fallback!! to "/c%40d")) {
                assertEquals("192.168.1.20", parsed(url).host)
                assertEquals(554, parsed(url).port)
                assertEquals(user.ifEmpty { null }, parsed(url).user)
                assertEquals(true, url.endsWith(path))
            }
            val form = reopen(config)
            assertEquals("192.168.1.20", form.host)
            assertEquals("/live/a@b", form.mainPath)
            assertEquals("/c@d", form.subPath)
        }
    }

    @Test
    fun atSignInPathSurvivesModeSwitches() {
        val url = details(mainPath = "/live/a@b", subPath = "").switchMode()
        assertEquals("rtsp://192.168.1.20:554/live/a%40b", url.mainUrl)
        val back = url.switchMode()
        assertEquals("192.168.1.20", back.host)
        assertEquals("/live/a@b", back.mainPath)
        assertEquals("admin", back.user)
    }

    @Test
    fun atSignInQueryIsLeftAsItIs() {
        val config = save(details(mainPath = "/live?mail=a@b", subPath = ""))
        assertEquals("rtsp://192.168.1.20:554/live?mail=a@b", config.mainUrl)
        assertEquals("/live?mail=a@b", reopen(config).mainPath)
    }

    @Test
    fun specialCharactersInUserAndPassword() {
        val config = save(details(user = "us er@home", password = "p@ss:w/r?d#% ž"))
        val url = parsed(play(config).primary)
        assertEquals("us er@home", url.user)
        assertEquals("p@ss:w/r?d#% ž", url.password)
        assertEquals("192.168.1.20", url.host)
        assertEquals("/stream1", url.path)
    }

    @Test
    fun noSubStream() {
        val config = save(details(subPath = ""))
        assertNull(config.subUrl)
        assertNull(play(config).fallback)
        assertEquals("main", play(config, StreamQuality.LOW).primaryLabel)
        val form = reopen(config)
        assertEquals(CameraFormMode.DETAILS, form.mode)
        assertEquals("", form.subPath)
    }
}
