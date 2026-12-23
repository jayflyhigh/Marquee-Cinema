# Marquee Cinema

Marquee Cinema is a native Android home-cinema planner. Share a movie from a browser, import movie information and artwork, select a location and showtime, save free tickets, and receive a showtime reminder.

**Current version:** 3.1 (version code 22)  
**Android:** 8.0 (API 26) or newer  
**Package:** `com.jayflyhigh.marquee.cinema`  

## Install

[Download Marquee Cinema v3.1 APK](downloads/Marquee-Home-Cinema-v3.1.apk). The included APK is the original signed v3.1 build.

## Build from source

Requirements: JDK 17 or newer, Android SDK platform 36, Android build-tools 36.0.0, and Bash. The bundled Jsoup 1.15.3 library is included in `libs/`.

Set `ANDROID_HOME` (or `ANDROID_SDK_ROOT`) to your installed Android SDK, then run:

```bash
bash build.sh
```

The script builds and signs `../Marquee-Home-Cinema-v3.1.apk`, verifies the package, and runs the Java regression tests. The 18 test suites contain 477 checks.

**Signing:** The original private signing key is deliberately not stored in GitHub. A fresh checkout generates a new local development keystore unless you supply the original private `marquee-dev.jks` separately. APKs signed with a different key cannot update an installed copy of the original app without uninstalling it first. Keep the original key private and backed up.

Movie information and images are retrieved from public web pages, without a movie database API key. Provider availability and page layouts may change. Device-level alarm delivery, notification audio, and UI behavior still require physical Android testing.

## Version history

Poster v1.3:
- Prefer the primary theatrical poster from a title- and when available
  release-year-matched movie article or structured movie page.
- Rank real poster captions, movie titles, source sites, and image filenames.
  Ignore generic accessibility alt text that simply repeats the search query.
- Check both public image-search pages before trying a movie-related fallback;
  do not treat teaser, alternate, fan-made or character art as regular posters.
- Inspect older auto-selected or unknown posters once after upgrading, and retain
  the prior image if an official-looking replacement cannot be found.
- Long-press a saved movie and choose Refresh official poster to request
  a fresh search. Known manually-selected posters are protected unless explicitly refreshed.
- No movie database API, key or backend.
- Live public-page parsing and the actual Interstellar theatrical poster
  download were verified in this build environment. Physical-phone execution
  was not verified.

The original source ZIP contained the development signing key; this repository excludes it.

Cover v1.4:
- The automatic cover picker now looks for the movie's title-specific, public
  IMDb gallery filtered to Still Frame, and other public movie-still pages.
  Exact-title/year evidence and image-specific still/frame captions or filenames
  are required for ordinary search results. Generic search thumbnails, unrelated
  nature/animal photos, stock art, posters/wallpapers, promotional art, cast
  images and behind-the-scenes pictures are not automatic cover candidates.
- Covers must also pass the landscape-image checks. A missing or unverified old
  automatic cover is hidden rather than shown as a guess. Previously selected
  manual images are retained. Long-press a saved movie and choose Refresh movie
  cover, or use the same action from Edit. The manual image picker remains.
- No API or API key is used. A public site may block or withhold images; if a
  qualifying still is unavailable, the app shows a blank cover placeholder.
- Tests include 34 cover selection and migration checks. Real downloaded
  Google/Bing public HTML for Spider-Man: Brand New Day was also checked: no
  unrelated spider photos were accepted. A physical Android device and a
  successful live download of that movie's actual still were not verified.

Version 1.5:
- Movies is a vertically scrolling list, with the saved poster on the left
  and an original Marquee cinema-ticket-inspired stub on the right. Its date,
  time, home location, ticket count and FREE admission reflect the actual
  saved movie. Tap the row for showtimes or hold it to manage the movie.
- The cover lookup now first searches FilmAffinity's ordinary public movie
  pages and opens the title-specific gallery. The code reads full-size image
  links only from the labeled Stills panel, not the separate Posters panel
  or social/search thumbnails, and checks both title and release year.
  Short subtitle searches are allowed only when uniquely identified.
