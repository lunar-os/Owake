<div align="center">
  <img src="assets/icon.png" width="108" alt="Owake app icon" />
  <h1>Owake</h1>
  <p>A minimal, offline Android alarm app styled after ColorOS 17 that makes you scan a QR code, scan an item, or make your bed to turn it off.</p>
  <p>
    <a href="https://github.com/lunar-os/Owake/releases">Releases</a> ·
    <a href="#screenshots">Screenshots</a> ·
    <a href="#features">Features</a> ·
    <a href="#under-the-hood">Under the hood</a> ·
    <a href="#building">Building</a>
  </p>
</div>

## Screenshots

<p align="center">
  <img src="assets/screenshots-overview.png" alt="Owake dark mode screens: Alarms, Edit Alarm, Missions, and Settings with App Icon picker" width="100%" />
</p>

<p align="center">
  <img src="assets/screenshots-themes.png" alt="Owake Dark Mode and Light Mode comparison" width="88%" />
</p>

## Features

- **Wake-up missions:** Turn alarms off by scanning a saved QR/barcode, scanning a household object, or taking a photo of your made bed.
- **Mission randomizer:** Pick more than one mission on an alarm and Owake picks one at random when it rings.
- **100% local & offline:** Once you download the on-device vision model (`FastVLM-0.5B`) inside the app, everything runs on your phone with no cloud APIs, accounts, or ads.
- **Quiet while checking:** As soon as you snap a photo, the alarm ducks while the model verifies it so it isn't blaring in your face while it thinks.
- **Alarm controls:** Gradual volume ramp, configurable snooze, flashlight toggle in the camera screen, blocked hardware volume keys while ringing, and an optional math failsafe.
- **ColorOS 17 look & feel:** Light and dark themes, system wallpaper or custom accent colors, frosted glass surfaces, elastic card feedback, and a visual effects toggle (`Full / Reduced / Off`).
- **Switchable app icons:** 8 built-in icons in Settings (4 light and 4 dark variants).

## Inspiration

I wanted an alarm app like Wayk that actually forces you to get up and make your bed or scan something around the room, except completely free and running locally on the phone.

The UI takes direct inspiration from OPPO's ColorOS 17 system apps — mainly Clock, Settings, Photos, OSee (for the camera mission screen and icon proportions), and Mind Pilot (for the glassy icon palette). It focuses purely on alarms and keeps controls easy to reach near the bottom of the screen. The ColorOS components are powered by [ItosEO/COUI-Kit](https://github.com/ItosEO/COUI-Kit), and [syedarhamraza/one-dialer](https://github.com/syedarhamraza/one-dialer) was also a helpful reference.

## Under the hood

- **UI:** Kotlin + Jetpack Compose with [COUI-Kit](https://github.com/ItosEO/COUI-Kit) (`17.0.1`), using flat frosted blur, subtle vertical contour highlights, and the system One Sans font on OPPO/OnePlus devices.
- **On-device vision & QR:** CameraX for live capture, bundled ML Kit Barcode Scanning for QR/barcodes, and [LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM) running `FastVLM-0.5B` locally for `Scan item` and `Make bed`. The model stays unloaded until a vision alarm actually starts ringing, pre-warms in the background while it rings, and closes immediately once dismissed so it doesn't sit in RAM.
- **Reliable alarms:** Schedules through `AlarmManager.setAlarmClock` with a foreground service (`USAGE_ALARM`), a full-screen lock-screen ringing activity, and a receiver that reschedules enabled alarms after reboots or time changes.
- **Local persistence:** Room + Jetpack DataStore.
- **Icon switching:** Standard Android `activity-alias` entries for the 8 adaptive icons plus a monochrome vector layer for themed icons.

## Building

### Requirements

- JDK 21
- Android SDK with `compileSdk 37` (`minSdk 31`, `arm64-v8a`)

### Build & install

```bash
git clone https://github.com/lunar-os/Owake.git
cd Owake
./gradlew assembleRelease
```

The built APK will be at `app/build/outputs/apk/release/app-release.apk`. To install it over ADB (and AOT-compile for smooth scrolling):

```bash
adb install -r -g app/build/outputs/apk/release/app-release.apk
adb shell cmd package compile -m speed -f com.owake.alarm
```

## Star History

<a href="https://www.star-history.com/#lunar-os/Owake&Date">
 <picture>
   <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/svg?repos=lunar-os/Owake&type=Date&theme=dark" />
   <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/svg?repos=lunar-os/Owake&type=Date" />
   <img alt="Star History Chart" src="https://api.star-history.com/svg?repos=lunar-os/Owake&type=Date" />
 </picture>
</a>
