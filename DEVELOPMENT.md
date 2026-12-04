# Developing Montjoie

## Stack

Kotlin, Jetpack Compose (Material 3, dynamic colour), DataStore for settings, AppCompat for the
in-app language, and [commons-suncalc](https://shredzone.org/maven/commons-suncalc/) (Apache-2.0)
for astronomy. No Google Play Services: location comes from the platform `LocationManager`.
minSdk 26 (Android 8.0), target/compile SDK 36.

Design principles: everything works offline (the app has no `INTERNET` permission), no ads,
analytics or tracking, metric by default.

## Code layout

```
app/src/main/java/app/montjoie/
  MainActivity.kt, MainViewModel.kt
  astro/Astro.kt                 sun & moon computations
  compass/                       heading math, rotation-vector sensor
  format/Format.kt               units, coordinate formats, durations, localized symbols
  location/LocationTracker.kt    GPS, satellites, MSL altitude, speed
  location/Nmea.kt               NMEA GGA altitude parser
  location/DemoMode.kt           debug-only fake position for screenshots
  settings/                      DataStore settings, in-app language
  ui/                            Compose screens and widgets
app/src/main/res/values*/        strings (English, French)
app/src/test/                    JVM unit tests
fastlane/metadata/android/       store listing texts, graphics, screenshots
docs/                            GitHub Pages site (privacy policy, demo GIF)
tools/                           store graphics, screenshot and demo GIF scripts
```

## Building

With Android Studio, open the project and run it. From the command line you need JDK 17 or later
and the Android SDK (set `sdk.dir` in `local.properties` or `ANDROID_HOME`):

```sh
./gradlew testDebugUnitTest assembleDebug   # -> app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug                      # install on a connected phone
```

Debug builds use the application ID `app.montjoie.debug` and the launcher label "Montjoie Dev",
so they install alongside the release app.

To install on a phone, enable *Developer options → USB debugging* and plug it in. On Linux, if
`adb devices` shows `no permissions`, install the udev rules (`sudo apt install android-udev-rules`).

### Building on aarch64 Linux

Google doesn't publish arm64 Linux builds of the Android build tools. The maintainer's setup
assembles a toolchain in `~/Android/toolchain` without root:

| Piece | Source |
|---|---|
| JDK 21 | Debian `openjdk-21-jdk-headless`, extracted |
| Android SDK | `~/Android/Sdk` via cmdline-tools 15641748 (newer ones need an x86 binary) |
| `bin/aapt2` | Google's x86_64 aapt2 **8.13.2** run under `qemu-x86_64` with Debian amd64 glibc |
| `bin/adb` | Debian's native arm64 `adb`, extracted |
| `bin/ffmpeg`, `bin/gifsicle` | Debian packages, extracted (only for `tools/demo_gif.sh`) |

`~/.gradle/gradle.properties` points Gradle at the JDK (`org.gradle.java.home`) and the aapt2
wrapper (`android.aapt2FromMavenOverride`). The `gradlew` launcher itself still needs
`JAVA_HOME`:

```sh
export JAVA_HOME=$HOME/Android/toolchain/usr/lib/jvm/java-21-openjdk-arm64
```

**When bumping AGP**, download the matching aapt2 from
`https://dl.google.com/dl/android/maven2/com/android/tools/build/aapt2/<agp>-<build>/aapt2-<agp>-<build>-linux.jar`
into `~/Android/toolchain/aapt2-x86_64/`.

## Tests

`./gradlew testDebugUnitTest` runs the JVM unit tests: formatting, NMEA parsing, heading math,
sun and moon results against almanac values, and `StoreListingTest`, which checks that the About
text in each language matches the store short description.

## Translations

The app is in English (`res/values/`) and French (`res/values-fr/`). To add a language `xx`:

1. Add `app/src/main/res/values-xx/strings.xml` with every string translated.
2. Add the locale to `res/xml/locales_config.xml` and to `AppLanguage.SUPPORTED`.
3. If the language abbreviates compass points, days or knots differently, add its symbols in
   `Format.kt` (see the French ones) with tests.
4. Add the store listing under `fastlane/metadata/android/<locale>/`; the About text
   (`about_body`) must equal its `short_description.txt`.
5. Regenerate screenshots (below), adding the locale to `tools/screenshots.sh`.

## Screenshots and demo mode

Launched with the `demo` extra, debug builds replace the GPS position with a fixed one on the
Mont Blanc summit (walking south-east), show a swaying compass heading and a fixed saved spot (the
Goûter hut), so screenshots never reveal where you are. The clock starts at 14:30 today, so the
sun is up and screenshots look the same whenever they're taken; sun and moon data are computed for
real for that place and time. Release builds ignore the extra.

```sh
./gradlew installDebug
adb shell am start -n app.montjoie.debug/app.montjoie.MainActivity --ez demo true
```

With the phone unlocked and connected:

- `tools/screenshots.sh` captures five screenshots per language into
  `fastlane/metadata/android/<locale>/images/phoneScreenshots/`, cropping off the status and
  navigation bars (they show the real clock and notifications, and would break Play's 2:1 limit).
  It finds each card by its title on screen, so it keeps working when cards change size.
- `tools/demo_gif.sh` records the animated demo `docs/demo.gif` (needs `ffmpeg` and `gifsicle`).
- `tools/store_graphics.py` renders the store icon and feature graphics (needs pycairo).

The scripts use `~/Android/toolchain/bin/adb` by default; set `ADB` (and `FFMPEG`, `GIFSICLE`) to
use other binaries.

## Release signing

Release builds are signed when these Gradle properties are set, typically in
`~/.gradle/gradle.properties` so the keystore and passwords stay out of the repository:

```properties
montjoie.release.storeFile=/path/to/montjoie-release.jks
montjoie.release.storePassword=...
montjoie.release.keyAlias=montjoie
montjoie.release.keyPassword=...
```

Without them, release builds are produced unsigned. The keystore is the Play upload key: keep a
backup of it and its password.

## Releasing

1. Bump `versionCode` (and `versionName` if needed) in `app/build.gradle.kts`.
2. Add release notes as `fastlane/metadata/android/<locale>/changelogs/<versionCode>.txt` for
   each language (500 characters max).
3. Regenerate screenshots and the demo GIF if the UI changed.
4. `./gradlew testDebugUnitTest bundleRelease` and upload
   `app/build/outputs/bundle/release/app-release.aab` to the Play Console.

## Feature ideas

Candidates for future versions, roughly in order of interest. They should all keep the app
offline, private and free of Google Play Services (see [CONTRIBUTING.md](CONTRIBUTING.md)).

**Next up**
- **Emergency screen**: coordinates in very large text, in the format rescuers ask for (degrees
  or UTM), a tap to call 112, and *Send by SMS*, which works without a data connection.
- **Barometer**: smoother altitude than GPS alone, and a pressure trend warning of incoming bad
  weather, on phones with a pressure sensor.

**Outdoors and navigation**
- **Several saved spots, with names** ("Car", "Hut", "Mooring"), each shareable as coordinates.
- **Follow a bearing**: set a course to hold, and the compass shows how far off it you are.
- **Slope meter**: measure the slope angle, for avalanche terrain when ski touring.
- **Daylight warning**: optional notification such as "Sunset in 1 hour, last light at 17:23".
- **Plan another date or place**: sun and moon times for a future trip.
- **Nearby summits**: names, elevations, distances and directions of the peaks around you, shown
  on the compass rose and as a list, to name the summit you're looking at. Data from
  OpenStreetMap (`natural=peak`, ODbL, needs "© OpenStreetMap contributors" credit) or GeoNames
  (feature code `PK`, CC BY 4.0). The whole world is roughly 10–40 MB, so keep only named
  peaks with an elevation, or bundle regions.
  - *Which ones to show*: peaks within a set distance (30–50 km, maybe a setting); drop minor
    bumps using each peak's isolation (distance to the nearest higher peak, computed when
    preparing the data); rank by angle above the horizon (corrected for Earth's curvature and
    refraction); keep one label per 10–15° sector so they don't overlap.
  - *Visibility without terrain data*: a farther peak that appears lower than a nearer one in
    almost the same direction is probably hidden. Ridges and valley walls aren't in the peak
    list, so present markers as "in this direction", not "visible".
  - *Real visibility (later)*: sample terrain heights along the line of sight to each
    candidate, every ~100 m. Needs a terrain elevation model: SRTM or Copernicus 90 m
    (~1–3 MB per 1°×1° tile, the Alps ≈ 20–60 MB) or GMTED2010 250 m (the Alps ≈ a few MB).
    Too big for the world, so one bundled region, a user-imported file, or separate data packs.

**Sky and night**
- **Red night mode**: red-on-black display that preserves night vision.
- **Golden hour and blue hour** times in the Sun card, for photographers.
- **Stargazing window**: when the sky is truly dark tonight (sun below −18° and moon down).
- **Night sky view**: point the phone at the sky to name stars, planets, constellations and deep
  sky objects, using the compass's rotation sensor (best with red night mode). Data, all small:
  Yale Bright Star Catalogue (9,110 naked-eye stars, public domain), IAU star names,
  constellation lines and Milky Way outline from d3-celestial (BSD), Messier and OpenNGC
  (CC BY-SA) objects. Planet positions are computed, e.g. with Astronomy Engine's Kotlin version
  (MIT). Satellites, the ISS and comets need fresh orbital data, so they can't work offline.

**Convenience**
- **Home screen widget**: sunrise, sunset and moon phase at a glance.
- **Light/dark theme choice** instead of always following the phone.
- **Trip computer**: distance, elevation gain and maximum speed since Start, maybe GPX export.
- **Wear OS app**: compass, saved-spot arrow and sun times on the wrist.

**Distribution**
- **F-Droid**: the app has no proprietary dependencies, so it qualifies.

**Not planned**
- **Tides**: they need per-port data, against the offline, data-free design.
- **Maps**: a different app; the *Map* buttons hand off to the user's map app.

Bundled data under a license that needs credit (ODbL, CC BY, CC BY-SA) must be credited in the
app and the README; the data files stay separate from the Apache-2.0 code.
