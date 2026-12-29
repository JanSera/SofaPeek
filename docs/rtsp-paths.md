# RTSP stream paths by vendor

Collected on 2026-11-17 for the "Find stream paths" button. Only rows with a source go into `camera/StreamPathCatalog.kt`. "fetched" = the page was read; "summary" = only a search summary was seen (re-check before relying on exact wording); "third-party" = not from the vendor.

## Vendor sources

| Vendor | Main path | Sub path | Port | Source | Type |
|---|---|---|---|---|---|
| TP-Link Tapo | `/stream1` | `/stream2` | 554 | https://www.tp-link.com/us/support/faq/2680/ | official, fetched |
| TP-Link VIGI (camera) | `/stream1` | `/stream2` | 554 | https://www.vigi.com/support/faq/3718/ | official, fetched |
| Reolink | `/Preview_01_main` | `/Preview_01_sub` | 554 | https://support.reolink.com/hc/en-us/articles/360007010473 | official, fetched |
| Hikvision | `/Streaming/Channels/101` | `/Streaming/Channels/102` | 554 | https://supportusa.hikvision.com/support/solutions/articles/17000129064-how-do-i-get-my-rtsp-stream- | official, fetched (page uses both `Channels` and `channels`) |
| Annke | `/Streaming/Channels/101` | `/Streaming/Channels/102` | 554 | https://help.annke.com/hc/en-us/articles/4406871916825 | official, summary |
| Dahua | `/cam/realmonitor?channel=1&subtype=0` | `/cam/realmonitor?channel=1&subtype=1` | 554 | https://dahuawiki.com/Remote_Access/RTSP_via_VLC | official wiki, fetched |
| Amcrest | same as Dahua | same as Dahua | 554 | https://support.amcrest.com/hc/en-us/articles/4412609373709-Accessing-Amcrest-Products-Using-RTSP | official, summary |
| Foscam | `/videoMain` | `/videoSub` | 88 (most), 554 (some) | https://www.foscam.com/faqs/view.html?id=81 | official, fetched |
| EZVIZ | `/ch1/main` | not found | 554 | https://community.ezvizlife.com/hc/en-us/articles/360034827754-How-to-configure-RTSP-stream- | official, summary |
| Axis | `/axis-media/media.amp` | none (query parameters) | 554 | https://developer.axis.com/video-streaming-and-recording/video-streaming/reference/rtsp-endpoints/ | official, fetched |

## Third-party only (tried after the vendor rows)

| Vendor | Main | Sub | Port | Source |
|---|---|---|---|---|
| Uniview | `/unicast/c1/s0/live` | `/unicast/c1/s1/live` | 554 | https://www.smartrtsp.com/cameras/uniview |
| Reolink (older forum form) | `/h264Preview_01_main` | `/h264Preview_01_sub` | 554 | community forums |
| Arenti P2 (not P2F) | `/Streaming/Channels/101` | not listed | 8554 | https://www.ispyconnect.com/camera/arenti (crowd-sourced) |

## Not found

Imou, Eufy, Wyze: no official RTSP path (the app shows the URL, or RTSP is model-specific). Arenti: no official RTSP or ONVIF page found; the P2F is not listed anywhere.

## Ports

554 for almost all. Exceptions: Foscam 88, Arenti P2 8554 (third-party). Probe the port in the form only; the "Find cameras" scan checks 554 and 8554.
