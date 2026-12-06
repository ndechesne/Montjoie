#!/bin/sh
# Capture Play Store screenshots in English and French from a connected phone,
# using the debug build's demo mode (fake Mont Blanc position, see DemoMode.kt).
#
# Usage: tools/screenshots.sh   (phone unlocked, USB debugging on)
# Writes fastlane/metadata/android/<locale>/images/phoneScreenshots/{1..8}.png. Keep the phone
# flat, except for the 7th, the pointing view: when the phone buzzes once, raise it towards the
# sky, upright (the screenshots are cropped for portrait); when it buzzes twice, lay it flat.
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
fling_top() { $ADB shell input swipe 540 400 540 2000 100; $ADB shell input swipe 540 400 540 2000 100; }
fling_bottom() { $ADB shell input swipe 540 1900 540 300 100; $ADB shell input swipe 540 1900 540 300 100; }
# Top edge (y) of the on-screen element whose text is exactly $1, or nothing.
ypos() {
    $ADB exec-out uiautomator dump /dev/tty 2>/dev/null | tr '>' '\n' | grep -F "text=\"$1\"" | head -1 |
        sed -E 's/.*bounds="\[[0-9]+,([0-9]+)\].*/\1/'
}
# Scroll until the element with text $1 sits at y=$2 (just below the app bar).
scroll_to() {
    for _ in 1 2 3 4 5; do
        y=$(ypos "$1")
        if [ -n "$y" ] && [ "$y" -le 2000 ]; then
            [ "$y" -gt "$2" ] && swipe "$y" "$2"
            return
        fi
        swipe 1900 700
    done
    echo "could not find '$1' on screen" >&2; exit 1
}

# Stop unless the demo position is on screen: an already running instance of the app ignores
# the demo extra and would show the real location.
require_demo() {
    $ADB exec-out uiautomator dump /dev/tty 2>/dev/null | grep -qE '45[.,]83262' ||
        { echo "demo mode is not on screen; not recording the real location" >&2; exit 1; }
}

# Summits are a setting the phone remembers: tap the chip (text $1) if they're hidden. Shown
# summits come with names and a legend starting with "▲".
ensure_summits() {
    $ADB exec-out uiautomator dump /dev/tty 2>/dev/null | grep -q 'text="▲' && return
    y=$(ypos "$1")
    [ -n "$y" ] || { echo "could not find the '$1' chip" >&2; exit 1; }
    $ADB shell input tap 540 $((y + 25)); sleep 1
    $ADB exec-out uiautomator dump /dev/tty 2>/dev/null | grep -q 'text="▲' ||
        { echo "summits still hidden" >&2; exit 1; }
}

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
    $ADB shell input tap $xy; sleep 1
}
# Set the filter chip labelled $1 on (true) or off (false). Its state is on the checkable node
# just before the label (with the check mark's node in between when it's on).
set_chip() {
    state=$(dump | grep -B3 -F "text=\"$1\"" | grep 'checkable="true"' | tail -1 |
        sed -E 's/.*checked="([a-z]+)".*/\1/')
    [ "$state" = "$2" ] || tap "$1"
}
buzz() { $ADB shell cmd vibrator_manager synced -f oneshot 400 >/dev/null 2>&1 || true; }
# Wait up to $2 seconds for the element named $1 to appear on screen.
wait_for() {
    for _ in $(seq "$2"); do
        [ -n "$(centre "$1")" ] && return
        sleep 1
    done
    echo "'$1' did not appear" >&2; exit 1
}

# Eight screenshots in one language. Arguments: language, fastlane locale, then exactly as shown
# on screen: the compass, saved spot and settings "Units" titles, the summits chip, the night and
# day mode buttons, and the red light and details chips.
capture() {
    lang=$1; compass=$3; spot=$4; units=$5; summits=$6; night=$7; day=$8; red=$9; details=${10}
    dir=fastlane/metadata/android/$2/images/phoneScreenshots
    mkdir -p "$dir"
    rm -f "$dir"/*.png
    $ADB shell cmd locale set-app-locales $PKG --locales "$lang"
    $ADB shell am force-stop $PKG
    $ADB shell am start -n $PKG/$ACT --ez demo true >/dev/null
    sleep 2
    # Night mode is remembered: start in day mode.
    [ -n "$(centre "$day")" ] && tap "$day"
    # The app may restore a previous scroll position: fling back to the top first.
    fling_top
    require_demo
    shot "$dir/1.png"                                       # position, altitude
    scroll_to "$compass" 400; ensure_summits "$summits"
    shot "$dir/2.png"                                       # compass with sun, moon and summits
    scroll_to "$spot" 400; shot "$dir/3.png"                # saved spot, speed
    fling_bottom; shot "$dir/4.png"                         # sun, moon
    $ADB shell input tap 1005 187; sleep 1
    scroll_to "$units" 400; shot "$dir/5.png"               # settings: units, coordinate formats
    $ADB shell input keyevent KEYCODE_BACK; sleep 1
    # Night mode shows no coordinates, but it's the same demo instance checked above.
    tap "$night"; fling_top
    set_chip "$red" false; shot "$dir/6.png"                # night sky map, natural colours
    echo "Buzz: raise the phone upright towards the sky for the pointing view..."
    buzz; wait_for "$details" 90; set_chip "$details" true
    sleep 3; shot "$dir/7.png"                              # pointing view with details
    echo "Buzz buzz: lay the phone flat again..."
    buzz; sleep 1; buzz; wait_for "$day" 90; sleep 2; fling_top
    set_chip "$red" true; shot "$dir/8.png"                 # night sky map in red light
    tap "$day"
}

capture en en-US "COMPASS" "SAVED SPOT" "Units" "Show nearby summits" \
    "Night mode" "Day mode" "Red light" "Details"
capture fr fr-FR "BOUSSOLE" "POINT ENREGISTRÉ" "Unités" "Afficher les sommets proches" \
    "Mode nuit" "Mode jour" "Lumière rouge" "Détails"

$ADB shell cmd locale set-app-locales $PKG --locales ""
python3 tools/crop_screenshot.py "$TOP" "$BOTTOM" fastlane/metadata/android/*/images/phoneScreenshots/*.png
$ADB shell am force-stop $PKG
echo "Screenshots written under fastlane/metadata/android/*/images/phoneScreenshots/"