- A secondary Rotten Tomatoes public movie-photo lookup requires genuine
  film captions and original landscape dimensions, excluding cropped
  portrait posters and unlabeled promo art. Prior strict fallbacks remain.
- Live downloaded public HTML was verified using the actual Java parser:
  Spider-Man: Brand New Day: 9 genuine categorized still candidates, with
  a successfully downloaded and visually verified 1920x1080 scene;
  Interstellar: 8 still candidates, with a verified 1805x1200 scene.
  No images are bundled into the APK. Public website availability and
  layout can change. On-device runtime and list presentation have not
  been verified with a physical phone/emulator.
- 122 automated checks passed (including 15 new gallery-discovery tests).

Version 1.6 — automatic search-result fallback:
- Keep real categorized film stills as the first choice, but bound their
  search time and use independent cover workers so unavailable sources or
  slow poster downloads cannot prevent the fallback.
- Search Google Images by the movie title, then title/year/movie context,
  with a wide-image preference. Real image result cards and cached
  thumbnails are accepted without requiring the words "film still".
  Prefer title-matching movie-related originals; reject known stock
  photos, unrelated animal pictures, icons, and portrait/strip images.
- If raw Google HTML contains no images, render its ordinary public image
  search in an Android WebView, inspect actual result image DOM, and try
  each suitable original or thumbnail automatically. It does not solve
  captchas, consent/login prompts, or use restricted endpoints. If both
  Google variants fail, use the existing alternate image search with a
  plain title and independently matching real title/filename evidence.
- Search-result covers persist as fallback artwork; existing verified
  and manually chosen covers are not replaced by a weaker fallback.
- 142 automated checks passed, including 20 new fallback checks. Public
  Google HTML in the build environment returned a JavaScript-only
  response with zero image tags. A real plain-title alternate search
  produced 20 eligible Spider-Man: Brand New Day candidates; the top
  result was downloaded and visually verified as a 1920x820 movie-related
  trailer image. The unrelated spider results returned zero matches.
  Google WebView rendering and installation were not verified on a
  physical Android device in this environment. The snapshot JavaScript
  passed a mocked DOM test. Sites can block access or change at any time.

Version 1.7 — direct movie-site artwork:
- Prefer Rotten Tomatoes' public title/year-matched search cards for
  primary posters, with its film page and own pictures page as backups.
  Use published original poster URLs rather than tiny search thumbnails.
- Accept actual landscape photos from the film's own Rotten Tomatoes
  gallery, even when captions are absent. Check original image dimensions,
  reject the primary poster, forced crops and labeled behind-the-scenes
  images, and rank captioned photos and cinematic aspect ratios higher.
  A movie gallery photo can be promotional art; a scene is not guaranteed.
- FilmAffinity provides the main poster and separately categorized stills.
  Existing IMDb, Wikipedia, Google Images and alternate search fallbacks
  remain. No movie database API, key or backend is required.
- Older generic search covers and automatic posters are eligible for an
  upgrade without clearing existing saved movies, manual art or verified
  covers. Long-press a saved row and refresh its poster or cover explicitly.
- With previously downloaded public site HTML the actual Java parser found
  and downloaded a 1080x1350 Rotten Tomatoes primary poster, a 705x295
  Rotten Tomatoes widescreen image visibly showing a movie scene, and an
  809x1200 FilmAffinity poster for Spider-Man: Brand New Day. The Interstellar
  gallery yielded 24 candidate URLs including equivalent-size alternatives.
  Site availability can vary by connection; physical Android runtime has
  not been verified.
- 158 automated checks, including 16 new movie-site artwork checks.

Version 1.8 — showtime reminder alarms:
- Saving a movie schedules a single local Android notification alarm for
  its selected date and time. Existing future screenings are included
  after upgrade. Rescheduling/removing a movie replaces/cancels its alarm.
