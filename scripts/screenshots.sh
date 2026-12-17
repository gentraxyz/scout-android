#!/usr/bin/env bash
# Takes the README's pictures from a running emulator: installs the debug build and opens DemoActivity on each screen.
# Run by .github/workflows/screenshots.yml; the pictures land in ./screenshots.
set -euo pipefail

out=screenshots
mkdir -p "$out"
adb install -r app/build/outputs/apk/debug/app-debug.apk

# A tidy status bar: fixed clock, full battery, no notification icons. Not every image has it, so it may fail.
adb shell settings put global sysui_demo_allowed 1 || true
sleep 2
demo() { adb shell am broadcast -a com.android.systemui.demo "$@" >/dev/null || true; sleep 1; }
demo -e command enter
demo -e command clock -e hhmm 0900
demo -e command battery -e level 100 -e plugged false
demo -e command network -e wifi show -e level 4
demo -e command notifications -e visible false

shot() {
  adb shell am start -W -S -n dev.scoutcode.android/.DemoActivity --es screen "$1"
  sleep 5
  adb exec-out screencap -p > "$out/$1.png"
  test -s "$out/$1.png"
}

shot sign-in
shot empty
shot chat
shot working
