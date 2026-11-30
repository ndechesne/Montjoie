# Montjoie

![Montjoie: GPS, altitude, compass, speed, sun & moon times. Offline. No ads. No tracking.](fastlane/metadata/android/en-US/images/featureGraphic.png)

An ad-free, tracker-free Android app that puts the data I use outdoors on one screen.
Everything works offline: sun and moon data is computed on the phone.

## Features (v0.1)

- **Position**: GPS coordinates in decimal degrees, degrees + decimal minutes, or
  degrees/minutes/seconds; accuracy, satellites used/in view, fix age.
  Copy, share (with an OpenStreetMap link) or open in a map app.
- **Altitude**: above mean sea level when the phone provides it (Android 14+ MSL
  altitude, or the GPS chip's NMEA GGA sentence); otherwise raw GPS ellipsoid
  height, clearly labelled.
- **Sun**: sunrise, sunset, civil dawn/dusk, solar noon, day length, countdown to the
  next sunrise/sunset, current azimuth/elevation. Handles midnight sun / polar night.
- **Moon**: phase (drawn, mirrored in the southern hemisphere), illumination, age,
  moonrise/moonset, current position, next full and new moon.
- **Settings**: metric (default) / imperial, coordinate format.

No Google Play Services: it uses the platform `LocationManager`, so it also runs on
de-Googled phones and could go on F-Droid as well as the Play Store.

## Screenshots

<p><img src="docs/demo.gif" width="300" alt="Animated demo: scrolling through position, altitude, compass, speed, sun and moon, then switching the language to French"></p>

<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="200" alt="Position and altitude">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="200" alt="Compass and speed">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="200" alt="Sun and moon">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="200" alt="Settings">
</p>

Position and altitude, compass and speed, sun and moon, settings. Shown in demo mode on the
Mont Blanc summit; see [Screenshots and demo mode](#screenshots-and-demo-mode).

## Stack

Kotlin, Jetpack Compose (Material 3, dynamic colour), DataStore for settings,
[commons-suncalc](https://shredzone.org/maven/commons-suncalc/) (Apache-2.0) for astronomy.
minSdk 26 (Android 8.0), target/compile SDK 36.

```
app/src/main/java/app/montjoie/
  MainActivity.kt, MainViewModel.kt
  astro/Astro.kt              sun & moon computations
  location/LocationTracker.kt GPS, satellites, MSL altitude
  location/Nmea.kt            NMEA GGA altitude parser
  format/Format.kt            units, coordinate formats, durations
  settings/                   DataStore-backed settings
  ui/                         Compose screens
```

## Building

```sh
export JAVA_HOME=$HOME/Android/toolchain/usr/lib/jvm/java-21-openjdk-arm64
./gradlew testDebugUnitTest assembleDebug     # -> app/build/outputs/apk/debug/app-debug.apk
```

### Installing on the phone

Enable *Developer options → USB debugging* on the phone, plug it in, then:

```sh
~/Android/toolchain/bin/adb install -r app/build/outputs/apk/debug/app-debug.apk
```

(or `./gradlew installDebug`, with `~/Android/toolchain/bin` on your `PATH`).
If `adb devices` shows the phone as `no permissions`, install the udev rules:
`sudo apt install android-udev-rules`.

### Toolchain notes (aarch64 Linux)

Google doesn't publish arm64 Linux builds of the Android build tools, so the
toolchain in `~/Android/toolchain` is assembled without root:

| Piece | Source |
|---|---|
| JDK 21 | Debian `openjdk-21-jdk-headless`, extracted |
| Android SDK | `~/Android/Sdk` via cmdline-tools 15641748 (newer ones need an x86 binary) |
| `bin/aapt2` | Google's x86_64 aapt2 **8.13.2** run under `qemu-x86_64` with Debian amd64 glibc |
| `bin/adb` | Debian's native arm64 `adb`, extracted |

`~/.gradle/gradle.properties` points Gradle at the JDK and the aapt2 wrapper. **When
bumping AGP**, download the matching aapt2 from
`https://dl.google.com/dl/android/maven2/com/android/tools/build/aapt2/<agp>-<build>/aapt2-<agp>-<build>-linux.jar`
into `~/Android/toolchain/aapt2-x86_64/`.

On an x86_64 machine or in Android Studio none of this is needed; just open the
project (remove the two lines from `~/.gradle/gradle.properties` if copied over).

## Screenshots and demo mode

Debug builds (`app.montjoie.debug`, shown as "Montjoie Dev") install alongside the release app.
Launched with the `demo` extra, they replace the GPS position with a fixed one on the Mont Blanc
summit (walking south-east) and show a matching compass heading, so screenshots never reveal
where you are. Sun and moon data are still computed for real. Release builds ignore the extra.

```sh
./gradlew installDebug
~/Android/toolchain/bin/adb shell am start -n app.montjoie.debug/app.montjoie.MainActivity --ez demo true
```

`tools/screenshots.sh` does the whole capture: it installs the debug build, takes four
screenshots in English and French, crops off the status and navigation bars, and writes them to
`fastlane/metadata/android/<locale>/images/phoneScreenshots/`.
`tools/demo_gif.sh` records the animated demo above (`docs/demo.gif`) the same way; it needs
`ffmpeg` and `gifsicle`.

## Publishing later

Before going to the Play Store: choose the final `applicationId` (currently
`app.montjoie`; it can't change after the first upload), create an upload keystore
and release signing config, and write a privacy policy (easy here: no data is collected).

## License

Copyright 2026 Nicolas Dechesne

Licensed under the [Apache License, Version 2.0](LICENSE).
