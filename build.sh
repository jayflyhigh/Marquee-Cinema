#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
./fetch-deps.sh
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Set ANDROID_HOME to an installed Android SDK}}"
TOOLS="${BUILD_TOOLS_VERSION:-36.0.0}"
PLATFORM="${ANDROID_PLATFORM:-android-36}"
BT="$SDK/build-tools/$TOOLS"; JAR="$SDK/platforms/$PLATFORM/android.jar"
if [[ -n "${JAVA_HOME:-}" ]];then export PATH="$JAVA_HOME/bin:$PATH";fi
if ! command -v javac >/dev/null; then javac(){ java -m jdk.compiler/com.sun.tools.javac.Main "$@"; }; fi
if ! command -v jar >/dev/null; then jar(){ java -m jdk.jartool/sun.tools.jar.Main "$@"; }; fi
mkdir -p build/classes build/dex build/tests
rm -rf build/classes build/dex;mkdir -p build/classes build/dex
"$BT/aapt2" compile --dir res -o build/resources.zip
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml --java build -o build/base.apk build/resources.zip
javac -encoding UTF-8 -source 8 -target 8 -cp "$JAR:libs/jsoup-1.24.1.jar" -d build/classes $(find src build/com -name '*.java')
jar cf build/classes.jar -C build/classes .
"$BT/d8" --release --min-api 26 --lib "$JAR" --output build/dex build/classes.jar libs/jsoup-1.24.1.jar
cp build/base.apk build/unaligned.apk
(cd build/dex && zip -q ../unaligned.apk classes*.dex)
"$BT/zipalign" -f 4 build/unaligned.apk build/aligned.apk
# Local development signer only. Never commit keys or passwords.
umask 077
if [[ ! -f .marquee-v32-dev-pass ]]; then openssl rand -hex 24 > .marquee-v32-dev-pass; fi
export MARQUEE_DEV_PASS="$(cat .marquee-v32-dev-pass)"
if [[ ! -f marquee-v32-dev.jks ]];then
 keytool -genkeypair -keystore marquee-v32-dev.jks -storepass "$MARQUEE_DEV_PASS" -keypass "$MARQUEE_DEV_PASS" -alias marquee -dname "CN=Marquee Development" -keyalg RSA -keysize 2048 -validity 10000 -noprompt
fi
"$BT/apksigner" sign --ks marquee-v32-dev.jks --ks-pass env:MARQUEE_DEV_PASS --key-pass env:MARQUEE_DEV_PASS --out ../Marquee-Cinema-v3.2-development.apk build/aligned.apk
"$BT/apksigner" verify --verbose ../Marquee-Cinema-v3.2-development.apk
"$BT/zipalign" -c 4 ../Marquee-Cinema-v3.2-development.apk

./test.sh
