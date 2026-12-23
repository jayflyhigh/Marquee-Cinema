#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Set ANDROID_HOME}}"
BT="$SDK/build-tools/${BUILD_TOOLS_VERSION:-36.0.0}"
JAR="$SDK/platforms/${ANDROID_PLATFORM:-android-36}/android.jar"
if ! command -v javac >/dev/null; then javac(){ java -m jdk.compiler/com.sun.tools.javac.Main "$@"; }; fi
if ! command -v jar >/dev/null; then jar(){ java -m jdk.jartool/sun.tools.jar.Main "$@"; }; fi
mkdir -p build/instrumentation/{classes,dex}
"$BT/aapt2" link -I "$JAR" --manifest instrumentation/AndroidManifest.xml -o build/instrumentation/base.apk
javac -source 8 -target 8 -cp "$JAR" -d build/instrumentation/classes instrumentation/V32Instrumentation.java
jar cf build/instrumentation/classes.jar -C build/instrumentation/classes .
"$BT/d8" --min-api 26 --lib "$JAR" --output build/instrumentation/dex build/instrumentation/classes.jar
cp build/instrumentation/base.apk build/instrumentation/unaligned.apk
(cd build/instrumentation/dex && zip -q ../unaligned.apk classes*.dex)
"$BT/zipalign" -f 4 build/instrumentation/unaligned.apk build/instrumentation/aligned.apk
export MARQUEE_DEV_PASS="$(cat .marquee-v32-dev-pass)"
"$BT/apksigner" sign --ks marquee-v32-dev.jks --ks-pass env:MARQUEE_DEV_PASS --key-pass env:MARQUEE_DEV_PASS --out build/instrumentation/test.apk build/instrumentation/aligned.apk