- Long-press either the poster or ticket to open the redesigned bottom
  action sheet with movie artwork, screening details, and icon-based rows.
  Select Showtime reminder to enable/disable the reminder, choose an
  alarm sound with the Android sound picker (including Silent), and choose
  whether the notification sound plays once or repeats. Repeat is SOUND
  ONLY: it never creates another showtime or a daily/weekly recurrence.
  A looping notification sound stops when the notification is opened or
  dismissed, subject to Android's notification and sound settings.
- AlarmManager uses exact alarms when authorized, otherwise an inexact
  wakeup alarm. Notifications permission and Alarms & reminders access are
  requested when needed. Reminders are restored after device reboot, app
  update, changes to the clock/time zone, and exact-alarm permission grant.
  Android's notification channel, Do Not Disturb, battery restrictions,
  force-stop and device settings may affect delivery and sound.
- 171 automated checks including 13 new one-time reminder time calculations.
  Actual notification playback, sound picker and sheet layout have not
  been verified on a physical phone or Android emulator.

Version 1.9:
- Repeat alarm sound defaults to ON for newly saved movies and legacy
  records without a repeat-sound preference. An existing explicitly
  stored ON or OFF preference is retained when editing/saving that movie.
- The reminder still fires only once at the selected showtime, not as
  a daily or weekly recurrence. Long-press either poster or ticket to
  switch repeat sound off for an individual screening.

Version 2.0 — improved poster coverage:
- Added TMDB's public search and movie/TV details pages as a primary
  catalog source. Match the specific title/release and movie/TV ID; use
  published high-resolution poster srcset entries and fall back to the
  same record's 2x search-card poster if its detail page is unavailable.
  Localized/original titles and accent-insensitive comparisons are supported.
  Numeric titles such as Blade Runner 2049 and Wonder Woman 1984 are no
  longer truncated; a bare date qualifier is only removed for catalog
  lookup if it matches the actual release year. Ambiguous remakes remain
  unselected. A unique exact title can tolerate a one-year regional
  release discrepancy.
- Retain Rotten Tomatoes, FilmAffinity, IMDb, Wikipedia, and normal image
  searches as independent fallbacks. Image searches have their own time
  budget and can retry an unquoted title with or without the release year.
  Allow smaller usable title-matched portrait images if large downloads
  are inaccessible. Generic query-echo thumbnails, known stock-photo
  sites, unrelated cast images and explicit wrong-year results are filtered.
- Render normal Google Images in the existing bounded browser queue when
  the raw poster search yields nothing; inspect the result captions and
  published image links without attempting any sign-in or challenge.
- Existing good official/manual art is preserved on automatic upgrade;
  missing and older fallback posters can be repaired. The long-press
  Refresh official poster action uses the new process. Alarm settings,
  schedule and ticket presentation are unchanged.
- Live public HTML parsed by the Java implementation matched Spider-Man:
  Brand New Day (detail poster downloaded at 600x900), Amélie (2001
  search poster downloaded at 188x282), and The Office (2005, correct
  edition, 188x282 search poster). All three downloads were visually
  inspected. The Thing search returned a site challenge page, so
  independent fallbacks are still necessary. The actual Android runtime
  and rendered browser fallback have not been tested on a physical device.
- 199 automated checks including 28 new TMDB/poster matching tests.

Version 2.1 — saved screening receipt:
- A short tap on either a saved poster or ticket opens a read-only
  original Marquee digital receipt. Long-press continues to open the
  existing movie management/notification menu. Receipt overflow opens
  that same menu, while Change showtime opens the existing movie editor.
- The receipt uses a cream thermal-paper-inspired layout, actual poster,
  film title, available rating/runtime/genre/release and description,
  the FULL originally saved date, showtime and home location, individual
  adult/child/senior ticket quantities, total number of tickets and FREE
  admission, plus the selected reminder sound and loop state.
- Receipt scroll position is restored during artwork/reminder updates
  and activity recreation. Back returns to Movies; leaving a showtime
  editor opened from a receipt returns to its receipt, unless saved
  (which still returns to Movies). Notification taps also open the saved
  receipt, without changing alarm scheduling.
