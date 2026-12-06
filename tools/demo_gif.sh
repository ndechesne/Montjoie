#!/bin/sh
# Record two animated GIFs of the app in demo mode (fake Mont Blanc position, see DemoMode.kt)
# from a connected phone, in English: day mode, scrolling through the cards, and night mode: the
# sky map, the pointing view and red light. The demo clock starts at 14:30, so the sun is up on
# the compass; night mode has its own clock at 22:30.
#
# Usage: tools/demo_gif.sh   (phone unlocked and flat, USB debugging on; needs ffmpeg and
# gifsicle). When the phone buzzes once, raise it upright towards the sky and look around for a
# few seconds; when it buzzes twice, lay it flat again.
# Writes docs/demo-day.gif and docs/demo-night.gif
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

# Stop unless the demo position is on screen: an already running instance of the app ignores
# the demo extra and would show the real location.
require_demo() {
    $ADB exec-out uiautomator dump /dev/tty 2>/dev/null | grep -qE '45[.,]83262' ||
        { echo "demo mode is not on screen; not recording the real location" >&2; exit 1; }
}

$ADB shell cmd locale set-app-locales $PKG --locales en
$ADB shell am force-stop $PKG
$ADB shell am start -n $PKG/$ACT --ez demo true >/dev/null
sleep 2
# Night mode is remembered and shows no coordinates: go back to day mode to check for the demo.
$ADB exec-out uiautomator dump /dev/tty 2>/dev/null | grep -q 'content-desc="Day mode"' && {
    xy=$($ADB exec-out uiautomator dump /dev/tty 2>/dev/null | tr '>' '\n' | grep -F 'content-desc="Day mode"' |
        sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/' |
        awk '{ print int(($1 + $3) / 2), int(($2 + $4) / 2) }')
    # shellcheck disable=SC2086
    $ADB shell input tap $xy; sleep 1
}
$ADB shell input swipe 540 400 540 2000 100; $ADB shell input swipe 540 400 540 2000 100
sleep 1
require_demo

# Summits are a setting the phone remembers: show them (their names and legend start with "▲").
$ADB shell input swipe 540 1550 540 400 1200; sleep 1
if ! $ADB exec-out uiautomator dump /dev/tty 2>/dev/null | grep -q 'text="▲'; then
    y=$($ADB exec-out uiautomator dump /dev/tty 2>/dev/null | tr '>' '\n' | grep -F 'text="Show nearby summits"' |
        sed -E 's/.*bounds="\[[0-9]+,([0-9]+)\].*/\1/')
    [ -n "$y" ] || { echo "could not find the summits chip" >&2; exit 1; }
    $ADB shell input tap 540 $((y + 25)); sleep 1
fi
$ADB shell input swipe 540 400 540 2000 100; $ADB shell input swipe 540 400 540 2000 100
sleep 1

scroll() { $ADB shell input swipe 540 "$1" 540 "$2" "${3:-1200}"; }
dump() { $ADB exec-out uiautomator dump /dev/tty 2>/dev/null | tr '>' '\n'; }
# Centre of the element whose text or content description is exactly $1, as "x y".
centre() {
    dump | grep -F -e "text=\"$1\"" -e "content-desc=\"$1\"" | head -1 |
        sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/' |
        awk '{ print int(($1 + $3) / 2), int(($2 + $4) / 2) }'
}
tap() {
    xy=$(centre "$1")
    [ -n "$xy" ] || { echo "could not find '$1' on screen" >&2; exit 1; }
    # shellcheck disable=SC2086
    $ADB shell input tap $xy
}
# Set the filter chip labelled $1 on (true) or off (false), from its checkable node.
set_chip() {
    state=$(dump | grep -B3 -F "text=\"$1\"" | grep 'checkable="true"' | tail -1 |
        sed -E 's/.*checked="([a-z]+)".*/\1/')
    [ "$state" = "$2" ] || { tap "$1"; sleep 1; }
}
wait_for() {
    for _ in $(seq "$2"); do
        [ -n "$(centre "$1")" ] && return
        sleep 0.5
    done
    echo "'$1' did not appear" >&2; exit 1
}
buzz() { $ADB shell cmd vibrator_manager synced -f oneshot 400 >/dev/null 2>&1 || true; }

# Night mode is remembered: prepare it (natural colours, details on), then start in day mode.
# The pointing view's Details chip only shows while the phone is raised, so it's set on cue.
tap "Night mode"; sleep 2
set_chip "Red light" false
tap "Day mode"; sleep 1

# Screen recordings: start one, run the steps, then stop it and pull it as $TMP/<name>.mp4.
start_recording() {
    $ADB shell rm -f /sdcard/montjoie-demo.mp4
    $ADB shell screenrecord --bit-rate 12000000 --time-limit 90 /sdcard/montjoie-demo.mp4 &
    REC=$!
    sleep 1.5
}
stop_recording() {
    $ADB shell pkill -INT screenrecord || true
    wait $REC || true
    sleep 1
    $ADB pull /sdcard/montjoie-demo.mp4 "$TMP/$1.mp4" >/dev/null
    $ADB shell rm -f /sdcard/montjoie-demo.mp4
}

start_recording
sleep 2.5                               # position, altitude
scroll 1550 400;  sleep 3               # compass (swaying) with sun and moon
scroll 2150 450;  sleep 3               # saved spot, speed (below the taller compass card)
$ADB shell input swipe 540 1900 540 300 100; $ADB shell input swipe 540 1900 540 300 100
sleep 3                                 # sun, moon (flung to the bottom)
stop_recording day

tap "Night mode"; sleep 2
start_recording
sleep 2.5                               # night sky map
buzz; wait_for "Details" 120            # raised: the pointing view
set_chip "Details" true; sleep 5
buzz; sleep 0.5; buzz; wait_for "Day mode" 120; sleep 1
tap "Red light"; sleep 3                # red light
stop_recording night
tap "Day mode"
$ADB shell cmd locale set-app-locales $PKG --locales ""
$ADB shell am force-stop $PKG

# Skip the first second (recording start), crop the bars, 360 px wide, optimized palette. Day
# mode at 12 fps; night mode at 6 fps, as the turning star field changes every pixel of a frame.
H=$((BOTTOM - TOP))
mkdir -p docs
for part in day:12 night:6; do
    name=${part%:*}
    $FFMPEG -v error -y -ss 1 -i "$TMP/$name.mp4" \
        -vf "crop=iw:$H:0:$TOP,fps=${part#*:},scale=360:-2:flags=lanczos,split[a][b];[a]palettegen=max_colors=128:stats_mode=diff[p];[b][p]paletteuse=dither=bayer:bayer_scale=5:diff_mode=rectangle" \
        "$TMP/$name.gif"
    $GIFSICLE -O3 --lossy=30 "$TMP/$name.gif" -o "docs/demo-$name.gif"
done
ls -l docs/demo-day.gif docs/demo-night.gif
