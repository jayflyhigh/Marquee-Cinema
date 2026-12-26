# Offline movie catalog

The compressed nine-field TSV resource is derived from Wikidata structured data (CC0: https://www.wikidata.org/wiki/Wikidata:Licensing). The columns are IMDb identifier, English title, release year, Wikimedia sitelink count (a popularity proxy), alternate names, credited people, series, search keywords/short description, Rotten Tomatoes identity. Titles with no English label use the English Wikipedia sitelink title when available. No artwork or licensed IMDb data is redistributed in the seed.

The original starter snapshot combines these Wikidata Query Service queries (bounded result sets, unique IMDb ID, earliest release year):
- Films with IMDb IDs, English labels, dates, and at least 20 sitelinks, distinct film/title/IMDb/year/sitelink rows, limit 8000.
- The same query with full date, limit 3000.
- English alternate names and film series for a subset of the films; cast/director labels on a smaller subset.
- Explicit Wikidata entity lookups via wbgetentities for a set of common franchises, including The Lion King, The Matrix, Back to the Future, etc. Credits and franchises use their own verified Wikidata labels.

The bundled resource is a starter catalog, not the complete world movie catalog. The app expands the index with live results, and a weekly unmetered-network Android job or manual catalog refresh obtains recent Wikidata movie records. Live lookup remains available for records not bundled. The Android SQLite FTS4 index is initialized off the UI thread; search indexes title, alternate names, initials, phonetic keys, people, franchise and available descriptions. Popularity is a tie-breaker, not an identity override. URLs and artwork are enriched using existing independent providers and identity matching.