- 218 automated checks including 19 receipt-formatting checks. Android
  device/emulator visual and interactive runtime testing is not available.

Version 2.2 — compact receipt header:
- Full-width movie title and metadata instead of a narrow side column.
- Larger, responsive poster with complete artwork retained. Date, time
  and location now sit alongside it rather than in a separate section,
  filling the former empty space. Ticket, total and reminder information
  stays unchanged.
- 223 automated checks, including five new responsive poster-width
  checks. The actual Android layout has not been visually tested on a
  phone or emulator.

## v2.3 — movie descriptions and receipt genre
- The digital receipt has a dedicated Genre line, separate from release date.
- Missing descriptions and genres are repaired from title/release-matched
  TMDB public search/detail pages, with Rotten Tomatoes synopsis fallback.
  No API keys or fabricated summaries.
- The showtime screen always has a description area. New saves require a real
  description; users can enter one when providers have not published it or
  cannot be reached. Previous saved movies remain intact; opening their receipt
  triggers automatic recovery when a description is missing, with manual entry
  and retry available.
- Existing user-entered descriptions and genres are not overwritten.
- Android version code 14; same package and signing key.
- Current output: ../Marquee-Home-Cinema-v2.3.apk.

## v2.4 — universal import and clean film names
- Google, IMDb, Rotten Tomatoes, TMDB, Wikipedia, streaming services and
  other shared pages now use the same official-poster / movie-still pipelines.
  Imported page thumbnails do not bypass the catalog and image-search checks.
- Movie-specific page headings and Movie/TVSeries structured names take
  precedence over browser share captions. Remove site names, SEO captions,
  and appended release-year/type qualifiers; keep true film punctuation and
  numerals. Release-year qualifiers remain separate metadata.
- On upgrade, remove recognized provider decorations from older saved titles
  while retaining the original links, tickets, and reminder settings. Recheck
  previously selected automatic posters when the title changes. Manual
  artwork stays protected.
- Public sites can block requests or lack metadata; manual editing remains
  available. No movie API or API key.
- Version code 15, same package and signing key.
- Current output: ../Marquee-Home-Cinema-v2.4.apk.

## v2.5 — source-independent movie metadata
- Every share origin uses the same missing-information recovery pipeline:
  a normal title/year Google search, verified TMDB and Rotten Tomatoes pages,
  matched IMDb and Wikipedia fallbacks. No movie database API or key.
- Recover all five fields: synopsis, genre, age/content rating, runtime and
  full release date. Preserve the original shared URL and clean movie name.
- Use content classifications, not review scores. Format runtimes in hours
  and minutes; prefer original theatrical release to rerelease or streaming
  dates when available. A year-only release can be upgraded to a precise date.
- Lookup continues on the showtime screen and after saving. Old receipts
  also trigger missing-field recovery. Preserve existing accurate/manual
  information and expose retry/edit controls when public metadata is missing.
- Independent poster and cover pipelines remain unchanged; year-stable
  artwork jobs survive release-date precision updates.
- Version code 16, same Android package and signing key.
- Current output: ../Marquee-Home-Cinema-v2.5.apk.

## v2.6 — automatic metadata retries and AM/PM showtimes
- Incomplete movie metadata is retried automatically as long as the app is
  foregrounded and the movie is being viewed/edited or was most recently
  saved/viewed on the Movies screen. No manual retry button on receipts
  or showtime information panels.
- Use a two-worker retry gate and backoff (2s, 5s, 15s, 30s, 60s, 120s, then
  5 minutes), with prompt follow-up after partial progress. Stop when all
  information is available; no repeated automatic retries while backgrounded.
  Public pages that never publish a field may still require optional editing.
- Keep the existing source-independent metadata search, independent artwork
  search, receipt scroll restoration, original saved movie and alarm data.
