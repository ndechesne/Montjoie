# Notes for AI agents working on Montjoie

Read [DEVELOPMENT.md](DEVELOPMENT.md) (build, tests, tools, releasing, feature ideas) and
[CONTRIBUTING.md](CONTRIBUTING.md) (what fits the project, commit conventions) first. This file
adds the rules that are easy to miss.

## Privacy comes first
- **Never publish the user's real location.** Every screenshot, GIF or video meant for the repo,
  the store or an issue is taken from a debug build in demo mode (`--ez demo true`); the scripts
  in `tools/` do this. Don't commit or paste coordinates read from the phone outside demo mode.
- The app has no `INTERNET` permission, no analytics and no Google Play Services. Keep it that way.
- Whenever a change affects what is stored, backed up or shared, update the privacy policy
  (`docs/privacy.html`, English and French), the store descriptions and the README so they stay
  exactly true. Example: the saved spot is kept on the phone and excluded from cloud backups
  (`res/xml/data_extraction_rules.xml`, `res/xml/backup_rules.xml`); new stored data needs the
  same decision.
- Demo mode must never reveal user data: it substitutes a fixed position, compass heading, saved
  spot and clock (`location/DemoMode.kt`, `AppClock.kt`).

## Translations and store texts
- The app is described in four places that must stay in step: the README, the store
  descriptions (`fastlane/metadata/android/<locale>/`), the GitHub Pages home pages and, for
  anything stored or shared, the privacy policy (`docs/privacy.html`). When a feature is added
  or a file in `docs/` is renamed (such as the demo GIFs), update all of them in the same change.
