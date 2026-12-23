#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
adb install -r ../Marquee-Cinema-v3.2-development.apk
adb install -r build/instrumentation/test.apk
adb shell pm revoke com.jayflyhigh.marquee.cinema android.permission.POST_NOTIFICATIONS || true
adb shell am instrument -w -r com.jayflyhigh.marquee.cinema.test/.V32Instrumentation | tee build/instrumentation/results.txt
grep -q "Marquee Android device checks passed" build/instrumentation/results.txt
grep -q "INSTRUMENTATION_CODE: -1" build/instrumentation/results.txt
