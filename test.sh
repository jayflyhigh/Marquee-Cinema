#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
./fetch-deps.sh
mkdir -p build/tests
if ! command -v javac >/dev/null; then javac(){ java -m jdk.compiler/com.sun.tools.javac.Main "$@"; }; fi
javac -d build/tests src/com/jayflyhigh/marquee/home/MovieFormat.java src/com/jayflyhigh/marquee/home/Schedule.java src/com/jayflyhigh/marquee/home/ReminderSchedule.java tests/FormattingTest.java
java -cp build/tests FormattingTest

javac -cp libs/jsoup-1.24.1.jar -d build/tests src/com/jayflyhigh/marquee/home/ArtworkSearch.java tests/ArtworkSearchTest.java
java -cp build/tests:libs/jsoup-1.24.1.jar ArtworkSearchTest

javac -cp libs/jsoup-1.24.1.jar -d build/tests src/com/jayflyhigh/marquee/home/ArtworkSearch.java src/com/jayflyhigh/marquee/home/PosterSearch.java tests/PosterSearchTest.java
java -cp build/tests:libs/jsoup-1.24.1.jar PosterSearchTest

javac -cp libs/jsoup-1.24.1.jar -d build/tests src/com/jayflyhigh/marquee/home/ArtworkSearch.java src/com/jayflyhigh/marquee/home/PosterSearch.java src/com/jayflyhigh/marquee/home/CoverSearch.java tests/CoverSearchTest.java
java -cp build/tests:libs/jsoup-1.24.1.jar CoverSearchTest

javac -cp libs/jsoup-1.24.1.jar -d build/tests src/com/jayflyhigh/marquee/home/ArtworkSearch.java src/com/jayflyhigh/marquee/home/PosterSearch.java src/com/jayflyhigh/marquee/home/CoverSearch.java src/com/jayflyhigh/marquee/home/FilmGallery.java tests/FilmGalleryTest.java
java -cp build/tests:libs/jsoup-1.24.1.jar FilmGalleryTest

javac -cp libs/jsoup-1.24.1.jar -d build/tests src/com/jayflyhigh/marquee/home/ArtworkSearch.java src/com/jayflyhigh/marquee/home/PosterSearch.java src/com/jayflyhigh/marquee/home/CoverSearch.java src/com/jayflyhigh/marquee/home/GoogleCoverSearch.java tests/GoogleCoverSearchTest.java
java -cp build/tests:libs/jsoup-1.24.1.jar GoogleCoverSearchTest

javac -cp libs/jsoup-1.24.1.jar -d build/tests src/com/jayflyhigh/marquee/home/ArtworkSearch.java src/com/jayflyhigh/marquee/home/PosterSearch.java src/com/jayflyhigh/marquee/home/CoverSearch.java src/com/jayflyhigh/marquee/home/FilmGallery.java tests/MovieSiteArtworkTest.java
java -cp build/tests:libs/jsoup-1.24.1.jar MovieSiteArtworkTest

javac -d build/tests src/com/jayflyhigh/marquee/home/ReminderSchedule.java tests/ReminderScheduleTest.java
java -cp build/tests ReminderScheduleTest

javac -cp libs/jsoup-1.24.1.jar -d build/tests src/com/jayflyhigh/marquee/home/ArtworkSearch.java src/com/jayflyhigh/marquee/home/PosterSearch.java src/com/jayflyhigh/marquee/home/CoverSearch.java src/com/jayflyhigh/marquee/home/MovieFormat.java src/com/jayflyhigh/marquee/home/MovieDetails.java src/com/jayflyhigh/marquee/home/TmdbPosters.java tests/TmdbPosterTest.java
java -cp build/tests:libs/jsoup-1.24.1.jar TmdbPosterTest

javac -d build/tests src/com/jayflyhigh/marquee/home/MovieFormat.java src/com/jayflyhigh/marquee/home/Schedule.java src/com/jayflyhigh/marquee/home/ReminderSchedule.java src/com/jayflyhigh/marquee/home/ReceiptFormat.java tests/ReceiptFormatTest.java
java -cp build/tests ReceiptFormatTest

javac -cp libs/jsoup-1.24.1.jar:build/tests -d build/tests tests/MovieDetailsTest.java
java -cp build/tests:libs/jsoup-1.24.1.jar MovieDetailsTest

javac -cp libs/jsoup-1.24.1.jar -d build/tests src/com/jayflyhigh/marquee/home/MovieTitle.java tests/MovieTitleTest.java
java -cp build/tests:libs/jsoup-1.24.1.jar MovieTitleTest

