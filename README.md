# Montjoie

![Montjoie: GPS, altitude, compass, summits, sun & moon times, night sky map. Offline. No ads. No tracking.](fastlane/metadata/android/en-US/images/featureGraphic.png)

Montjoie puts the outdoor data you check most on one clean screen: where you are, how high,
which way you're facing, how fast you're going, and what the sun and moon are doing.
No ads, no account, no tracking, and it works fully offline, in the mountains or at sea.

<p>
  <img src="docs/demo-day.gif" width="270" alt="Day mode: position and altitude, the compass with the sun, moon and nearby summits, the saved spot, speed, sun and moon">
  <img src="docs/demo-night.gif" width="270" alt="Night mode: the sky map with the Milky Way, the pointing view naming a star, then red light">
</p>

## Features

- **Position**: GPS coordinates in decimal degrees, degrees and decimal minutes, or degrees,
  minutes and seconds, or the UTM and MGRS grids printed on hiking maps, with accuracy, satellites
  in use and the age of the last fix. Copy your coordinates, share them with an OpenStreetMap link,
  or open them in your map app.
- **Altitude**: above mean sea level when your phone provides it, with vertical accuracy;
  clearly labelled when only raw GPS height is available.
- **Compass**: a compass rose and heading (e.g. "NE 47°"), corrected to true north for the local
  magnetic declination. Shows where the sun and moon are, and where they rise and set today.
  Works with the phone flat or upright, and tells you when it needs calibrating.
- **Summits**: the summits around you appear on the compass, anywhere in the world. Point the
  phone at a mountain to see its name, elevation and distance. Pinch the compass to show more or
  fewer.
- **Find your way back**: save a spot (your car, tent or mooring) with one tap, then follow the
  arrow: distance, direction and height difference back to it. The spot is also marked on the
  compass, and you can open it in your map app.
- **Speed**: ground speed and course over ground, in km/h, mph or knots.
- **Sun**: sunrise, sunset, first and last light, solar noon, day length, a countdown to the next
  sunrise or sunset, and where the sun is in the sky. Handles midnight sun and polar night.
- **Moon**: the current phase, drawn as you see it (mirrored in the southern hemisphere),
  illumination, age, moonrise, moonset, where it is in the sky, and the next full and new moon.
- **Night sky**: a night mode with a map of the sky above you (stars, constellations, the Milky
  Way, planets and the moon) that turns with the compass. Tap a star or planet to name it, pinch
  to zoom in on fainter stars. Raise the phone towards the sky and it shows the sky behind it,
  full screen, and names what you aim at. A *Tonight* card says when the sky is fully dark, when
  the moon rises and sets, and which planets are up. Dim red by default to keep your night vision, or in natural colours.
- **Settings**: metric (default) or imperial units, speed unit, coordinate format, language, and
  keeping the screen on while the app is open.
- **Easy bug reports**: *Settings → About → Device information* opens a GitHub issue pre-filled
  with your phone and app details (never your location).

## Screenshots

<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="160" alt="Position and altitude">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="160" alt="Compass showing the sun, the moon, the nearby summits and the saved spot">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="160" alt="Saved spot and speed">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="160" alt="Sun and moon">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5.png" width="160" alt="Settings">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6.png" width="160" alt="Night mode: the sky map with tonight's darkness, moon and planets">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/7.png" width="160" alt="Pointing view naming Betelgeuse in Orion">
</p>

## Private and offline by design

Montjoie doesn't even request internet access. Your location is used only on your phone to
compute what you see, and is never collected or shared. The only position it keeps is a spot you
choose to save, which stays on your phone (it's even left out of Android cloud backups). Sun and
moon data are calculated on the device, and the app doesn't need Google Play Services, so it also
works on de-Googled phones. See the [privacy policy](https://ndechesne.github.io/Montjoie/privacy.html).

## Languages

English and French. Montjoie follows your phone's language by default; you can pick another one
in *Settings → Language*.

## Install

Download the APK from the [latest release](https://github.com/ndechesne/Montjoie/releases/latest)
on your phone and open it; Android asks you to allow installing apps from your browser or file
manager the first time. Google Play is coming soon. Montjoie runs on Android 8.0 and later.

## Why "Montjoie"?

A *montjoie* is an old French name for a cairn, the pile of stones walkers build to mark the
trail. Like a cairn, this app is here to always help you find your way.

## Contributing

Bug reports, ideas and translations are welcome. To build the app from source, see
[DEVELOPMENT.md](DEVELOPMENT.md); to send changes, see [CONTRIBUTING.md](CONTRIBUTING.md).

## License

Copyright 2026 Nicolas Dechesne

Licensed under the [Apache License, Version 2.0](LICENSE).

Summit data © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors, available
under the Open Database License (ODbL).

Stars from the [Yale Bright Star Catalogue](https://heasarc.gsfc.nasa.gov/w3browse/star-catalog/bsc5p.html)
(NASA HEASARC), with names from the [IAU Catalog of Star Names](https://www.iau.org/public/themes/naming_stars/).
Constellation lines and names © 2015 Olaf Frohn, from
[d3-celestial](https://github.com/ofrohn/d3-celestial), under the BSD 3-Clause licence
([text](app/src/main/assets/licenses/d3-celestial.txt)).
