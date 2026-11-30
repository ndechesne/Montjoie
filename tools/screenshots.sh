#!/bin/sh
# Capture Play Store screenshots in English and French from a connected phone,
# using the debug build's demo mode (fake Mont Blanc position, see DemoMode.kt).
#
# Usage: tools/screenshots.sh   (phone unlocked, USB debugging on)
# Writes fastlane/metadata/android/<locale>/images/phoneScreenshots/{1..4}.png
set -eu
cd "$(dirname "$0")/.."
ADB=${ADB:-$HOME/Android/toolchain/bin/adb}
PKG=app.montjoie.debug
ACT=app.montjoie.MainActivity

./gradlew -q assembleDebug
$ADB install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null
$ADB shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION
$ADB shell pm grant $PKG android.permission.ACCESS_COARSE_LOCATION

# Status/navigation bar geometry, to crop them off (the status bar shows the real clock and
# notifications; Samsung ignores the system UI demo mode).
TOP=$($ADB shell dumpsys window | sed -n 's/.*statusBars.*frame=\[0,0\]\[[0-9]*,\([0-9]*\)\].*/\1/p' | head -1)
BOTTOM=$($ADB shell dumpsys window | sed -n 's/.*navigationBars.*frame=\[0,\([0-9]*\)\].*/\1/p' | head -1)
echo "cropping to rows $TOP..$BOTTOM"

shot() { sleep 2; $ADB exec-out screencap -p > "$1"; }
# Slow swipes scroll by exactly the distance dragged (no fling).
swipe() { $ADB shell input swipe 540 "$1" 540 "$2" 1500; }

for pair in en:en-US fr:fr-FR; do
    lang=${pair%%:*}; dir=fastlane/metadata/android/${pair#*:}/images/phoneScreenshots
    mkdir -p "$dir"
    $ADB shell cmd locale set-app-locales $PKG --locales "$lang"
    $ADB shell am force-stop $PKG
    $ADB shell am start -n $PKG/$ACT --ez demo true >/dev/null
    sleep 2
    # The app may restore a previous scroll position: fling back to the top first.
    $ADB shell input swipe 540 400 540 2000 100; $ADB shell input swipe 540 400 540 2000 100
    shot "$dir/1.png"                      # position, altitude
    swipe 1700 470;  shot "$dir/2.png"     # compass, speed
    $ADB shell input swipe 540 1900 540 300 100; $ADB shell input swipe 540 1900 540 300 100
    shot "$dir/3.png"                      # sun, moon (flung to the bottom)
    $ADB shell input tap 1005 187; shot "$dir/4.png"   # settings
    $ADB shell input keyevent KEYCODE_BACK
done

$ADB shell cmd locale set-app-locales $PKG --locales ""
python3 tools/crop_screenshot.py "$TOP" "$BOTTOM" fastlane/metadata/android/*/images/phoneScreenshots/*.png
$ADB shell am force-stop $PKG
echo "Screenshots written under fastlane/metadata/android/*/images/phoneScreenshots/"