- The home pages are `docs/index.html` (English) and `docs/fr/index.html` (French), switched by
  the flags at the top, with `docs/style.css`. Each carries the README's intro, features,
  "Private and offline by design" and "Why Montjoie" sections, in its language, the demo GIFs
  and the credits. The feature graphic and screenshots load from `main` on
  raw.githubusercontent.com (each page its locale's), so regenerating them updates the pages.
  There is no download link: the app is meant to be installed from the store.
- Every user-facing string exists in `res/values/` and `res/values-fr/`. Check both files have
  the same keys before building.
- French typography uses a no-break space (U+00A0) before `:` `;` `?` `!` in store texts and
  strings; match the existing files.
- `about_body` must equal `fastlane/metadata/android/<locale>/short_description.txt`
  (`StoreListingTest` enforces it). Store limits: title 30, short description 80, full
  description 4000, release notes 500 characters.

## Working with the phone
- Check the phone is unlocked before driving it with adb
  (`adb shell dumpsys window | grep isKeyguardShowing`); input and screenshots fail silently on
  the lock screen.
- Before any screenshot, confirm demo mode is on: check `uiautomator dump` for a demo value (e.g.
  `45.83262° N`, or a summit around Mont Blanc). `am start --ez demo true` can be delivered to an
  instance that's already running (Android can restart it after `adb install`), which ignores the
  extra and shows the real location; `am force-stop` first, then start again.
- Prefer `uiautomator dump` (element texts and bounds) over screenshots when checking the real
  app outside demo mode, so the user's location is never captured.
- `dumpsys window` prints window flags as hex (`fl=…`), not names; e.g. keep-screen-on is bit
  `0x80`.
- The release build (`app.montjoie`) and debug build (`app.montjoie.debug`) install side by side.
  When done, leave only what the user asks for on the phone.

## Commits and releases
- One logical change per commit, each building and passing `./gradlew testDebugUnitTest
  assembleRelease` on its own (check in a temporary `git worktree`). Imperative subject, wrapped
  body, `Signed-off-by` as the last line.
- Commit only once the user has approved the change, and push or tag only when asked.
- The release keystore and its passwords live outside the repo (`montjoie.release.*` Gradle
  properties); never commit them.

## The shared module
- The logic (astronomy, formatting, coordinates, summits, the sky and its layout) lives in
  `shared/`, a Kotlin Multiplatform module, so an iPhone app can reuse it (see the iOS plan in
  DEVELOPMENT.md). The Android app in `app/` keeps the screens, sensors, location and storage.
  Paths below such as `sky/SkyView.kt` are under `shared/src/commonMain/kotlin/app/montjoie/`
  unless they're Android code.
- `commonMain` must not use JVM APIs: no `java.*`, `String.format`, `Locale`, `Math` (use
  `kotlin.math` and `app.montjoie.toRadians`/`toDegrees`). The module also compiles for
  JavaScript, as part of `testDebugUnitTest`, to catch this. What only a platform can do is
  passed in (zlib inflate, transliteration) or an `expect`/`actual` (`NumberStyle.current()`).
- Its tests are in `shared/src/jvmTest/` (JUnit) and read the bundled data from
  `app/src/main/assets/`.

## Summits: data
- `tools/peaks.py WORK_DIR` builds `app/src/main/assets/peaks.bin` from OpenStreetMap (ODbL;
  credited in Settings → About, the compass legend, the README and the store texts). Peaks
  (`natural=peak`) come from each Geofabrik continent: about 90 GB to download in all,
  resumable, needs osmium-tool, and only the peak nodes are kept. Volcanoes (`natural=volcano`:
  Elbrus, Fuji, Etna) come from one Overpass query, retried while the server is busy. After one
  full download, Geofabrik throttled further downloads that day to ~1 KB/s, so keep the work
  folder.
- It keeps named summits with an elevation and at least 500 m of isolation (distance to the
  nearest higher one, computed over the whole world, capped at 100 km): about 490,000 summits,
  8.0 MB. 1 km dropped local landmarks such as the Baou de la Gaude (645 m from a higher
  summit) and only saved 1.2 MB; keeping every summit would add just 0.5 MB more, but crowds
  dense ranges. The compass also asks for more isolation the farther a summit is
  (`Summits.isNotable`), so the small ones only show nearby.
- The extracts behind the committed `peaks.bin` are archived on GitHub as a data release, not in
  git: currently `summit-data-2026-12-06` (`peaks-<region>.osm.pbf`, `volcanoes.osm` and a README
  with sources, dates and the ODbL credit). Unzip it and run `tools/peaks.py <folder>` to rebuild
  or reprocess without downloading. Whenever `peaks.bin` is rebuilt from new data, publish a new
  `summit-data-<date>` release with the new extracts and an updated README, on the commit that
  updates `peaks.bin`, with `gh release create ... --latest=false` so `releases/latest` still
  points at the app, and update the release name here.
- The file is split into 1°×1° tiles, each compressed on its own, and stored uncompressed in the
  APK (`noCompress` in `app/build.gradle.kts`), so `nav/PeakTiles.kt` reads only the tiles
  within 50 km of the position. The format is described at the top of `tools/peaks.py`.
- Names: OSM's `name` is in the local script, so the file also keeps `name:en` and `name:fr`
  when they differ. `PeakTiles.pickName` shows the French or English one on a phone in that
  language, else the local name if it's in Latin letters, else the English one, else the local
  name transliterated by Android's ICU (`nav/Latin.kt`, Android 10 and later).

## Night sky: data and algorithms
Everything is offline and computed on the phone; code in `shared/src/commonMain/kotlin/app/montjoie/sky/`.

**Data** (`tools/sky.py` → `app/src/main/assets/sky/`, about 140 KB compressed). The script
downloads its sources into a temporary folder, or reuses one with `--input DIR`:
- Stars: Yale Bright Star Catalogue, 5th revised edition, from NASA HEASARC
  (`bsc5p.tdat.gz`; CDS mirrors the same catalogue). 9,096 stars with a position: J2000 RA/Dec,
  V magnitude, B–V colour. Public domain.
- Star names: IAU Catalog of Star Names, via E. Mamajek's `IAU-CSN.txt`, matched on the HR
  number (333 named). Parse its columns by splitting, not by fixed offsets.
- Constellations: d3-celestial (© 2015 Olaf Frohn, BSD 3-Clause): `constellations.json`
  (names, French names, label positions, rank 1–3), `constellations.lines.json` and French star
  names from `starnames.json`. d3 longitudes run −180..180°: RA = `lon % 360`. Names use
  typographic spaces (U+2005); `clean()` turns them into plain ones. The BSD licence must ship
  with the app: `assets/licenses/d3-celestial.txt`, shown from Settings → About.
- Files are tab-separated, `#` comments, all angles in degrees, J2000: `stars.tsv` (hr, ra, dec,
  vmag, b−v, constellation, name, French name; sorted by magnitude; constellation known for named
  stars only), `constellations.tsv` (abbr, name, French, label ra, label dec, rank), `lines.tsv`
  (abbr, then space-separated `ra,dec` points of one polyline).

**Positions** (`SkyMath.kt`, `Planets.kt`):
- Julian day from the instant; GMST with the IAU 1982 formula.
- Precession J2000 → date with the IAU 1976 angles ζ, z, θ. Nutation and aberration (< 1′) are
  left out.
- Horizontal: hour angle H = GMST + longitude − RA, then altitude from
  sin a = sin δ sin φ + cos δ cos φ cos H and azimuth from north, clockwise:
  atan2(−cos δ sin H, sin δ cos φ − cos δ sin φ cos H).
- Refraction (Sæmundsson): R = 1.02′ / tan(a + 10.3 / (a + 5.11)), added to the true altitude;
  about 0.5° at the horizon, none below −1.5°.
- Planets, Mercury to Saturn: JPL "Keplerian Elements for Approximate Positions of the Major
  Planets" (Standish, Table 1, valid 1800–2050). Elements at T centuries from J2000, Kepler's
  equation by Newton's method, heliocentric ecliptic J2000 coordinates, minus the Earth–Moon
  barycentre, rotated to equatorial with ε = 23.43928°, then precessed like a star. Magnitudes
  from the classic formulas in Meeus, *Astronomical Algorithms* (Saturn without its rings).
  Astronomy Engine would be more precise but isn't on Maven Central.
- Sun and Moon come from `astro/SunCalc.kt`, as on the dashboard (`astro/Astro.kt`). Full
  darkness is astronomical night, the sun 18° below the horizon (`Astro.darkness`).
- `SunCalc.kt` is a line-for-line Kotlin port of commons-suncalc 3.11 (Apache 2.0; keep its
  copyright header), so it runs without `java.time`. It matched the library to the millisecond
  over 3,000 random places and dates; the one change is that the sun's distance uses the day of
  the year in UTC, not in the local zone (seconds, at most, in polar grazing cases).
- Tests compare with astropy 8.0 (stars within 0.03°, planets within 0.1° from 1990 to 2045).
  To regenerate reference values, install astropy in a scratch folder, set
  `iers.conf.auto_download = False`, use `solar_system_ephemeris.set("builtin")` and `AltAz(...,
  pressure=0)` (no refraction). On this aarch64 machine numpy's OpenBLAS crashes with "Illegal
  instruction" unless run with `OPENBLAS_CORETYPE=ARMV8`.

**The sky map** (`SkyView.kt`, `ui/SkySection.kt`):
- Azimuthal equidistant projection: zenith in the centre, horizon on the edge,
  r = R (90 − altitude) / 90. East is to the right of north, as on the compass rose, so the map
  reads like the rose: the direction faced is at the top, what's behind you at the bottom.
- Positions are computed every 30 s for the place and time (`SkyView.snapshot`); between those,
  the heading only rotates the precomputed north-up points.
- Zoom keeps a view centre in north-up dome coordinates, so the patch you zoomed on stays put as
  you turn. Zooming in shows fainter stars (5 → 6), more names and smaller constellations.
- Taps pick the nearest object within reach, each magnitude brighter counting as 15% of the
  reach closer, so a tap near Sirius doesn't pick a faint neighbour.
- Labels are placed by priority (planets, bright stars, constellations); one that would overlap
  a label already placed is left out.
- Night mode's red comes from a colour filter over the whole app (`ui/NightFilter.kt`): output red
  = luminance, green and blue = 0, so every colour keeps its contrast. Dialogs are separate
  windows and the status bar belongs to Android, so neither is filtered.
- In demo mode, night mode uses its own clock starting at 22:30 today (`AppClock.skyInstant`).

**The Milky Way** (`MilkyWay.kt`) is a drawn model, not survey data. The outline in d3-celestial
(`mw.json`) comes from J. R. Vieira's *Milky Way Outline Catalog*, shared on skymap.com without
any terms, so it isn't used.
- `MilkyWay.brightness(l, b)`, in galactic coordinates: a Gaussian band whose height and width
  grow towards the centre, bumps for the Scutum, Cygnus and Carina clouds, the bulge just south
  of the plane in Sagittarius, and dust taken away along the Great Rift (Cygnus to Ophiuchus,
  bending north) and in the Coalsack. Tune it by eye on the phone; the tests only check its
  broad shape.
- `MilkyWay.texturedBrightness` multiplies that by a fixed fractal value noise (four octaves,
  computed on the unit sphere so it has no seam), so the band breaks into clumps and gaps.
- `MilkyWay.clouds()` samples it on a jittered grid every 1.25° (wider steps in longitude away
  from the plane), about 5,400 clouds of 1.9° radius whose strength follows the brightness;
  galactic to J2000 uses the Hipparcos rotation matrix. They're built once with the catalogue.
- Each cloud is drawn as a soft round glow (`softDot`, a small bitmap tinted with
  `MilkyWayGlow`), so the overlapping clouds make one hazy band without edges. An earlier version
  filled brightness contours as paths; it looked flat and banded.

**The pointing view** (`Pointing.kt`, `compass/Orientation.kt`, `ui/SkyPointing.kt`):
- The rotation vector sensor gives a device-to-east-north-up matrix (magnetic north), remapped
  for the screen's rotation and low-pass filtered (factor 0.15 per event at SENSOR_DELAY_GAME).
  `Pointing.camera` re-orthonormalises it: screen right and up are its first two columns, the
  camera axis is up × right (out of the back), all turned to true north by the declination.
- Perspective (gnomonic) projection: x = f (v·right)/(v·forward), y = −f (v·up)/(v·forward), with
  f = (width / 2) / tan(fov / 2); points less than 0.2 deep (over ~78° off axis) aren't drawn.
- Switching by tilt, with hysteresis: the camera axis above 0° (phone upright) shows the pointing
  view, below −60° (nearly flat) the dashboard and dome again. The pointing view replaces the whole screen.
- The sensor state is read in the draw phase only; the picked object comes from a
  `derivedStateOf`, so following the sensor redraws without recomposing.
- Text stays readable when the screen doesn't rotate (auto-rotate off): `Camera.roll` is the
  angle of the horizon on screen, atan2(right·up_world, up·up_world). Sky labels are laid out in
  a frame turned by it, so they stay level; the Details chip and box turn by quarter turns
  (switching 60° past the last one, to avoid flicker). Near the zenith the roll is undefined and
  the last value is kept.
- With Details on (a saved setting), the object picked near the cross (within fov / 15, bright
  ones favoured as for taps) gets a ring and a small box.
