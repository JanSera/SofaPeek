# SofaPeek

<img src="docs/images/banner.svg" alt="SofaPeek logo: the letters are the cushions of a sofa" width="480">

[![CI](https://github.com/JanSera/sofapeek/actions/workflows/ci.yml/badge.svg)](https://github.com/JanSera/sofapeek/actions/workflows/ci.yml)

See your camera in a small window over whatever is playing on your Android TV or Google TV, and get an alert when there is sound or motion.

The app plays an RTSP stream straight from a camera on your home network. No account, no cloud, no ads.

![Camera window in the corner over a show](docs/images/overlay.jpg)

> **Not a safety device.** This is a hobby project, not a certified baby monitor. Wi-Fi, the camera, the TV or the app can fail without warning. Do not rely on it as your only way to watch over a child.

## Features

- **Camera window over other apps**, in any corner and three sizes. The remote keeps controlling your show.
- **Sound and motion alerts.** The window gets a pulsing border and a badge. Each detector has three sensitivity levels.
- **Camera audio** muted, always on, or only during an alert. It plays along with your show and never pauses it.
- **Dot mode.** The window shrinks to a small dot and opens again on an alert.
- **Quick menu.** Open the app again while it runs to change size or corner, or to stop.
- **Automatic reconnect** with a clear offline state.
- **Camera setup on the TV**, with a network scan, a search for common stream paths and a connection test.
- **English and Czech.**

| Alert | Quick menu |
|---|---|
| ![Window with a pulsing border and a "Sound detected" badge](docs/images/alert.jpg) | ![Quick menu with size, corner, Settings and Stop](docs/images/quick-menu.jpg) |

<sub>Real screenshots of the app. The show and the nursery are AI-generated pictures.</sub>

## Requirements

- Android TV or Google TV with Android 9 or newer. Tested on one TV with Android 14 and on the Android TV emulator.
- A camera with an RTSP stream on the same network. Tested with H.264 and H.265 video and G.711 (PCMU) audio.

[Common RTSP paths by camera brand](docs/rtsp-paths.md)

## Install

There is no release yet. Build the app and install it with adb:

```
./gradlew installFossDebug
```

On the first start the app asks for the "Display over other apps" permission. Some TVs have no settings screen for it. In that case grant it with adb:

```
adb shell appops set app.sofapeek SYSTEM_ALERT_WINDOW allow
```

## Good to know

- Monitoring runs only while the TV is on. It stops when the TV goes to standby.
- Monitoring never runs hidden: the window or the dot is always on screen.
- Many TVs can decode only one large video at a time. If the camera's main stream fails next to a show, the app switches to the sub stream.
- If you get false alerts, lower the sensitivity in Settings.

## Privacy

- Video, audio and passwords stay on your network. The app sends no analytics or crash reports.
- The camera password is encrypted with a key from the Android Keystore and is never logged.
- RTSP video itself is not encrypted. Do not forward the camera's RTSP port to the internet, and consider blocking the camera's internet access in your router.

## Build

You need JDK 21 and the Android SDK.

```
./gradlew assembleFossDebug testFossDebugUnitTest lintFossDebug
```

Debug builds can prefill the camera form from `local.properties`, which git ignores:

```
dev.camera.url.main=rtsp://user:password@192.168.1.20:554/stream1
dev.camera.url.sub=rtsp://user:password@192.168.1.20:554/stream2
```

These addresses end up inside the debug APK, so never share a debug APK built with them.

There are two flavors, `foss` and `play`. They are the same for now; `play` is meant for the Google Play build.

## How it works

One foreground service owns the player, the overlay window and the detectors:

```
Camera (RTSP) --> CameraPlayer (Media3) --+-- video --> OverlayWindow
                                          +-- audio --> RmsAudioProcessor --> SoundDetector --+
                                          +-- frames -> FrameSampler -------> MotionDetector -+--> DetectionLoop --> border, audio, dot
```

- **Sound:** an audio processor measures the level of the decoded audio, even while it is muted.
- **Motion:** four times a second, a 64x36 copy of the picture is compared with the previous one.
- **Settings** use Jetpack DataStore, and the screens use Compose for TV.
- Detection, reconnect and address handling are plain Kotlin with an injected clock, so they are covered by JVM unit tests.

## License

[GNU General Public License v3.0](LICENSE). The bundled Inter font uses the [SIL Open Font License](docs/licenses/Inter-OFL.txt).
