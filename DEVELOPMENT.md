# Developing Montjoie

## Stack

Kotlin, Jetpack Compose (Material 3, dynamic colour), DataStore for settings, AppCompat for the
in-app language, and kotlinx-datetime for times in the logic, so it doesn't depend on `java.time`.
Sun and moon times come from `astro/SunCalc.kt`, a plain Kotlin port of
[commons-suncalc](https://shredzone.org/maven/commons-suncalc/) (Apache-2.0, © Richard Körber).
No Google Play Services: location comes from the platform `LocationManager`.
minSdk 26 (Android 8.0), target/compile SDK 36.

Design principles: everything works offline (the app has no `INTERNET` permission), no ads,
analytics or tracking, metric by default.

## Code layout

```
shared/                          the logic, in common Kotlin (Kotlin Multiplatform)
  src/commonMain/kotlin/app/montjoie/
    astro/                       sun & moon (Astro.kt, SunCalc.kt)
    compass/Heading.kt           heading math
    format/                      units, coordinates, UTM/MGRS, durations, numbers
    location/Nmea.kt             NMEA GGA altitude parser
    nav/                         distances, summit tiles and selection
    sky/                         stars, planets, Milky Way, sky map and pointing view layout
  src/jvmMain/                   JVM/Android parts: number symbols, zlib
  src/jvmTest/                   unit tests of the logic
wear/src/main/java/app/montjoie/wear/  the Wear OS app (compass with the summits around)
app/src/main/java/app/montjoie/  the Android app
  MainActivity.kt, MainViewModel.kt
  compass/                       rotation-vector sensor
  location/LocationTracker.kt    GPS, satellites, MSL altitude, speed
  location/DemoMode.kt           debug-only fake position for screenshots
  nav/                           saved spot, Latin spelling of names
  settings/                      DataStore settings, in-app language
  ui/                            Compose screens and widgets
app/src/main/assets/             star catalogue, summits
app/src/main/res/values*/        strings (English, French)
app/src/test/                    store listing and device information tests
fastlane/metadata/android/       store listing texts, graphics, screenshots
docs/                            GitHub Pages site (home pages, privacy policy, demo GIFs)
tools/                           data builders, store graphics, screenshot and GIF scripts
```

## Building

With Android Studio, open the project and run it. From the command line you need JDK 17 or later
and the Android SDK (set `sdk.dir` in `local.properties` or `ANDROID_HOME`):

```sh
./gradlew testDebugUnitTest assembleDebug   # -> app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug                      # install on a connected phone
```

The watch app is the `wear` module (`./gradlew :wear:assembleDebug`, minSdk 30). It is standalone,
reads the phone app's `peaks.bin` from `app/src/main/assets/` and uses the shared module for the
summits and the heading, with Wear Compose for the screen. A tap on it shows more or fewer
summits. Wear Compose 1.5.x is the last line that builds with AGP 8.13 and compileSdk 36. It has
the same application ID as the phone app, with a version code 1000 higher.

To try it on a Wear OS watch, turn on *Developer options → ADB debugging* and *Debug over Wi-Fi*
on the watch, then:

```sh
adb pair <ip>:<pairing port>            # with the code the watch shows
adb connect <ip>:<port>
adb -s <ip>:<port> install wear/build/outputs/apk/debug/wear-debug.apk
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

`./gradlew testDebugUnitTest` runs the JVM unit tests: the shared module's (formatting, NMEA
parsing, heading math, sun and moon results against almanac values, summits, the sky) and the
app's, such as `StoreListingTest`, which checks that the About text in each language matches the
store short description. It also compiles the shared module for JavaScript, which fails if common
code uses a JVM API (`java.*`, `String.format`, `Math`).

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
real for that place and time. Night mode has its own clock, starting at 22:30 today, so its sky
is dark. Release builds ignore the extra.

```sh
./gradlew installDebug
adb shell am start -n app.montjoie.debug/app.montjoie.MainActivity --ez demo true
```

With the phone unlocked and connected:

- `tools/screenshots.sh` captures eight screenshots per language into
  `fastlane/metadata/android/<locale>/images/phoneScreenshots/`, cropping off the status and
  navigation bars (they show the real clock and notifications, and would break Play's 2:1 limit).
  It finds each card by its title on screen, so it keeps working when cards change size.
- `tools/demo_gif.sh` records the animated demos `docs/demo-day.gif` and `docs/demo-night.gif`
  (needs `ffmpeg` and `gifsicle`). The phone buzzes when to raise it for the pointing view.
  They're recorded in English only, and the French home page shows them too. To do: record a
  French pass as well, as `screenshots.sh` does, into `docs/fr/demo-day.gif` and
  `docs/fr/demo-night.gif`, and point `docs/fr/index.html` at them.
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
3. Regenerate screenshots and the demo GIFs if the UI changed, and check that the README, the
   store descriptions and the GitHub Pages home pages (`docs/index.html`, `docs/fr/index.html`)
   describe the new features and show the current GIFs.
4. `./gradlew testDebugUnitTest bundleRelease` and upload
   `app/build/outputs/bundle/release/app-release.aab` to the Play Console.

## Plans to port to iOS

Not started. This is the plan if we do it, based on the code as of 0.3.0 (about 5,100 lines of
Kotlin): roughly 1,600 lines of logic (maths, astronomy, summits, coordinates), 2,600 lines of
Compose UI (screens and custom drawing) and 1,000 lines of Android platform code (location,
sensors, storage).

### Three options

| | Shared UI (Compose Multiplatform) | Shared logic, native SwiftUI | Fully native |
|---|---|---|---|
| Logic | shared | shared | rewritten in Swift |
| Screens and drawing | shared | rewritten in SwiftUI | rewritten in SwiftUI |
| Look on iPhone | Android style, except what's custom-drawn | fully iOS | fully iOS |
| New Swift code | platform layer, ~1,000 lines | ~3,500 lines | ~5,000 lines |
| Keeping both in step | one codebase | logic once, screens twice | everything twice |

1. **Shared UI, with Kotlin Multiplatform (KMP) and Compose Multiplatform.** The whole app,
   screens included, is shared; each platform only adds location, sensors and storage.
   Compose Multiplatform draws every pixel itself rather than using Apple's controls, so the app
   looks on iOS as it does on Android. For the custom-drawn parts (compass rose, sky map, pointing
   view, Milky Way, cards) that changes nothing, but the standard controls look Android: the
   chips, the Settings radio lists, the dialogs, the tap ripple. It does handle iOS scrolling,
   swipe-back, text selection, VoiceOver and safe areas (stable on iOS since 1.8, May 2025). It
   adds roughly 10–20 MB to the app for its drawing engine.
2. **Shared logic, native SwiftUI screens.** The logic moves to a shared KMP module, compiled into
   an Apple framework that the SwiftUI app imports like any library, so the formulas exist and are
   tested once. The screens, the custom drawing and the strings are written again in SwiftUI. Swift
   sees Kotlin through an Objective-C layer, so some types look odd (`Int32`, Objective-C arrays),
   and coroutines and flows need a small wrapper (e.g. SKIE). The framework adds a few MB.
3. **Fully native.** Everything rewritten in Swift, the maths included (the current tests give the
   reference values). Simplest tooling, but every fix and improvement afterwards has to be made
   twice and kept in step, including the astronomy.

**Current recommendation: option 2**, shared logic with native SwiftUI screens. The iPhone app
then looks and feels fully at home, while what's hardest to get right is written and tested once:
the astronomy, the summits and the coordinate systems. The logic, including what used to be in the
UI files (label placement when labels overlap, which object a tap picks, zoom levels and
projections), is already in the `shared` module, so SwiftUI only has to draw shapes where the
shared code says. Option 1 stays worth a prototype if the Android look turns out acceptable,
as it would save rewriting the screens.

### What changes on iOS

| Part | Option 2 on iOS |
|---|---|
| Logic: UTM and MGRS, distances, formatting, summit selection, star and planet positions, Milky Way, sky map and pointing layout (`shared/`) | Shared as it is. iOS adds an `actual` for `NumberStyle.current()` (from `NSLocale`) |
| Sun and moon times (`astro/SunCalc.kt`) | Shared: a plain Kotlin port of the commons-suncalc Java library, which gives the same results to the millisecond |
| Summit tiles (`PeakTiles`) | Shared; iOS passes in an inflate function using its zlib (`platform.zlib`), and calls `tile`/`near` from one thread or with a lock (`@Synchronized` only works on the JVM) |
| Screens and drawing (~2,600 lines) | SwiftUI, with `Canvas` for the compass rose, sky map, pointing view and Milky Way; the red night filter needs another technique (e.g. a Metal shader with `colorEffect`) |
| Strings, English and French (155) | Apple's string catalogue |
| Location, accuracy, speed, course | `CLLocationManager`, "When In Use" permission. Altitude is already above sea level, so no NMEA parsing |
| Satellites used and in view | **Not available**: iOS doesn't expose them, so that row goes |
| Compass and pointing view (rotation vector sensor) | `CMMotionManager` device motion in the `xTrueNorthZVertical` frame gives the same device-to-world rotation, already to true north; iOS shows its own calibration prompt |
| Settings and saved spot (DataStore) | `UserDefaults`, or DataStore through KMP. Mark the saved spot as excluded from iCloud backups, as it is on Android |
| Bundled data (`assets/`: stars, summits) | App bundle resources; the summit file read with file handles and seeks, as now |
| Latin spelling of summit names (Android ICU) | `NSString.applyingTransform(.toLatin)` |
| In-app language switch (AppCompat) | iOS has a per-app language in Settings → Montjoie; the app links to it |
| Keep screen on, copy, share, map, device information | `isIdleTimerDisabled`, `UIPasteboard`, the share sheet, an Apple Maps link, `UIDevice` |
| Demo mode for screenshots | A launch argument instead of the intent extra; screenshots with Xcode UI tests or fastlane `snapshot` |

### Steps

1. Done: move the logic still in the UI files (label placement, tap picking, projections) into
   plain Kotlin classes, tested like the rest.
2. Done: create a `shared` KMP module and move the logic into it, with kotlinx-datetime, the
   suncalc port and the zlib split. The unit tests moved with it and run on the JVM; the module
   also compiles for JavaScript to keep it free of JVM APIs.
3. On a Mac: build the shared module as an Apple framework (Kotlin/Native only builds iOS code on
   macOS), then write the SwiftUI app and its platform layer.
4. Test on a real iPhone (the Simulator has no GPS or compass), then with friends via TestFlight.
5. Publish: App Store listing with a 1024 px icon, screenshots at the required iPhone sizes,
   privacy labels ("Data Not Collected"), the same privacy policy page, then review.

### What it takes

- A Mac with Xcode, or at least for builds a macOS runner on GitHub Actions (free for public
  repos), which can also upload to TestFlight. Writing SwiftUI without a Mac at hand isn't
  realistic: the previews and the Simulator only run there.
- An iPhone for testing.
- The Apple Developer Program, $99 a year, for TestFlight and the App Store. A free account can
  only install on your own iPhone, for 7 days at a time.
- No equivalent of Google Play's 12 testers for 14 days; App Store review usually takes a day or
  two.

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
- **Summits hidden by terrain**: summits are shown "in this direction", not "visible", since
  ridges and valley walls aren't in the summit list. To tell, sample terrain heights along the
  line of sight to each candidate, every ~100 m. Needs a terrain elevation model: SRTM or
  Copernicus 90 m (~1–3 MB per 1°×1° tile, the Alps ≈ 20–60 MB) or GMTED2010 250 m (the Alps ≈ a
  few MB). Too big for the world, so one bundled region, a user-imported file, or separate data
  packs.

**Sky and night**
- **Golden hour and blue hour** times in the Sun card, for photographers.
- **Stargazing window**: when the sky is dark *and* the moon is down tonight (the Tonight card
  gives darkness and moon times separately).
- **More in the night sky**: Messier and OpenNGC (CC BY-SA) objects. Satellites, the ISS and
  comets need fresh orbital data, so they can't work offline.

**Convenience**
- **Home screen widget**: sunrise, sunset and moon phase at a glance.
- **Light/dark theme choice** instead of always following the phone.
- **Trip computer**: distance, elevation gain and maximum speed since Start, maybe GPX export.
- **More on the Wear OS app**: it shows the compass and summits; still to add are the saved-spot
  arrow, sun times, and a tile or complication.

**Distribution**
- **F-Droid**: the app has no proprietary dependencies, so it qualifies.

**Not planned**
- **Tides**: they need per-port data, against the offline, data-free design.
- **Maps**: a different app; the *Map* buttons hand off to the user's map app.

Bundled data under a license that needs credit (ODbL, CC BY, CC BY-SA) must be credited in the
app and the README; the data files stay separate from the Apache-2.0 code.
