#!/usr/bin/env bash
# Opt-in network smoke test using real provider payloads and app parser classes.
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Set ANDROID_HOME}}"
PLATFORM="${ANDROID_PLATFORM:-android-36}"
JAR="$SDK/platforms/$PLATFORM/android.jar"
[[ -d build/classes ]] || { echo 'Run build.sh first'; exit 1; }
DIR="$(mktemp -d)"; trap 'rm -rf "$DIR"' EXIT
fetch() { curl -fsSL --max-time 25 --retry 1 -A 'MarqueeCinema/3.2 (https://github.com/jayflyhigh/Marquee-Cinema)' "$@"; }
fetch 'https://v3.sg.media-imdb.com/suggestion/x/lion%20king%201%2F2.json' -o "$DIR/imdb.json"
fetch 'https://v3.sg.media-imdb.com/suggestion/x/lion%20king%201%C2%BD.json' -o "$DIR/imdb2.json"
fetch 'https://v3.sg.media-imdb.com/suggestion/x/lion%20king.json' -o "$DIR/imdb3.json"
fetch -G 'https://en.wikipedia.org/w/api.php' --data-urlencode 'action=query' --data-urlencode 'generator=search' --data-urlencode 'gsrsearch=lion king 1/2 film' --data-urlencode 'gsrlimit=10' --data-urlencode 'prop=pageimages|pageprops|extracts' --data-urlencode 'piprop=thumbnail' --data-urlencode 'pilicense=any' --data-urlencode 'pithumbsize=400' --data-urlencode 'exintro=1' --data-urlencode 'explaintext=1' --data-urlencode 'format=json' --data-urlencode 'formatversion=2' -o "$DIR/wiki.json"
fetch -G 'https://www.wikidata.org/w/api.php' --data-urlencode 'action=wbgetentities' --data-urlencode 'format=json' --data-urlencode 'languages=en' --data-urlencode 'props=labels|aliases|claims|sitelinks' --data-urlencode 'ids=Q223217' --data-urlencode 'sitefilter=enwiki' -o "$DIR/wd_entity"
fetch 'https://www.rottentomatoes.com/m/lion_king_1_12' -o "$DIR/rt"
fetch 'https://repo.maven.apache.org/maven2/org/json/json/20240303/json-20240303.jar' -o "$DIR/json.jar"
CP="$DIR/json.jar:libs/jsoup-1.24.1.jar:build/classes:$JAR"
if ! command -v javac >/dev/null; then javac(){ java -m jdk.compiler/com.sun.tools.javac.Main "$@"; }; fi
javac -cp "$CP" -d "$DIR" tests/LiveProviderSearchTest.java
java -cp "$DIR:$CP" com.jayflyhigh.marquee.home.LiveProviderSearchTest "$DIR"
