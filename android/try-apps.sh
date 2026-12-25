#!/bin/sh
# Tries the apps on the connected phone or emulator, after a build. Runs the tests of Zoba Remote, then sees whether the
# finished apps start and stay open. For a phone that nobody needs, because it removes the apps again afterwards.
set -eu
cd "$(dirname "$0")"
adb=${ADB:-adb}

if $adb shell pm list packages | grep com.zoba; then echo "Zoba is on this phone already, and this would remove it."; exit 1; fi

$adb install remote/build/outputs/apk/debug/remote-debug.apk
$adb install remote/build/outputs/apk/androidTest/debug/remote-debug-androidTest.apk
result=$($adb shell am instrument -w com.zoba.remote.test/androidx.test.runner.AndroidJUnitRunner)
echo "$result"
$adb uninstall com.zoba.remote.test
$adb uninstall com.zoba.remote
# The phone calls it a success even when a test failed.
case $result in *"OK ("*) ;; *) exit 1 ;; esac

for app in remote host; do
    id=com.zoba.$app
    $adb install "$app/build/outputs/apk/release/$app-release.apk"
    $adb shell am start -W -n "$id/.MainActivity"
    sleep 5
    if ! $adb shell pidof "$id"; then $adb logcat -d -b crash; echo "$id did not stay open."; exit 1; fi
    $adb uninstall "$id"
done
echo "The tests passed, and both apps start."
