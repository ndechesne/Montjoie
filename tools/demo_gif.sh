#!/bin/sh
# Record an animated GIF of the app in demo mode (fake Mont Blanc position, see DemoMode.kt)
# from a connected phone: scroll through the cards, then switch the language to French.
# The demo clock starts at 14:30, so the sun is up on the compass.
#
# Usage: tools/demo_gif.sh   (phone unlocked, USB debugging on; needs ffmpeg and gifsicle)
# Writes docs/demo.gif
set -eu
cd "$(dirname "$0")/.."
TC=$HOME/Android/toolchain/bin
ADB=${ADB:-$TC/adb}
FFMPEG=${FFMPEG:-$TC/ffmpeg}
GIFSICLE=${GIFSICLE:-$TC/gifsicle}
PKG=app.montjoie.debug
ACT=app.montjoie.MainActivity
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT

./gradlew -q assembleDebug
$ADB install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null
$ADB shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION
$ADB shell pm grant $PKG android.permission.ACCESS_COARSE_LOCATION

TOP=$($ADB shell dumpsys window | sed -n 's/.*statusBars.*frame=\[0,0\]\[[0-9]*,\([0-9]*\)\].*/\1/p' | head -1)
BOTTOM=$($ADB shell dumpsys window | sed -n 's/.*navigationBars.*frame=\[0,\([0-9]*\)\].*/\1/p' | head -1)

$ADB shell cmd locale set-app-locales $PKG --locales en
$ADB shell am force-stop $PKG
$ADB shell am start -n $PKG/$ACT --ez demo true >/dev/null
sleep 2
$ADB shell input swipe 540 400 540 2000 100; $ADB shell input swipe 540 400 540 2000 100
sleep 1

scroll() { $ADB shell input swipe 540 "$1" 540 "$2" "${3:-1200}"; }

$ADB shell rm -f /sdcard/montjoie-demo.mp4
$ADB shell screenrecord --bit-rate 12000000 --time-limit 40 /sdcard/montjoie-demo.mp4 &
REC=$!
sleep 1.5
sleep 2.5                               # position, altitude
scroll 1550 400;  sleep 3               # compass (swaying) with sun and moon
scroll 1760 400;  sleep 3               # saved spot, speed
$ADB shell input swipe 540 1900 540 300 100; $ADB shell input swipe 540 1900 540 300 100
sleep 3                                 # sun, moon (flung to the bottom)
$ADB shell input tap 1005 187; sleep 2  # settings
$ADB shell input tap 220 723;  sleep 2.5  # Français
$ADB shell input keyevent KEYCODE_BACK; sleep 1
$ADB shell input swipe 540 400 540 2000 100; $ADB shell input swipe 540 400 540 2000 100; sleep 2.5
scroll 1550 400;  sleep 2.5             # boussole
$ADB shell pkill -INT screenrecord || true
wait $REC || true
sleep 1
$ADB pull /sdcard/montjoie-demo.mp4 "$TMP/demo.mp4" >/dev/null
$ADB shell rm -f /sdcard/montjoie-demo.mp4
$ADB shell cmd locale set-app-locales $PKG --locales ""
$ADB shell am force-stop $PKG

# Skip the first second (recording start), crop the bars, 360 px wide, 12 fps, optimized palette.
H=$((BOTTOM - TOP))
$FFMPEG -v error -y -ss 1 -i "$TMP/demo.mp4" \
    -vf "crop=iw:$H:0:$TOP,fps=12,scale=360:-2:flags=lanczos,split[a][b];[a]palettegen=max_colors=128:stats_mode=diff[p];[b][p]paletteuse=dither=bayer:bayer_scale=5:diff_mode=rectangle" \
    "$TMP/demo.gif"
mkdir -p docs
$GIFSICLE -O3 --lossy=30 "$TMP/demo.gif" -o docs/demo.gif
ls -l docs/demo.gif
