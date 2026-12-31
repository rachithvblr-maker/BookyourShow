# Doomsday Launcher

A personal Android home screen launcher (Android 9+) with an animated emerald eclipse. Kotlin and Jetpack Compose.

## Install
1. Open the **Releases** page on your phone and download `DoomsdayLauncher.apk` from the newest **Doomsday Launcher** release.
2. Open it and allow your browser to install unknown apps when asked.
3. Press Home, choose **Doomsday Launcher**, then **Always**.

Every push to `main` that changes `doomsday-launcher/` builds a new APK and publishes it as a `doomsday-v*` release.

## Live wallpaper
Long-press empty space, then tap **LIVE WALLPAPER**.

## Home apps
Press and hold empty space, then tap **Edit apps** to choose what sits on the orbit ring (up to 12) and in the dock (up to 5).
Settings also has **Set lock screen image**, which replaces your lock screen wallpaper.

## Charging animation
Plug in while on the home screen to see it. For the lock screen and other apps, open Settings and allow **Show over lock screen and apps**. **Use as screen saver** shows it while the phone idles on charge.

## Hotspot animation
Plays when the hotspot comes on. It needs **Show over lock screen and apps** allowed if the home screen is not in front.

## Wi-Fi animation and charging sound
Turning Wi-Fi on plays a "receiving" animation. The charging animation has a power-up sound, muted on silent or vibrate.

## Lock screen and boot sequence
Settings > "Set lock screen image" applies the eclipse-over-ruins art. A Doomsday start-up sequence plays on the first home screen after a restart. The phone's own boot logo is part of the system and cannot be changed by an app.

## Wallpapers
Long press the home screen, then WALLPAPERS. Pick separately for home and lock: Containment Core, Eclipse City, Colliding Worlds, Portal Vortex, Emerald Storm.

## Choices
20 wallpapers, set separately for home and lock screen. 16 charging animations (Settings > Choose charging animation). An intro sound (no speech) plays when the launcher starts, at most once every 30 minutes.

## Incursion timer
Settings > Set collision time and alert. The planets collide at that time only, with a full-screen alert and siren (no speech) from 2 minutes before.

## Gestures
| Gesture | Action |
|---|---|
| Swipe up | App drawer (can be remapped) |
| Swipe down | Spotlight search (can be remapped) |
| Swipe left or right across the ring | Spin the ring |
| Swipe left above or below the ring | Sacred Codex: vitals, switches, screen time, music |
| Swipe right above or below the ring | Notes, rituals, calculator, converter |
| Swipe up or down on the core | Change orbit (once you add orbits) |
| Hold the core, then release | Quick action |
| Triple tap empty space | Eclipse |
| Tap the clock 5 times | Hidden Chamber |
| Pinch / rotate with two fingers | Codex / switch realm (can be remapped) |
| Long-press an app | Radial menu |
| Long-press empty space | Edit apps, wallpaper, settings |

Settings > Customization Studio holds sliders, gestures, icon packs, orbits, Focus Mode and backup.

`debug.keystore` is a throwaway debug key kept here so updates install over older builds. Do not use it for store releases.

## Night curfew, sounds and wheel shapes
- From 6 PM to 8 AM the launcher stays in Moon Knight. Switch Realm returns at 8 AM.
- Each realm has its own wheel click, start-up sound and charging sound. Volumes and mutes are under Settings > Sound.
- Optional audio files: `res/raw/doomsday_theme.mp3`, `res/raw/egyptian_charge.mp3`.
- Wheel shapes: orbital ring, helix arc, eclipse radar (double tap the core, or Settings > Wheel).
