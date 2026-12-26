# Doomsday Launcher

A personal Android home screen launcher (Android 9+) with an animated emerald eclipse. Kotlin and Jetpack Compose.

## Install
1. Open the **Releases** page on your phone and download `DoomsdayLauncher.apk` from the newest **Doomsday Launcher** release.
2. Open it and allow your browser to install unknown apps when asked.
3. Press Home, choose **Doomsday Launcher**, then **Always**.

Every push to `main` that changes `doomsday-launcher/` builds a new APK and publishes it as a `doomsday-v*` release.

## Gestures
| Gesture | Action |
|---|---|
| Swipe up | App drawer |
| Long-press an app | Pin, icon style, app info, hide |
| Long-press empty space | Settings |
| Tap or drag empty space | Ripple |

`debug.keystore` is a throwaway debug key kept here so updates install over older builds. Do not use it for store releases.
