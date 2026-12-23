#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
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
javac -encoding UTF-8 -source 8 -target 8 -cp "$JAR:libs/jsoup-1.15.3.jar" -d build/classes $(find src build/com -name '*.java')
jar cf build/classes.jar -C build/classes .
"$BT/d8" --release --min-api 26 --lib "$JAR" --output build/dex build/classes.jar libs/jsoup-1.15.3.jar
cp build/base.apk build/unaligned.apk
(cd build/dex && zip -q ../unaligned.apk classes*.dex)
"$BT/zipalign" -f 4 build/unaligned.apk build/aligned.apk
if [[ ! -f marquee-dev.jks ]];then
 keytool -genkeypair -keystore marquee-dev.jks -storepass android -keypass android -alias marquee -dname "CN=Marquee Development" -keyalg RSA -keysize 2048 -validity 10000 -noprompt
fi
"$BT/apksigner" sign --ks marquee-dev.jks --ks-pass pass:android --key-pass pass:android --out ../Marquee-Home-Cinema-v3.1.apk build/aligned.apk
"$BT/apksigner" verify --verbose ../Marquee-Home-Cinema-v3.1.apk
"$BT/zipalign" -c 4 ../Marquee-Home-Cinema-v3.1.apk
javac -d build/tests src/com/jayflyhigh/marquee/home/MovieFormat.java src/com/jayflyhigh/marquee/home/Schedule.java tests/FormattingTest.java
java -cp build/tests FormattingTest

javac -cp libs/jsoup-1.15.3.jar -d build/tests src/com/jayflyhigh/marquee/home/ArtworkSearch.java tests/ArtworkSearchTest.java
java -cp build/tests:libs/jsoup-1.15.3.jar ArtworkSearchTest

javac -cp libs/jsoup-1.15.3.jar -d build/tests src/com/jayflyhigh/marquee/home/ArtworkSearch.java src/com/jayflyhigh/marquee/home/PosterSearch.java tests/PosterSearchTest.java
java -cp build/tests:libs/jsoup-1.15.3.jar PosterSearchTest

javac -cp libs/jsoup-1.15.3.jar -d build/tests src/com/jayflyhigh/marquee/home/ArtworkSearch.java src/com/jayflyhigh/marquee/home/PosterSearch.java src/com/jayflyhigh/marquee/home/CoverSearch.java tests/CoverSearchTest.java
java -cp build/tests:libs/jsoup-1.15.3.jar CoverSearchTest

javac -cp libs/jsoup-1.15.3.jar -d build/tests src/com/jayflyhigh/marquee/home/ArtworkSearch.java src/com/jayflyhigh/marquee/home/PosterSearch.java src/com/jayflyhigh/marquee/home/CoverSearch.java src/com/jayflyhigh/marquee/home/FilmGallery.java tests/FilmGalleryTest.java
java -cp build/tests:libs/jsoup-1.15.3.jar FilmGalleryTest

javac -cp libs/jsoup-1.15.3.jar -d build/tests src/com/jayflyhigh/marquee/home/ArtworkSearch.java src/com/jayflyhigh/marquee/home/PosterSearch.java src/com/jayflyhigh/marquee/home/CoverSearch.java src/com/jayflyhigh/marquee/home/GoogleCoverSearch.java tests/GoogleCoverSearchTest.java
java -cp build/tests:libs/jsoup-1.15.3.jar GoogleCoverSearchTest

javac -cp libs/jsoup-1.15.3.jar -d build/tests src/com/jayflyhigh/marquee/home/ArtworkSearch.java src/com/jayflyhigh/marquee/home/PosterSearch.java src/com/jayflyhigh/marquee/home/CoverSearch.java src/com/jayflyhigh/marquee/home/FilmGallery.java tests/MovieSiteArtworkTest.java
java -cp build/tests:libs/jsoup-1.15.3.jar MovieSiteArtworkTest

javac -d build/tests src/com/jayflyhigh/marquee/home/ReminderSchedule.java tests/ReminderScheduleTest.java
java -cp build/tests ReminderScheduleTest

javac -cp libs/jsoup-1.15.3.jar -d build/tests src/com/jayflyhigh/marquee/home/ArtworkSearch.java src/com/jayflyhigh/marquee/home/PosterSearch.java src/com/jayflyhigh/marquee/home/CoverSearch.java src/com/jayflyhigh/marquee/home/MovieFormat.java src/com/jayflyhigh/marquee/home/MovieDetails.java src/com/jayflyhigh/marquee/home/TmdbPosters.java tests/TmdbPosterTest.java
java -cp build/tests:libs/jsoup-1.15.3.jar TmdbPosterTest

javac -d build/tests src/com/jayflyhigh/marquee/home/MovieFormat.java src/com/jayflyhigh/marquee/home/Schedule.java src/com/jayflyhigh/marquee/home/ReceiptFormat.java tests/ReceiptFormatTest.java
java -cp build/tests ReceiptFormatTest

javac -cp libs/jsoup-1.15.3.jar:build/tests -d build/tests tests/MovieDetailsTest.java
java -cp build/tests:libs/jsoup-1.15.3.jar MovieDetailsTest

javac -cp libs/jsoup-1.15.3.jar -d build/tests src/com/jayflyhigh/marquee/home/MovieTitle.java tests/MovieTitleTest.java
java -cp build/tests:libs/jsoup-1.15.3.jar MovieTitleTest

javac -cp libs/jsoup-1.15.3.jar:build/tests -d build/tests src/com/jayflyhigh/marquee/home/GoogleMetadata.java tests/UniversalMetadataTest.java
java -cp build/tests:libs/jsoup-1.15.3.jar UniversalMetadataTest

javac -d build/tests src/com/jayflyhigh/marquee/home/Schedule.java src/com/jayflyhigh/marquee/home/MetadataRetry.java tests/AutoRetryShowtimeTest.java
java -cp build/tests AutoRetryShowtimeTest

javac -d build/tests src/com/jayflyhigh/marquee/home/Schedule.java tests/HourlyTimeGridTest.java
java -cp build/tests HourlyTimeGridTest

javac -d build/tests src/com/jayflyhigh/marquee/home/LocationChoices.java tests/LocationChoicesTest.java
java -cp build/tests LocationChoicesTest

javac -d build/tests src/com/jayflyhigh/marquee/home/GenreChoices.java tests/GenreChoicesTest.java
java -cp build/tests GenreChoicesTest

javac -d build/tests src/com/jayflyhigh/marquee/home/GenreChoices.java src/com/jayflyhigh/marquee/home/BackNavigation.java tests/BackNavigationTest.java
java -cp build/tests BackNavigationTest