javac -cp libs/jsoup-1.24.1.jar:build/tests -d build/tests src/com/jayflyhigh/marquee/home/GoogleMetadata.java tests/UniversalMetadataTest.java
java -cp build/tests:libs/jsoup-1.24.1.jar UniversalMetadataTest

javac -d build/tests src/com/jayflyhigh/marquee/home/Schedule.java src/com/jayflyhigh/marquee/home/ReminderSchedule.java src/com/jayflyhigh/marquee/home/MetadataRetry.java tests/AutoRetryShowtimeTest.java
java -cp build/tests AutoRetryShowtimeTest

javac -d build/tests src/com/jayflyhigh/marquee/home/Schedule.java src/com/jayflyhigh/marquee/home/ReminderSchedule.java tests/HourlyTimeGridTest.java
java -cp build/tests HourlyTimeGridTest

javac -d build/tests src/com/jayflyhigh/marquee/home/LocationChoices.java tests/LocationChoicesTest.java
java -cp build/tests LocationChoicesTest

javac -d build/tests src/com/jayflyhigh/marquee/home/GenreChoices.java tests/GenreChoicesTest.java
java -cp build/tests GenreChoicesTest

javac -d build/tests src/com/jayflyhigh/marquee/home/GenreChoices.java src/com/jayflyhigh/marquee/home/BackNavigation.java tests/BackNavigationTest.java
java -cp build/tests BackNavigationTest

javac -d build/tests src/com/jayflyhigh/marquee/home/{Schedule,ReminderSchedule,ScreeningIdentity,NetworkSafety}.java tests/V32RegressionTest.java
java -cp build/tests com.jayflyhigh.marquee.home.V32RegressionTest

javac -d build/tests src/com/jayflyhigh/marquee/home/PosterZoomGeometry.java tests/PosterZoomGeometryTest.java
java -cp build/tests com.jayflyhigh.marquee.home.PosterZoomGeometryTest

javac -d build/tests src/com/jayflyhigh/marquee/home/ReceiptExportLayout.java tests/ReceiptExportLayoutTest.java
java -cp build/tests com.jayflyhigh.marquee.home.ReceiptExportLayoutTest

# Browser and Google app shares use one origin-independent identity parser.
javac -cp libs/jsoup-1.24.1.jar:build/tests -d build/tests src/com/jayflyhigh/marquee/home/ShareImport.java tests/ShareImportTest.java
java -cp build/tests:libs/jsoup-1.24.1.jar ShareImportTest

# Rendered Google search panel identity, metadata, artwork and origin checks.
javac -cp libs/jsoup-1.24.1.jar:build/tests -d build/tests src/com/jayflyhigh/marquee/home/GooglePanel.java tests/GooglePanelTest.java
java -cp build/tests:libs/jsoup-1.24.1.jar GooglePanelTest

javac -cp build/tests -d build/tests src/com/jayflyhigh/marquee/home/PrintStrip.java tests/PrintStripTest.java
java -cp build/tests com.jayflyhigh.marquee.home.PrintStripTest

# Receipt printer loudness preserves the previous default and bounds the gain.
javac -d build/tests src/com/jayflyhigh/marquee/home/PrinterVolume.java tests/PrinterVolumeTest.java
java -cp build/tests com.jayflyhigh.marquee.home.PrinterVolumeTest

javac -d build/tests src/com/jayflyhigh/marquee/home/ParallelLookup.java tests/ParallelLookupTest.java
java -cp build/tests ParallelLookupTest

javac -cp libs/jsoup-1.24.1.jar:build/tests -d build/tests src/com/jayflyhigh/marquee/home/CatalogMetadata.java tests/CatalogMetadataTest.java
java -cp build/tests:libs/jsoup-1.24.1.jar CatalogMetadataTest

javac -cp libs/jsoup-1.24.1.jar:build/tests -d build/tests src/com/jayflyhigh/marquee/home/MovieFactsCache.java tests/UnifiedMetadataTest.java
java -cp build/tests:libs/jsoup-1.24.1.jar com.jayflyhigh.marquee.home.UnifiedMetadataTest

javac -cp libs/jsoup-1.24.1.jar:build/tests -d build/tests src/com/jayflyhigh/marquee/home/SearchIntelligence.java src/com/jayflyhigh/marquee/home/MovieSuggestions.java tests/MovieSuggestionsTest.java
java -cp build/tests:libs/jsoup-1.24.1.jar com.jayflyhigh.marquee.home.MovieSuggestionsTest

javac -cp libs/jsoup-1.24.1.jar:build/tests -d build/tests src/com/jayflyhigh/marquee/home/SuggestionPoster.java tests/SuggestionPosterTest.java
java -cp build/tests:libs/jsoup-1.24.1.jar com.jayflyhigh.marquee.home.SuggestionPosterTest