- AM/PM tabs above the showtimes replace Morning/Afternoon/Night. AM covers
  midnight to 11:30 AM, PM covers noon to 11:30 PM; each future date has 48
  slots in 30-minute increments. On today's date past slots remain hidden.
  Preserve the selected period through redraws, time selection and rotation;
  choose a period with available times when changing to a date where the
  prior period has passed. Preserve scroll position on date changes.
- Version code 17, same Android package and signing certificate.
- Current output: ../Marquee-Home-Cinema-v2.6.apk.

## v2.7 — aligned two-column hourly showtimes
- Keep the AM/PM tabs, with one row per hour: :00 on the left and :30
  on the right. A date with all times available shows twelve rows per tab.
- For today, fully elapsed rows are omitted and an elapsed :00 cell stays
  empty if its :30 time is still available; the next hour is never paired
  with the previous half-hour.
- All previous movie, receipt, metadata retry and reminder behavior remains.
- Version code 18, same package and signing certificate.
- Current output: ../Marquee-Home-Cinema-v2.7.apk.

## v2.8 — redesigned location chooser
- The location picker opens as a rounded bottom sheet matching Marquee's
  dark cinema menu. Room-specific line icons, larger touch targets and
  the teal selected-room outline/check mark replace the old radio list.
- Keep the existing Living Room, Bedroom, Dining Room and all custom
  locations. A pinned Add location action stays visible under the list.
- Styled add-location input, validation, keyboard Done action, and
  duplicate-name handling. Selected location changes immediately without
  resetting the showtime scroll position or altering the saved tickets.
- Version code 19, same package and signing certificate.
- Current output: ../Marquee-Home-Cinema-v2.8.apk.


## v2.9 — location deletion and instant saved-location changes
- Hold a room in the location chooser for a Delete / Cancel confirmation.
  Both the initial rooms and custom rooms can be removed permanently.
  An explicit empty room list is stored and never repopulated on restart.
- Deleting an in-use room clears just that room assignment for affected
  movies and the current draft. Tickets, dates, times and alarm preferences
  are preserved. The confirmation explains the number of affected movies.
  Unassigned screenings display "Location not set"; a new screening needs
  a chosen room before it can be saved.
- A tap on a room (or adding a new one) immediately persists the room of an
  already saved movie, even in the showtime editor. The saved movie,
  ticket stub, receipt, showtime summary and future reminder all use the
  new location. No additional Save or time/ticket selection is required.
- A dedicated Change location option is available in the movie hold menu
  and the receipt options menu. Selecting or deleting refreshes the current
  screen while maintaining the scroll position.
- Version code 20, same Android package and signing certificate.
- Current output: ../Marquee-Home-Cinema-v2.9.apk.

## v3.0 — redesigned genre filter with movie counts
- Rounded dark bottom sheet, pinned search field with clear action, scrollable
  alphabetical genre rows, selected teal outline/check mark, and pinned
  Add genre action. The Add genre entry uses the same styled name input.
- Display a numeric count on the right only for genres containing saved
  movies; All Movies shows the total number saved. Empty genres are still
  selectable and searchable without a distracting zero badge.
- Count each saved film once in every matching genre, including custom genres.
  The count and the actual filtered Movies screen use the same matching
  rules, including the Science Fiction / Sci-Fi spelling variants.
- Recompute counts from saved movies, not stored counters. Refresh the open
  genre menu when movie metadata is persisted; new saves and removals are
  reflected without extra steps.
- Version code 21, same Android package and signing certificate.
- Current output: ../Marquee-Home-Cinema-v3.0.apk.

## v3.1 — Back returns to All Movies
- Android Back on a genre-filtered Movies page clears and saves the filter,
  then redraws All Movies, including when that genre contains no movies.
- Back from All Movies delegates to the system. Receipt, ticket, artwork
  and showtime Back navigation retain their previous behavior.
- Keep the Activity's explicit Back handler for compatible button and gesture
  navigation rather than enabling platform predictive-back handling.
- Version code 22, same Android package and signing certificate.
- Current output: ../Marquee-Home-Cinema-v3.1.apk.
