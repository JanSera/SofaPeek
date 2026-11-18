package com.example.keepaneyetv.camera

/** One known main/sub path pair. [sub] is null when the vendor lists no sub stream path. */
data class StreamPath(val vendor: String, val main: String, val sub: String?)

/**
 * Common RTSP stream paths, from docs/rtsp-paths.md only: vendor sources first, third-party after.
 * Each main path appears once; vendors that share a path share a row.
 */
object StreamPathCatalog {
    val paths: List<StreamPath> = listOf(
        // https://www.tp-link.com/us/support/faq/2680/
        // https://www.vigi.com/support/faq/3718/
        StreamPath("TP-Link Tapo, TP-Link VIGI", "/stream1", "/stream2"),
        // https://support.reolink.com/hc/en-us/articles/360007010473
        StreamPath("Reolink", "/Preview_01_main", "/Preview_01_sub"),
        // https://supportusa.hikvision.com/support/solutions/articles/17000129064-how-do-i-get-my-rtsp-stream-
        // https://help.annke.com/hc/en-us/articles/4406871916825
        // Arenti P2 (third-party, port 8554, no sub listed): https://www.ispyconnect.com/camera/arenti
        StreamPath("Hikvision, Annke, Arenti P2", "/Streaming/Channels/101", "/Streaming/Channels/102"),
        // https://dahuawiki.com/Remote_Access/RTSP_via_VLC
        // https://support.amcrest.com/hc/en-us/articles/4412609373709-Accessing-Amcrest-Products-Using-RTSP
        StreamPath("Dahua, Amcrest", "/cam/realmonitor?channel=1&subtype=0", "/cam/realmonitor?channel=1&subtype=1"),
        // https://www.foscam.com/faqs/view.html?id=81
        StreamPath("Foscam", "/videoMain", "/videoSub"),
        // https://community.ezvizlife.com/hc/en-us/articles/360034827754-How-to-configure-RTSP-stream-
        StreamPath("EZVIZ", "/ch1/main", null),
        // https://developer.axis.com/video-streaming-and-recording/video-streaming/reference/rtsp-endpoints/
        StreamPath("Axis", "/axis-media/media.amp", null),
        // Third-party: https://www.smartrtsp.com/cameras/uniview
        StreamPath("Uniview", "/unicast/c1/s0/live", "/unicast/c1/s1/live"),
        // Third-party: community forums (older Reolink form)
        StreamPath("Reolink (older)", "/h264Preview_01_main", "/h264Preview_01_sub"),
    )
}
