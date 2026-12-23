#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
jar="libs/jsoup-1.24.1.jar"
checksum="fabbb4aaf7fb5340aed0613826ecd110427999d765d8e0367cedde2950d7097c"
mkdir -p libs
if [[ ! -f "$jar" ]]; then
  curl --fail --silent --show-error --location --retry 3 "https://repo.maven.apache.org/maven2/org/jsoup/jsoup/1.24.1/jsoup-1.24.1.jar" -o "$jar.tmp"
  echo "$checksum  $jar.tmp" | sha256sum -c -
  mv "$jar.tmp" "$jar"
fi
echo "$checksum  $jar" | sha256sum -c -
